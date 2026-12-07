package dev.sanadev.financas;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.sanadev.financas.auth.AuthService;
import dev.sanadev.financas.auth.RegisterRequest;
import dev.sanadev.financas.bill.ApprovalStatus;
import dev.sanadev.financas.bill.BillResponse;
import dev.sanadev.financas.bill.BillService;
import dev.sanadev.financas.bill.Category;
import dev.sanadev.financas.bill.CreateBillRequest;
import dev.sanadev.financas.bill.RecurrenceType;
import dev.sanadev.financas.bill.UpdateBillRequest;
import dev.sanadev.financas.common.ApiException;
import dev.sanadev.financas.dashboard.DashboardService;
import dev.sanadev.financas.income.IncomeRecurrence;
import dev.sanadev.financas.income.IncomeRequest;
import dev.sanadev.financas.income.IncomeResponse;
import dev.sanadev.financas.income.IncomeService;
import dev.sanadev.financas.income.IncomeType;
import dev.sanadev.financas.installment.InstallmentResponse;
import dev.sanadev.financas.installment.InstallmentStatus;
import dev.sanadev.financas.report.MonthlyReportResponse;
import dev.sanadev.financas.report.ReportService;
import dev.sanadev.financas.user.UserResponse;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class FinanceManagementIntegrationTest {
    @Autowired AuthService authService;
    @Autowired BillService billService;
    @Autowired IncomeService incomeService;
    @Autowired DashboardService dashboardService;
    @Autowired ReportService reportService;

    @Test
    void shouldEditPaidInstallmentsWithoutChangingPaymentMetadataAndRejectInvalidReduction() {
        UserResponse user = register("Maria", "maria-edit@example.com");
        BillResponse bill = billService.create(user.id(), new CreateBillRequest("Curso", null, Category.EDUCATION,
            new BigDecimal("250.00"), LocalDate.of(2026, 12, 10), RecurrenceType.NONE, 3, null, null));
        InstallmentResponse originalPaid = bill.installments().get(1);
        billService.pay(user.id(), originalPaid.id());
        Instant paidAt = billService.get(user.id(), bill.id()).installments().get(1).paidAt();

        BillResponse updated = billService.update(user.id(), bill.id(), new UpdateBillRequest("Curso atualizado",
            "Nova descrição", Category.EDUCATION, new BigDecimal("350.00"), LocalDate.of(2027, 1, 15),
            RecurrenceType.MONTHLY, 4, "https://cursos.exemplo.com/pagamento"));

        assertEquals(4, updated.installments().size());
        InstallmentResponse preserved = updated.installments().stream()
            .filter(item -> item.number() == 2).findFirst().orElseThrow();
        assertEquals(InstallmentStatus.PAID, preserved.status());
        assertEquals(new BigDecimal("350.00"), preserved.amount());
        assertEquals(LocalDate.of(2027, 2, 15), preserved.dueDate());
        assertEquals(paidAt, preserved.paidAt());
        assertTrue(updated.installments().stream().filter(item -> item.status() == InstallmentStatus.PENDING)
            .allMatch(item -> item.amount().equals(new BigDecimal("350.00"))));
        assertEquals("https://cursos.exemplo.com/pagamento", updated.portalLink());

        assertThrows(ApiException.class, () -> billService.update(user.id(), bill.id(), new UpdateBillRequest(
            "Curso", null, Category.EDUCATION, new BigDecimal("350.00"), LocalDate.of(2027, 1, 15),
            RecurrenceType.MONTHLY, 1, null)));
    }

    @Test
    void shouldRejectUnsafePortalLink() {
        UserResponse user = register("Segurança", "seguranca@example.com");
        assertThrows(ApiException.class, () -> billService.create(user.id(), new CreateBillRequest("Suspeita", null,
            Category.OTHER, BigDecimal.TEN, LocalDate.now(), RecurrenceType.NONE, 1, "javascript:alert(1)", null)));
        assertThrows(ApiException.class, () -> billService.create(user.id(), new CreateBillRequest("Suspeita", null,
            Category.OTHER, BigDecimal.TEN, LocalDate.now(), RecurrenceType.NONE, 1, "/portal-interno", null)));
    }

    @Test
    void shouldRequireRecipientApprovalAndExcludePendingBillFromTotals() {
        UserResponse creator = register("Criador", "criador@example.com");
        UserResponse recipient = register("Destinatário", "destinatario@example.com");
        UserResponse other = register("Terceiro", "terceiro@example.com");
        BigDecimal adminTotalBefore = dashboardService.adminOverview().pendingTotal();

        BillResponse pending = billService.create(creator.id(), new CreateBillRequest("Internet compartilhada", null,
            Category.UTILITIES, new BigDecimal("200.00"), LocalDate.now().plusDays(5), RecurrenceType.MONTHLY, 2,
            "https://internet.exemplo.com", "DESTINATARIO@example.com"));

        assertEquals(ApprovalStatus.PENDING_APPROVAL, pending.approvalStatus());
        assertTrue(pending.installments().isEmpty());
        assertEquals(BigDecimal.ZERO, dashboardService.forUser(recipient.id()).pendingTotal());
        assertEquals(adminTotalBefore, dashboardService.adminOverview().pendingTotal());
        assertTrue(billService.list(recipient.id()).isEmpty());
        assertEquals(1, billService.incoming(recipient.id()).size());
        assertEquals(1, billService.outgoing(creator.id()).size());
        assertThrows(ApiException.class, () -> billService.approve(creator.id(), pending.id()));
        assertThrows(ApiException.class, () -> billService.reject(other.id(), pending.id()));

        BillResponse approved = billService.approve(recipient.id(), pending.id());
        assertEquals(ApprovalStatus.APPROVED, approved.approvalStatus());
        assertEquals(2, approved.installments().size());
        assertEquals(new BigDecimal("400.00"), dashboardService.forUser(recipient.id()).pendingTotal());
        assertThrows(ApiException.class, () -> billService.pay(creator.id(), approved.installments().get(0).id()));
        billService.pay(recipient.id(), approved.installments().get(0).id());
        assertEquals(new BigDecimal("200.00"), dashboardService.forUser(recipient.id()).pendingTotal());

        BillResponse rejected = billService.create(creator.id(), new CreateBillRequest("Outra conta", null,
            Category.OTHER, BigDecimal.TEN, LocalDate.now(), RecurrenceType.NONE, 1, null, recipient.email()));
        billService.reject(recipient.id(), rejected.id());
        assertEquals(ApprovalStatus.REJECTED, billService.outgoing(creator.id()).stream()
            .filter(item -> item.id().equals(rejected.id())).findFirst().orElseThrow().approvalStatus());
        assertEquals(new BigDecimal("200.00"), dashboardService.forUser(recipient.id()).pendingTotal());
    }

    @Test
    void shouldCalculateCashBalancesAndUseEffectivePaymentDate() {
        UserResponse user = register("Caixa", "caixa@example.com");
        YearMonth current = YearMonth.now();
        YearMonth previous = current.minusMonths(1);
        BillResponse bill = billService.create(user.id(), new CreateBillRequest("Conta atrasada", null, Category.OTHER,
            new BigDecimal("100.00"), previous.atDay(15), RecurrenceType.NONE, 1, null, null));
        IncomeResponse salary = incomeService.create(user.id(), new IncomeRequest("Salário", IncomeType.SALARY,
            new BigDecimal("1000.00"), current.atDay(5), IncomeRecurrence.MONTHLY));
        incomeService.create(user.id(), new IncomeRequest("Freelance previsto", IncomeType.OTHER,
            new BigDecimal("200.00"), current.atDay(20), IncomeRecurrence.NONE));

        incomeService.receive(user.id(), salary.id());
        billService.pay(user.id(), bill.installments().get(0).id());
        List<MonthlyReportResponse> report = reportService.monthly(user.id(), previous.toString(), current.toString());
        MonthlyReportResponse previousReport = report.get(0);
        MonthlyReportResponse currentReport = report.get(1);

        assertEquals(new BigDecimal("100.00"), previousReport.expectedBills());
        assertEquals(BigDecimal.ZERO, previousReport.paidExpenses());
        assertEquals(BigDecimal.ZERO, currentReport.expectedBills());
        assertEquals(new BigDecimal("100.00"), currentReport.paidExpenses());
        assertEquals(new BigDecimal("1200.00"), currentReport.expectedIncomes());
        assertEquals(new BigDecimal("1000.00"), currentReport.receivedIncomes());
        assertEquals(new BigDecimal("1200.00"), currentReport.projectedBalance());
        assertEquals(new BigDecimal("900.00"), currentReport.actualBalance());

        List<IncomeResponse> incomes = incomeService.list(user.id());
        assertEquals(13, incomes.stream().filter(item -> item.type() == IncomeType.SALARY).count());
        IncomeResponse nextSalary = incomes.stream().filter(item -> !item.received() && item.type() == IncomeType.SALARY)
            .findFirst().orElseThrow();
        assertEquals(current.plusMonths(12).atDay(5), nextSalary.receiptDate());
        assertFalse(nextSalary.received());
        IncomeResponse receivedSalary = incomes.stream().filter(IncomeResponse::received).findFirst().orElseThrow();
        IncomeResponse corrected = incomeService.update(user.id(), receivedSalary.id(),
            new dev.sanadev.financas.income.UpdateIncomeRequest("Salário corrigido", IncomeType.SALARY,
                new BigDecimal("1100.00"), current.atDay(5), IncomeRecurrence.MONTHLY,
                dev.sanadev.financas.income.IncomeEditScope.OCCURRENCE));
        assertTrue(corrected.received());
        assertEquals(receivedSalary.receivedAt(), corrected.receivedAt());
        incomeService.delete(user.id(), receivedSalary.id());
        assertTrue(incomeService.list(user.id()).stream().noneMatch(item -> item.id().equals(receivedSalary.id())));
    }

    private UserResponse register(String name, String email) {
        return authService.register(new RegisterRequest(name, email, "SenhaSegura123"));
    }
}
