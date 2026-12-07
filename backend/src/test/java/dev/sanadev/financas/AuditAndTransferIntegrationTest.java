package dev.sanadev.financas;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.sanadev.financas.audit.AuditAction;
import dev.sanadev.financas.audit.AuditEntityType;
import dev.sanadev.financas.audit.AuditLogRepository;
import dev.sanadev.financas.audit.AuditService;
import dev.sanadev.financas.auth.AuthService;
import dev.sanadev.financas.auth.RegisterRequest;
import dev.sanadev.financas.bill.BillResponse;
import dev.sanadev.financas.bill.BillService;
import dev.sanadev.financas.bill.Category;
import dev.sanadev.financas.bill.CreateBillRequest;
import dev.sanadev.financas.bill.RecurrenceType;
import dev.sanadev.financas.bill.TransferBillRequest;
import dev.sanadev.financas.bill.TransferStatus;
import dev.sanadev.financas.bill.UpdateBillRequest;
import dev.sanadev.financas.common.ApiException;
import dev.sanadev.financas.income.IncomeEditScope;
import dev.sanadev.financas.income.IncomeRecurrence;
import dev.sanadev.financas.income.IncomeRequest;
import dev.sanadev.financas.income.IncomeResponse;
import dev.sanadev.financas.income.IncomeService;
import dev.sanadev.financas.income.IncomeType;
import dev.sanadev.financas.income.UpdateIncomeRequest;
import dev.sanadev.financas.installment.InstallmentResponse;
import dev.sanadev.financas.installment.InstallmentStatus;
import dev.sanadev.financas.user.UserResponse;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class AuditAndTransferIntegrationTest {
    @Autowired AuthService authService;
    @Autowired BillService billService;
    @Autowired IncomeService incomeService;
    @Autowired AuditService auditService;
    @Autowired AuditLogRepository auditLogRepository;

    @Test
    void shouldEditPaidInstallmentAndPreserveConfirmationWithAudit() {
        UserResponse user = register("Pagamento", "pagamento-auditado@example.com");
        BillResponse bill = billService.create(user.id(), new CreateBillRequest("Curso pago", null, Category.EDUCATION,
            new BigDecimal("250.00"), LocalDate.of(2026, 12, 10), RecurrenceType.NONE, 1, null, null));
        billService.pay(user.id(), bill.installments().get(0).id());
        Instant paidAt = billService.get(user.id(), bill.id()).installments().get(0).paidAt();

        BillResponse updated = billService.update(user.id(), bill.id(), new UpdateBillRequest("Curso corrigido", null,
            Category.EDUCATION, new BigDecimal("350.00"), LocalDate.of(2027, 1, 15), RecurrenceType.NONE, 1, null));
        InstallmentResponse paid = updated.installments().get(0);
        assertEquals(InstallmentStatus.PAID, paid.status());
        assertEquals(paidAt, paid.paidAt());
        assertEquals(new BigDecimal("350.00"), paid.amount());
        assertEquals(LocalDate.of(2027, 1, 15), paid.dueDate());
        assertTrue(auditService.history(user.id(), AuditEntityType.BILL, bill.id()).stream()
            .anyMatch(log -> log.action() == AuditAction.UPDATED && log.previousValues().contains("250.00")
                && log.currentValues().contains("350.00")));
    }

    @Test
    void shouldEditAndDeleteReceivedIncomeWithDurableAudit() {
        UserResponse user = register("Receita", "receita-auditada@example.com");
        IncomeResponse income = incomeService.create(user.id(), new IncomeRequest("Bônus", IncomeType.OTHER,
            new BigDecimal("1000.00"), LocalDate.of(2026, 12, 5), IncomeRecurrence.NONE));
        incomeService.receive(user.id(), income.id());
        Instant receivedAt = incomeService.list(user.id()).get(0).receivedAt();

        IncomeResponse updated = incomeService.update(user.id(), income.id(), new UpdateIncomeRequest("Bônus corrigido",
            IncomeType.OTHER, new BigDecimal("1200.00"), LocalDate.of(2026, 12, 6), IncomeRecurrence.NONE,
            IncomeEditScope.OCCURRENCE));
        assertTrue(updated.received());
        assertEquals(receivedAt, updated.receivedAt());
        assertEquals(new BigDecimal("1200.00"), updated.amount());
        incomeService.delete(user.id(), income.id());

        var logs = auditLogRepository.findByEntityTypeAndEntityIdOrderByOccurredAtDesc(AuditEntityType.INCOME, income.id());
        assertTrue(logs.stream().anyMatch(log -> log.getAction() == AuditAction.RECEIVED));
        assertTrue(logs.stream().anyMatch(log -> log.getAction() == AuditAction.UPDATED
            && log.getPreviousValues().contains("1000.00") && log.getCurrentValues().contains("1200.00")));
        assertTrue(logs.stream().anyMatch(log -> log.getAction() == AuditAction.DELETED
            && log.getPreviousValues().contains("Bônus corrigido")));
    }

    @Test
    void shouldTransferOwnershipOnlyAfterRecipientApproval() {
        UserResponse owner = register("Proprietário", "dono-transferencia@example.com");
        UserResponse recipient = register("Novo dono", "novo-dono@example.com");
        UserResponse other = register("Terceiro", "terceiro-transferencia@example.com");
        BillResponse bill = billService.create(owner.id(), new CreateBillRequest("Internet", null, Category.UTILITIES,
            new BigDecimal("100.00"), LocalDate.of(2026, 12, 5), RecurrenceType.MONTHLY, 2, null, null));

        BillResponse pending = billService.requestTransfer(owner.id(), bill.id(), new TransferBillRequest(recipient.email()));
        assertEquals(owner.id(), pending.ownerId());
        assertEquals(TransferStatus.PENDING_APPROVAL, pending.transferStatus());
        assertEquals(1, billService.incoming(recipient.id()).size());
        assertThrows(ApiException.class, () -> billService.requestTransfer(other.id(), bill.id(),
            new TransferBillRequest(recipient.email())));
        assertThrows(ApiException.class, () -> billService.approveTransfer(other.id(), bill.id()));

        BillResponse approved = billService.approveTransfer(recipient.id(), bill.id());
        assertEquals(recipient.id(), approved.ownerId());
        assertEquals(TransferStatus.APPROVED, approved.transferStatus());
        assertEquals(2, approved.installments().size());
        assertTrue(billService.list(owner.id()).isEmpty());
        assertEquals(1, billService.list(recipient.id()).size());
        assertTrue(auditService.history(owner.id(), AuditEntityType.BILL, bill.id()).stream()
            .anyMatch(log -> log.action() == AuditAction.TRANSFER_APPROVED));
    }

    @Test
    void shouldKeepOwnerWhenTransferIsRejected() {
        UserResponse owner = register("Proprietário", "dono-rejeicao@example.com");
        UserResponse recipient = register("Destinatário", "destino-rejeicao@example.com");
        BillResponse bill = billService.create(owner.id(), new CreateBillRequest("Aluguel", null, Category.HOUSING,
            new BigDecimal("1500.00"), LocalDate.of(2026, 12, 5), RecurrenceType.MONTHLY, 2, null, null));
        billService.requestTransfer(owner.id(), bill.id(), new TransferBillRequest(recipient.email()));

        BillResponse rejected = billService.rejectTransfer(recipient.id(), bill.id());
        assertEquals(owner.id(), rejected.ownerId());
        assertEquals(TransferStatus.REJECTED, rejected.transferStatus());
        assertEquals(1, billService.list(owner.id()).size());
        assertTrue(billService.list(recipient.id()).isEmpty());
        assertTrue(auditService.history(owner.id(), AuditEntityType.BILL, bill.id()).stream()
            .anyMatch(log -> log.action() == AuditAction.TRANSFER_REJECTED));
    }

    private UserResponse register(String name, String email) {
        return authService.register(new RegisterRequest(name, email, "SenhaSegura123"));
    }
}
