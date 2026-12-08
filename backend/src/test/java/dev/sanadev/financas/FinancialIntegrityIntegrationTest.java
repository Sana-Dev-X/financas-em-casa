package dev.sanadev.financas;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.sanadev.financas.audit.AuditAction;
import dev.sanadev.financas.audit.AuditEntityType;
import dev.sanadev.financas.audit.AuditService;
import dev.sanadev.financas.auth.AuthService;
import dev.sanadev.financas.auth.RegisterRequest;
import dev.sanadev.financas.bill.BillResponse;
import dev.sanadev.financas.bill.BillService;
import dev.sanadev.financas.bill.BillVisibility;
import dev.sanadev.financas.bill.Category;
import dev.sanadev.financas.bill.CreateBillRequest;
import dev.sanadev.financas.bill.RecurrenceType;
import dev.sanadev.financas.common.ApiException;
import dev.sanadev.financas.dashboard.DashboardService;
import dev.sanadev.financas.income.IncomeRecurrence;
import dev.sanadev.financas.income.IncomeRequest;
import dev.sanadev.financas.income.IncomeResponse;
import dev.sanadev.financas.income.IncomeService;
import dev.sanadev.financas.income.IncomeType;
import dev.sanadev.financas.installment.InstallmentStatus;
import dev.sanadev.financas.report.ReportService;
import dev.sanadev.financas.user.UserResponse;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@ActiveProfiles("test")
@TestPropertySource(properties = "app.time-zone=America/Sao_Paulo")
@Transactional
class FinancialIntegrityIntegrationTest {
    @Autowired AuthService authService;
    @Autowired BillService billService;
    @Autowired IncomeService incomeService;
    @Autowired AuditService auditService;
    @Autowired DashboardService dashboardService;
    @Autowired ReportService reportService;
    @Autowired Clock clock;

    @Test
    void shouldReverseAndPayContinuousRecurrenceAgainWithoutDuplicatingInstallment() {
        UserResponse user = register("Recorrência", "recorrencia-estorno@example.com");
        BillResponse bill = billService.create(user.id(), new CreateBillRequest("Internet", null, Category.UTILITIES,
            new BigDecimal("99.90"), LocalDate.of(2026, 12, 5), RecurrenceType.MONTHLY, null, null, null));
        var firstId = bill.installments().get(0).id();

        billService.pay(user.id(), firstId);
        assertEquals(2, billService.get(user.id(), bill.id()).installments().size());
        var reversed = billService.reversePayment(user.id(), firstId);
        assertEquals(InstallmentStatus.PENDING, reversed.status());
        assertNull(reversed.paidAt());
        assertEquals(1, billService.get(user.id(), bill.id()).installments().size());

        billService.pay(user.id(), firstId);
        BillResponse paidAgain = billService.get(user.id(), bill.id());
        assertEquals(2, paidAgain.installments().size());
        assertEquals(2, paidAgain.installments().stream().map(item -> item.number()).distinct().count());
        var logs = auditService.history(user.id(), AuditEntityType.BILL, bill.id());
        assertEquals(2, logs.stream().filter(log -> log.action() == AuditAction.PAID).count());
        assertEquals(1, logs.stream().filter(log -> log.action() == AuditAction.PAYMENT_REVERSED).count());
    }

