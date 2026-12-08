package dev.sanadev.financas.bill;

import dev.sanadev.financas.audit.AuditAction;
import dev.sanadev.financas.audit.AuditEntityType;
import dev.sanadev.financas.audit.AuditService;
import dev.sanadev.financas.common.ApiException;
import dev.sanadev.financas.installment.Installment;
import dev.sanadev.financas.installment.InstallmentRepository;
import dev.sanadev.financas.installment.InstallmentResponse;
import dev.sanadev.financas.installment.InstallmentStatus;
import dev.sanadev.financas.user.User;
import dev.sanadev.financas.user.UserService;
import java.net.URI;
import java.net.URISyntaxException;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class BillService {
    private final BillRepository billRepository;
    private final InstallmentRepository installmentRepository;
    private final UserService userService;
    private final AuditService auditService;

    public BillService(BillRepository billRepository, InstallmentRepository installmentRepository, UserService userService,
                       AuditService auditService) {
        this.billRepository = billRepository;
        this.installmentRepository = installmentRepository;
        this.userService = userService;
        this.auditService = auditService;
    }

    @Transactional
    public BillResponse create(UUID creatorId, CreateBillRequest input) {
        CreateBillRequest request = input.withNormalizedInstallments();
        User creator = userService.getEntity(creatorId);
        User owner = resolveOwner(creator, request.targetUserEmail());
        boolean shared = !creator.getId().equals(owner.getId());
        Bill bill = new Bill(creator, owner, request.name().trim(), normalizeText(request.description()), request.category(),
            request.amount(), request.firstDueDate(), request.recurrence(), request.totalInstallments(),
            validatePortal(request.portalLink()), shared ? ApprovalStatus.PENDING_APPROVAL : ApprovalStatus.APPROVED);
        if (bill.isApproved()) generateInitialInstallments(bill);
        return BillResponse.from(billRepository.save(bill));
    }

    @Transactional(readOnly = true)
    public List<BillResponse> list(UUID ownerId) {
        return list(ownerId, BillVisibility.ACTIVE);
    }

    @Transactional(readOnly = true)
    public List<BillResponse> list(UUID ownerId, BillVisibility visibility) {
        userService.getEntity(ownerId);
        return billRepository.findApprovedByOwnerId(ownerId).stream()
            .filter(bill -> switch (visibility) {
                case ACTIVE -> !bill.isArchived();
                case ARCHIVED -> bill.isArchived();
                case ALL -> true;
            })
            .map(BillResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public List<BillResponse> incoming(UUID ownerId) {
        Map<UUID, Bill> requests = new LinkedHashMap<>();
        billRepository.findByOwnerIdAndApprovalStatusOrderByCreatedAtDesc(ownerId, ApprovalStatus.PENDING_APPROVAL)
            .forEach(bill -> requests.put(bill.getId(), bill));
        billRepository.findByTransferRecipientIdAndTransferStatusOrderByTransferRequestedAtDesc(
            ownerId, TransferStatus.PENDING_APPROVAL).forEach(bill -> requests.put(bill.getId(), bill));
        return requests.values().stream().map(BillResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public List<BillResponse> outgoing(UUID creatorId) {
        Map<UUID, Bill> requests = new LinkedHashMap<>();
        billRepository.findSharedByCreatorId(creatorId).forEach(bill -> requests.put(bill.getId(), bill));
        billRepository.findByTransferRequestedByIdOrderByTransferRequestedAtDesc(creatorId)
            .forEach(bill -> requests.put(bill.getId(), bill));
        return requests.values().stream().map(BillResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public BillResponse get(UUID ownerId, UUID billId) {
        return BillResponse.from(findOwned(ownerId, billId));
    }

    @Transactional
    public BillResponse update(UUID userId, UUID billId, UpdateBillRequest request) {
        Bill bill = findEditable(userId, billId);
        User actor = userService.getEntity(userId);
        String previous = snapshot(bill);
        String portalLink = validatePortal(request.portalLink());
        if (bill.isApproved()) validateInstallmentReduction(bill, request.normalizedInstallments());
        bill.update(request.name().trim(), normalizeText(request.description()), request.category(), request.amount(),
            request.firstDueDate(), request.recurrence(), request.normalizedInstallments(), portalLink);
        if (bill.isApproved()) synchronizeInstallments(bill);
        Bill saved = billRepository.saveAndFlush(bill);
        long paid = saved.getInstallments().stream().filter(item -> item.getStatus() == InstallmentStatus.PAID).count();
        String summary = paid > 0
            ? "Conta atualizada; valores e vencimentos das parcelas pagas foram corrigidos sem alterar suas confirmações."
            : "Dados da conta atualizados.";
        auditService.record(AuditEntityType.BILL, billId, AuditAction.UPDATED, actor, summary, previous, snapshot(saved));
        return BillResponse.from(saved);
    }

    @Transactional
    public BillResponse approve(UUID ownerId, UUID billId) {
        Bill bill = findPendingForRecipient(ownerId, billId);
        bill.approve();
        generateInitialInstallments(bill);
        return BillResponse.from(billRepository.saveAndFlush(bill));
    }

    @Transactional
    public BillResponse reject(UUID ownerId, UUID billId) {
        Bill bill = findPendingForRecipient(ownerId, billId);
        bill.reject();
        return BillResponse.from(bill);
    }

    @Transactional
    public BillResponse requestTransfer(UUID ownerId, UUID billId, TransferBillRequest request) {
        Bill bill = findOwned(ownerId, billId);
        ensureActive(bill);
        if (!bill.isApproved()) {
            throw new ApiException(HttpStatus.CONFLICT, "Somente contas aprovadas podem ser transferidas.");
        }
        if (bill.hasPendingTransfer()) {
            throw new ApiException(HttpStatus.CONFLICT, "Esta conta já possui uma transferência aguardando resposta.");
        }
        User actor = userService.getEntity(ownerId);
        User recipient = userService.getByEmail(request.targetUserEmail());
        if (recipient.getId().equals(ownerId)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Escolha outro usuário para transferir a conta.");
        }
        String previous = snapshot(bill);
        bill.requestTransfer(recipient);
        Bill saved = billRepository.saveAndFlush(bill);
        auditService.record(AuditEntityType.BILL, billId, AuditAction.TRANSFER_REQUESTED, actor,
            "Transferência solicitada para " + recipient.getName() + ".", previous, snapshot(saved));
        return BillResponse.from(saved);
    }

    @Transactional
    public BillResponse approveTransfer(UUID recipientId, UUID billId) {
        Bill bill = findPendingTransfer(recipientId, billId);
        User actor = userService.getEntity(recipientId);
        String previousOwner = bill.getOwner().getName();
        String previous = snapshot(bill);
        bill.approveTransfer();
        Bill saved = billRepository.saveAndFlush(bill);
        auditService.record(AuditEntityType.BILL, billId, AuditAction.TRANSFER_APPROVED, actor, saved.getOwner().getId(),
            "Transferência aprovada; propriedade alterada de " + previousOwner + " para " + actor.getName() + ".",
            previous, snapshot(saved));
        return BillResponse.from(saved);
    }

    @Transactional
    public BillResponse rejectTransfer(UUID recipientId, UUID billId) {
        Bill bill = findPendingTransfer(recipientId, billId);
        User actor = userService.getEntity(recipientId);
        String previous = snapshot(bill);
        bill.rejectTransfer();
        Bill saved = billRepository.saveAndFlush(bill);
        auditService.record(AuditEntityType.BILL, billId, AuditAction.TRANSFER_REJECTED, actor, saved.getOwner().getId(),
            "Transferência rejeitada; a conta permaneceu com " + saved.getOwner().getName() + ".", previous, snapshot(saved));
        return BillResponse.from(saved);
    }

    @Transactional
    public BillResponse archive(UUID ownerId, UUID billId) {
        Bill bill = findOwned(ownerId, billId);
        if (!bill.isApproved()) throw new ApiException(HttpStatus.CONFLICT, "Somente contas aprovadas podem ser arquivadas.");
        if (bill.hasPendingTransfer()) {
            throw new ApiException(HttpStatus.CONFLICT, "Aguarde a resposta da transferência antes de arquivar a conta.");
        }
        if (bill.isArchived()) return BillResponse.from(bill);
        User actor = userService.getEntity(ownerId);
        String previous = snapshot(bill);
        bill.archive();
        Bill saved = billRepository.saveAndFlush(bill);
        auditService.record(AuditEntityType.BILL, billId, AuditAction.ARCHIVED, actor,
            "Conta arquivada; pendências deixaram os dashboards e o histórico foi preservado.", previous, snapshot(saved));
        return BillResponse.from(saved);
    }

    @Transactional
    public BillResponse unarchive(UUID ownerId, UUID billId) {
        Bill bill = findOwned(ownerId, billId);
        if (!bill.isArchived()) return BillResponse.from(bill);
        User actor = userService.getEntity(ownerId);
        String previous = snapshot(bill);
        bill.unarchive();
        Bill saved = billRepository.saveAndFlush(bill);
        auditService.record(AuditEntityType.BILL, billId, AuditAction.UNARCHIVED, actor,
            "Conta desarquivada; parcelas pendentes voltaram aos dashboards.", previous, snapshot(saved));
        return BillResponse.from(saved);
    }

    @Transactional
    public void delete(UUID userId, UUID billId) {
        Bill bill = billRepository.findWithDetailsById(billId)
            .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Conta não encontrada."));
        boolean canDelete = bill.isApproved() ? bill.getOwner().getId().equals(userId)
            : bill.getCreatedBy().getId().equals(userId);
        if (!canDelete) throw new ApiException(HttpStatus.NOT_FOUND, "Conta não encontrada.");
        if (bill.hasPendingTransfer()) {
            throw new ApiException(HttpStatus.CONFLICT, "Aguarde a resposta da transferência antes de excluir a conta.");
        }
        User actor = userService.getEntity(userId);
        String previous = snapshot(bill);
        auditService.record(AuditEntityType.BILL, billId, AuditAction.DELETED, actor, bill.getOwner().getId(),
            "Conta e suas parcelas foram excluídas.", previous, "Registro excluído; histórico de auditoria preservado.");
        billRepository.delete(bill);
    }

    @Transactional
    public InstallmentResponse pay(UUID ownerId, UUID installmentId) {
        Installment installment = installmentRepository.findByIdAndBillOwnerId(installmentId, ownerId)
            .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Parcela não encontrada."));
        Bill bill = installment.getBill();
        ensureActive(bill);
        if (!bill.isApproved()) {
            throw new ApiException(HttpStatus.CONFLICT, "A conta ainda não foi aprovada.");
        }
        if (installment.getStatus() == InstallmentStatus.PAID) {
            return InstallmentResponse.from(installment);
        }
        String previous = snapshot(bill);
        installment.markPaid();
        if (bill.getRecurrence() != RecurrenceType.NONE && bill.getTotalInstallments() == null) {
            int nextNumber = installment.getNumber() + 1;
            boolean nextExists = bill.getInstallments().stream().anyMatch(item -> item.getNumber() == nextNumber);
            if (!nextExists) {
                Installment next = new Installment(bill, nextNumber,
                    bill.getRecurrence().nextDate(installment.getDueDate()), bill.getAmount());
                bill.getInstallments().add(next);
            }
        }
        User actor = userService.getEntity(ownerId);
        auditService.record(AuditEntityType.BILL, bill.getId(), AuditAction.PAID, actor,
            "Pagamento da parcela #" + installment.getNumber() + " da conta " + bill.getName() + " registrado.",
            previous, snapshot(bill));
        return InstallmentResponse.from(installment);
    }

    @Transactional
    public InstallmentResponse reversePayment(UUID ownerId, UUID installmentId) {
        Installment installment = installmentRepository.findByIdAndBillOwnerId(installmentId, ownerId)
            .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Parcela não encontrada."));
        Bill bill = installment.getBill();
        ensureActive(bill);
        if (installment.getStatus() == InstallmentStatus.PENDING) return InstallmentResponse.from(installment);
        String previous = snapshot(bill);
        installment.reversePayment();
        if (bill.getRecurrence() != RecurrenceType.NONE && bill.getTotalInstallments() == null) {
            int nextNumber = installment.getNumber() + 1;
            bill.getInstallments().removeIf(item -> item.getNumber() == nextNumber && item.getStatus() == InstallmentStatus.PENDING);
        }
        User actor = userService.getEntity(ownerId);
        auditService.record(AuditEntityType.BILL, bill.getId(), AuditAction.PAYMENT_REVERSED, actor,
            "Pagamento da parcela #" + installment.getNumber() + " da conta " + bill.getName() + " estornado.",
            previous, snapshot(bill));
        return InstallmentResponse.from(installment);
    }

    private User resolveOwner(User creator, String targetEmail) {
        if (targetEmail == null || targetEmail.isBlank()) return creator;
        User target = userService.getByEmail(targetEmail);
        return target.getId().equals(creator.getId()) ? creator : target;
    }

    private Bill findOwned(UUID ownerId, UUID billId) {
        return billRepository.findByIdAndOwnerId(billId, ownerId)
            .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Conta não encontrada."));
    }

    private Bill findEditable(UUID userId, UUID billId) {
        Bill bill = billRepository.findWithDetailsById(billId)
            .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Conta não encontrada."));
        boolean allowed = switch (bill.getApprovalStatus()) {
            case APPROVED -> bill.getOwner().getId().equals(userId);
            case PENDING_APPROVAL -> bill.getCreatedBy().getId().equals(userId);
            case REJECTED -> false;
        };
        if (!allowed) {
            if (bill.getApprovalStatus() == ApprovalStatus.REJECTED && bill.getCreatedBy().getId().equals(userId)) {
                throw new ApiException(HttpStatus.CONFLICT, "Uma conta rejeitada não pode ser editada.");
            }
            throw new ApiException(HttpStatus.NOT_FOUND, "Conta não encontrada.");
        }
        ensureActive(bill);
        return bill;
    }

    private Bill findPendingForRecipient(UUID ownerId, UUID billId) {
        Bill bill = findOwned(ownerId, billId);
        if (bill.getApprovalStatus() != ApprovalStatus.PENDING_APPROVAL) {
            throw new ApiException(HttpStatus.CONFLICT, "Esta solicitação já foi respondida.");
        }
        return bill;
    }

    private Bill findPendingTransfer(UUID recipientId, UUID billId) {
        Bill bill = billRepository.findWithDetailsById(billId)
            .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Conta não encontrada."));
        if (!bill.hasPendingTransfer() || bill.getTransferRecipient() == null
            || !bill.getTransferRecipient().getId().equals(recipientId)) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Solicitação de transferência não encontrada.");
        }
        return bill;
    }

    private void ensureActive(Bill bill) {
        if (bill.isArchived()) {
            throw new ApiException(HttpStatus.CONFLICT, "Desarquive a conta antes de alterar seus dados ou pagamentos.");
        }
    }

    private void generateInitialInstallments(Bill bill) {
        int generated = bill.getTotalInstallments() == null ? 1 : bill.getTotalInstallments();
        for (int number = 1; number <= generated; number++) {
            bill.getInstallments().add(new Installment(bill, number, dueDateFor(bill, number), bill.getAmount()));
        }
    }

    private void validateInstallmentReduction(Bill bill, Integer newTotal) {
        if (newTotal == null) return;
        int highestPaid = bill.getInstallments().stream()
            .filter(item -> item.getStatus() == InstallmentStatus.PAID)
            .mapToInt(Installment::getNumber).max().orElse(0);
        if (newTotal < highestPaid) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                "O novo total não pode ser menor que a maior parcela já paga (" + highestPaid + ").");
        }
    }

    private void synchronizeInstallments(Bill bill) {
        Map<Integer, Installment> paid = bill.getInstallments().stream()
            .filter(item -> item.getStatus() == InstallmentStatus.PAID)
            .collect(Collectors.toMap(Installment::getNumber, Function.identity()));
        List<Installment> pending = bill.getInstallments().stream()
            .filter(item -> item.getStatus() == InstallmentStatus.PENDING).toList();
        paid.values().forEach(item -> item.updateFinancialDetails(dueDateFor(bill, item.getNumber()), bill.getAmount()));

        if (bill.getTotalInstallments() == null) {
            int nextNumber = paid.keySet().stream().max(Integer::compareTo).orElse(0) + 1;
            Installment next = pending.stream().filter(item -> item.getNumber() == nextNumber).findFirst().orElse(null);
            for (Installment item : pending) {
                if (item != next) bill.getInstallments().remove(item);
            }
            if (next == null) {
                bill.getInstallments().add(new Installment(bill, nextNumber, dueDateFor(bill, nextNumber), bill.getAmount()));
            } else {
                next.updateFinancialDetails(dueDateFor(bill, nextNumber), bill.getAmount());
            }
            return;
        }

        Map<Integer, Installment> pendingByNumber = pending.stream()
            .collect(Collectors.toMap(Installment::getNumber, Function.identity()));
        for (Installment item : pending) {
            if (item.getNumber() > bill.getTotalInstallments()) bill.getInstallments().remove(item);
        }
        for (int number = 1; number <= bill.getTotalInstallments(); number++) {
            if (paid.containsKey(number)) continue;
            Installment item = pendingByNumber.get(number);
            if (item == null) {
                bill.getInstallments().add(new Installment(bill, number, dueDateFor(bill, number), bill.getAmount()));
            } else {
                item.updateFinancialDetails(dueDateFor(bill, number), bill.getAmount());
            }
        }
    }

    private LocalDate dueDateFor(Bill bill, int number) {
        LocalDate dueDate = bill.getFirstDueDate();
        for (int index = 1; index < number; index++) dueDate = bill.getRecurrence().nextDate(dueDate);
        return dueDate;
    }

    private String snapshot(Bill bill) {
        String installments = bill.getInstallments().stream().sorted(Comparator.comparingInt(Installment::getNumber))
            .map(item -> "Parcela #" + item.getNumber() + ": valor=" + item.getAmount() + ", vencimento=" + item.getDueDate()
                + ", status=" + item.getStatus() + ", pagamento=" + (item.getPaidAt() == null ? "não realizado" : item.getPaidAt()))
            .collect(Collectors.joining("\n"));
        return "Conta: " + bill.getName() + "\nCategoria: " + bill.getCategory() + "\nValor da parcela: " + bill.getAmount()
            + "\nPrimeiro vencimento: " + bill.getFirstDueDate() + "\nRecorrência: " + bill.getRecurrence()
            + "\nTotal de parcelas: " + (bill.getTotalInstallments() == null ? "contínuas" : bill.getTotalInstallments())
            + "\nProprietário: " + bill.getOwner().getName()
            + "\nArquivamento: " + (bill.getArchivedAt() == null ? "ativo" : bill.getArchivedAt())
            + (bill.getTransferRecipient() == null ? "" : "\nDestinatário da transferência: "
                + bill.getTransferRecipient().getName() + "\nStatus da transferência: " + bill.getTransferStatus())
            + (installments.isBlank() ? "" : "\n" + installments);
    }

    private String validatePortal(String value) {
        String link = normalizeText(value);
        if (link == null) return null;
        try {
            URI uri = new URI(link);
            String scheme = uri.getScheme();
            if (scheme == null || !(scheme.equalsIgnoreCase("http") || scheme.equalsIgnoreCase("https"))
                || uri.getHost() == null) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "O portal deve usar uma URL http ou https válida.");
            }
            return uri.toString();
        } catch (URISyntaxException exception) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "O portal deve usar uma URL http ou https válida.");
        }
    }

    private String normalizeText(String value) {
        if (value == null || value.isBlank()) return null;
        return value.trim();
    }
}
