package dev.sanadev.financas.bill;

import dev.sanadev.financas.common.ApiException;
import dev.sanadev.financas.installment.Installment;
import dev.sanadev.financas.installment.InstallmentRepository;
import dev.sanadev.financas.installment.InstallmentResponse;
import dev.sanadev.financas.installment.InstallmentStatus;
import dev.sanadev.financas.user.User;
import dev.sanadev.financas.user.UserService;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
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
    public BillResponse create(UUID ownerId, CreateBillRequest request) {
        if (request.recurrence() == RecurrenceType.NONE && request.totalInstallments() == null) {
            request = new CreateBillRequest(request.name(), request.description(), request.category(), request.amount(),
                request.firstDueDate(), request.recurrence(), 1);
        }
        int generatedInstallments = request.totalInstallments() == null ? 1 : request.totalInstallments();
        User owner = userService.getEntity(ownerId);
        Bill bill = new Bill(owner, request.name().trim(), request.description(), request.category(), request.amount(),
            request.firstDueDate(), request.recurrence(), request.totalInstallments());
        LocalDate dueDate = request.firstDueDate();
        for (int number = 1; number <= generatedInstallments; number++) {
            bill.getInstallments().add(new Installment(bill, number, dueDate, request.amount()));
            dueDate = request.recurrence().nextDate(dueDate);
        }
        return BillResponse.from(billRepository.save(bill));
    }

    @Transactional(readOnly = true)
    public List<BillResponse> list(UUID ownerId) {
        userService.getEntity(ownerId);
        return billRepository.findByOwnerIdOrderByCreatedAtDesc(ownerId).stream().map(BillResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public BillResponse get(UUID ownerId, UUID billId) {
        return BillResponse.from(findOwned(ownerId, billId));
    }

    @Transactional
    public void delete(UUID ownerId, UUID billId) {
        billRepository.delete(findOwned(ownerId, billId));
    }

    @Transactional
    public InstallmentResponse pay(UUID ownerId, UUID installmentId) {
        Installment installment = installmentRepository.findByIdAndBillOwnerId(installmentId, ownerId)
            .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Parcela não encontrada."));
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

    private Bill findOwned(UUID ownerId, UUID billId) {
        return billRepository.findByIdAndOwnerId(billId, ownerId)
            .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Conta não encontrada."));
    }
}
