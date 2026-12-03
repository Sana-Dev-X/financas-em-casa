package dev.sanadev.financas.bill;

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

    public BillService(BillRepository billRepository, InstallmentRepository installmentRepository, UserService userService) {
        this.billRepository = billRepository;
        this.installmentRepository = installmentRepository;
        this.userService = userService;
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
        userService.getEntity(ownerId);
        return billRepository.findApprovedByOwnerId(ownerId).stream().map(BillResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public List<BillResponse> incoming(UUID ownerId) {
        return billRepository.findByOwnerIdAndApprovalStatusOrderByCreatedAtDesc(ownerId, ApprovalStatus.PENDING_APPROVAL)
            .stream().map(BillResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public List<BillResponse> outgoing(UUID creatorId) {
        return billRepository.findSharedByCreatorId(creatorId).stream().map(BillResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public BillResponse get(UUID ownerId, UUID billId) {
        return BillResponse.from(findOwned(ownerId, billId));
    }

    @Transactional
    public BillResponse update(UUID userId, UUID billId, UpdateBillRequest request) {
        Bill bill = findEditable(userId, billId);
        String portalLink = validatePortal(request.portalLink());
        if (bill.isApproved()) validateInstallmentReduction(bill, request.normalizedInstallments());
        bill.update(request.name().trim(), normalizeText(request.description()), request.category(), request.amount(),
            request.firstDueDate(), request.recurrence(), request.normalizedInstallments(), portalLink);
        if (bill.isApproved()) synchronizePendingInstallments(bill);
        return BillResponse.from(billRepository.saveAndFlush(bill));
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
    public void delete(UUID userId, UUID billId) {
        Bill bill = billRepository.findWithDetailsById(billId)
            .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Conta não encontrada."));
        boolean canDelete = bill.isApproved() ? bill.getOwner().getId().equals(userId)
            : bill.getCreatedBy().getId().equals(userId);
        if (!canDelete) throw new ApiException(HttpStatus.NOT_FOUND, "Conta não encontrada.");
        billRepository.delete(bill);
    }

    @Transactional
    public InstallmentResponse pay(UUID ownerId, UUID installmentId) {
        Installment installment = installmentRepository.findByIdAndBillOwnerId(installmentId, ownerId)
            .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Parcela não encontrada."));
        if (!installment.getBill().isApproved()) {
            throw new ApiException(HttpStatus.CONFLICT, "A conta ainda não foi aprovada.");
        }
        if (installment.getStatus() == InstallmentStatus.PAID) {
            return InstallmentResponse.from(installment);
        }
        installment.markPaid();
        Bill bill = installment.getBill();
        if (bill.getRecurrence() != RecurrenceType.NONE && bill.getTotalInstallments() == null) {
            Installment next = new Installment(bill, installment.getNumber() + 1,
                bill.getRecurrence().nextDate(installment.getDueDate()), bill.getAmount());
            bill.getInstallments().add(next);
        }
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
        return bill;
    }

    private Bill findPendingForRecipient(UUID ownerId, UUID billId) {
        Bill bill = findOwned(ownerId, billId);
        if (bill.getApprovalStatus() != ApprovalStatus.PENDING_APPROVAL) {
            throw new ApiException(HttpStatus.CONFLICT, "Esta solicitação já foi respondida.");
        }
        return bill;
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

    private void synchronizePendingInstallments(Bill bill) {
        Map<Integer, Installment> paid = bill.getInstallments().stream()
            .filter(item -> item.getStatus() == InstallmentStatus.PAID)
            .collect(Collectors.toMap(Installment::getNumber, Function.identity()));
        List<Installment> pending = bill.getInstallments().stream()
            .filter(item -> item.getStatus() == InstallmentStatus.PENDING).toList();

        if (bill.getTotalInstallments() == null) {
            int nextNumber = paid.keySet().stream().max(Integer::compareTo).orElse(0) + 1;
            Installment next = pending.stream().filter(item -> item.getNumber() == nextNumber).findFirst().orElse(null);
            for (Installment item : pending) {
                if (item != next) bill.getInstallments().remove(item);
            }
            if (next == null) {
                bill.getInstallments().add(new Installment(bill, nextNumber, dueDateFor(bill, nextNumber), bill.getAmount()));
            } else {
                next.updatePending(dueDateFor(bill, nextNumber), bill.getAmount());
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
                item.updatePending(dueDateFor(bill, number), bill.getAmount());
            }
        }
    }

    private LocalDate dueDateFor(Bill bill, int number) {
        LocalDate dueDate = bill.getFirstDueDate();
        for (int index = 1; index < number; index++) dueDate = bill.getRecurrence().nextDate(dueDate);
        return dueDate;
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