    @Test
    void shouldArchiveWithoutLosingPaidHistoryAndRestorePendingInstallments() {
        UserResponse user = register("Arquivamento", "arquivamento@example.com");
        YearMonth current = YearMonth.now(clock);
        YearMonth previous = current.minusMonths(1);
        BillResponse bill = billService.create(user.id(), new CreateBillRequest("Plano", null, Category.HEALTH,
            new BigDecimal("100.00"), previous.atDay(10), RecurrenceType.MONTHLY, 2, null, null));
        billService.pay(user.id(), bill.installments().get(1).id());

        BillResponse archived = billService.archive(user.id(), bill.id());
        assertTrue(archived.archivedAt() != null);
        assertTrue(billService.list(user.id(), BillVisibility.ACTIVE).isEmpty());
        assertEquals(1, billService.list(user.id(), BillVisibility.ARCHIVED).size());
        assertEquals(1, billService.list(user.id(), BillVisibility.ALL).size());
        var dashboard = dashboardService.forUser(user.id());
        assertEquals(BigDecimal.ZERO, dashboard.pendingTotal());
        assertEquals(new BigDecimal("100.00"), dashboard.paidThisMonth());
        assertTrue(dashboard.upcomingInstallments().isEmpty());
        assertEquals(new BigDecimal("100.00"),
            reportService.monthly(user.id(), previous.toString(), previous.toString()).get(0).expectedBills());
        assertEquals(new BigDecimal("100.00"),
            reportService.monthly(user.id(), current.toString(), current.toString()).get(0).expectedBills());

        BillResponse restored = billService.unarchive(user.id(), bill.id());
        assertNull(restored.archivedAt());
        assertEquals(new BigDecimal("100.00"), dashboardService.forUser(user.id()).pendingTotal());
        assertTrue(auditService.history(user.id(), AuditEntityType.BILL, bill.id()).stream()
            .anyMatch(log -> log.action() == AuditAction.ARCHIVED));
        assertTrue(auditService.history(user.id(), AuditEntityType.BILL, bill.id()).stream()
            .anyMatch(log -> log.action() == AuditAction.UNARCHIVED));
    }

    @Test
    void shouldReverseReceivedIncomeWithAudit() {
        UserResponse user = register("Estorno", "receita-estorno@example.com");
        IncomeResponse income = incomeService.create(user.id(), new IncomeRequest("Bônus", IncomeType.OTHER,
            new BigDecimal("1000.00"), LocalDate.of(2026, 12, 5), IncomeRecurrence.NONE));
        incomeService.receive(user.id(), income.id());

        IncomeResponse reversed = incomeService.reverseReceipt(user.id(), income.id());
        assertFalse(reversed.received());
        assertNull(reversed.receivedAt());
        assertTrue(auditService.history(user.id(), AuditEntityType.INCOME, income.id()).stream()
            .anyMatch(log -> log.action() == AuditAction.RECEIPT_REVERSED));
    }

    @Test
    void shouldExposeDeletedHistoryOnlyToItsOwner() {
        UserResponse owner = register("Proprietário", "historico-excluidos@example.com");
        UserResponse other = register("Terceiro", "historico-terceiro@example.com");
        BillResponse bill = billService.create(owner.id(), new CreateBillRequest("Aluguel", null, Category.HOUSING,
            new BigDecimal("1200.00"), LocalDate.of(2026, 12, 5), RecurrenceType.NONE, 1, null, null));
        IncomeResponse income = incomeService.create(owner.id(), new IncomeRequest("Freelance", IncomeType.OTHER,
            new BigDecimal("800.00"), LocalDate.of(2026, 12, 6), IncomeRecurrence.NONE));

        billService.delete(owner.id(), bill.id());
        incomeService.delete(owner.id(), income.id());

        assertTrue(auditService.deleted(owner.id(), AuditEntityType.BILL).stream()
            .anyMatch(entry -> entry.entityId().equals(bill.id())));
        assertTrue(auditService.deleted(owner.id(), AuditEntityType.INCOME).stream()
            .anyMatch(entry -> entry.entityId().equals(income.id())));
        assertTrue(auditService.history(owner.id(), AuditEntityType.BILL, bill.id()).stream()
            .anyMatch(log -> log.action() == AuditAction.DELETED));
        assertTrue(auditService.history(owner.id(), AuditEntityType.INCOME, income.id()).stream()
            .anyMatch(log -> log.action() == AuditAction.DELETED));
        assertTrue(auditService.deleted(other.id(), AuditEntityType.BILL).isEmpty());
        assertThrows(ApiException.class, () -> auditService.history(other.id(), AuditEntityType.BILL, bill.id()));
        assertThrows(ApiException.class, () -> auditService.history(other.id(), AuditEntityType.INCOME, income.id()));
    }

    @Test
    void shouldUseConfiguredTimeZone() {
        assertEquals(ZoneId.of("America/Sao_Paulo"), clock.getZone());
    }

    private UserResponse register(String name, String email) {
        return authService.register(new RegisterRequest(name, email, "SenhaSegura123"));
    }
}
