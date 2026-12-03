package dev.sanadev.financas;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.sanadev.financas.auth.AuthService;
import dev.sanadev.financas.auth.RegisterRequest;
import dev.sanadev.financas.bill.BillService;
import dev.sanadev.financas.bill.Category;
import dev.sanadev.financas.bill.CreateBillRequest;
import dev.sanadev.financas.bill.RecurrenceType;
import dev.sanadev.financas.dashboard.DashboardService;
import dev.sanadev.financas.income.IncomeEditScope;
import dev.sanadev.financas.income.IncomeRecurrence;
import dev.sanadev.financas.income.IncomeRequest;
import dev.sanadev.financas.income.IncomeResponse;
import dev.sanadev.financas.income.IncomeService;
import dev.sanadev.financas.income.IncomeType;
import dev.sanadev.financas.income.UpdateIncomeRequest;
import dev.sanadev.financas.report.ReportService;
import dev.sanadev.financas.user.UserResponse;
import java.math.BigDecimal;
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
class IncomeSeriesIntegrationTest {
    @Autowired AuthService authService;
    @Autowired IncomeService incomeService;
    @Autowired ReportService reportService;
    @Autowired BillService billService;
    @Autowired DashboardService dashboardService;

    @Test
    void shouldProjectEveryMonthAndUseLastValidDay() {
        UserResponse user = register("Salário", "salario-serie@example.com");
        incomeService.create(user.id(), new IncomeRequest("Salário", IncomeType.SALARY, new BigDecimal("3000.00"),
            LocalDate.of(2027, 1, 31), IncomeRecurrence.MONTHLY));

        var report = reportService.monthly(user.id(), "2027-01", "2027-03");
        assertEquals(3, report.size());
        assertTrue(report.stream().allMatch(item -> item.expectedIncomes().equals(new BigDecimal("3000.00"))));
        assertTrue(report.stream().allMatch(item -> item.receivedIncomes().equals(BigDecimal.ZERO)));

        List<IncomeResponse> incomes = incomeService.list(user.id());
        assertEquals(LocalDate.of(2027, 2, 28), findMonth(incomes, YearMonth.of(2027, 2)).receiptDate());
        assertEquals(LocalDate.of(2027, 3, 31), findMonth(incomes, YearMonth.of(2027, 3)).receiptDate());
        assertFalse(findMonth(incomes, YearMonth.of(2027, 4)).received());
    }

    @Test
    void shouldEditOneOccurrenceOrWholePendingSeriesWithoutChangingReceivedIncome() {
        UserResponse user = register("Série", "edicao-serie@example.com");
        IncomeResponse january = incomeService.create(user.id(), new IncomeRequest("Salário", IncomeType.SALARY,
            new BigDecimal("3000.00"), LocalDate.of(2026, 1, 31), IncomeRecurrence.MONTHLY));
        reportService.monthly(user.id(), "2026-01", "2026-05");
        List<IncomeResponse> initial = incomeService.list(user.id());
        IncomeResponse february = findMonth(initial, YearMonth.of(2026, 2));

        incomeService.update(user.id(), february.id(), new UpdateIncomeRequest("Salário", IncomeType.SALARY,
            new BigDecimal("3500.00"), LocalDate.of(2026, 2, 10), IncomeRecurrence.MONTHLY, IncomeEditScope.OCCURRENCE));
        List<IncomeResponse> afterSingleEdit = incomeService.list(user.id());
        assertEquals(new BigDecimal("3500.00"), findMonth(afterSingleEdit, YearMonth.of(2026, 2)).amount());
        assertEquals(new BigDecimal("3000.00"), findMonth(afterSingleEdit, YearMonth.of(2026, 3)).amount());
        assertEquals(LocalDate.of(2026, 3, 31), findMonth(afterSingleEdit, YearMonth.of(2026, 3)).receiptDate());

        incomeService.receive(user.id(), january.id());
        incomeService.update(user.id(), february.id(), new UpdateIncomeRequest("Salário reajustado", IncomeType.SALARY,
            new BigDecimal("4000.00"), LocalDate.of(2026, 2, 15), IncomeRecurrence.MONTHLY, IncomeEditScope.SERIES));
        List<IncomeResponse> afterSeriesEdit = incomeService.list(user.id());
        IncomeResponse receivedJanuary = findMonth(afterSeriesEdit, YearMonth.of(2026, 1));
        assertEquals(new BigDecimal("3000.00"), receivedJanuary.amount());
        assertEquals(LocalDate.of(2026, 1, 31), receivedJanuary.receiptDate());
        assertTrue(receivedJanuary.received());
        for (int month = 2; month <= 5; month++) {
            IncomeResponse occurrence = findMonth(afterSeriesEdit, YearMonth.of(2026, month));
            assertEquals("Salário reajustado", occurrence.description());
            assertEquals(new BigDecimal("4000.00"), occurrence.amount());
            assertEquals(LocalDate.of(2026, month, 15), occurrence.receiptDate());
        }

        IncomeResponse may = findMonth(afterSeriesEdit, YearMonth.of(2026, 5));
        incomeService.delete(user.id(), may.id());
        assertEquals(BigDecimal.ZERO, reportService.monthly(user.id(), "2026-05", "2026-05").get(0).expectedIncomes());
        assertTrue(incomeService.list(user.id()).stream()
            .noneMatch(item -> YearMonth.from(item.receiptDate()).equals(YearMonth.of(2026, 5))));
    }

    @Test
    void shouldShowOnlyPendingInstallmentsOfCurrentMonthInDashboardCard() {
        UserResponse user = register("Dashboard", "dashboard-mes@example.com");
        YearMonth current = YearMonth.now();
        var bill = billService.create(user.id(), new CreateBillRequest("Plano", null, Category.HEALTH,
            new BigDecimal("150.00"), current.atDay(10), RecurrenceType.MONTHLY, 2, null, null));
        billService.create(user.id(), new CreateBillRequest("Conta futura", null, Category.OTHER,
            new BigDecimal("50.00"), current.plusMonths(2).atDay(10), RecurrenceType.NONE, 1, null, null));

        var dashboard = dashboardService.forUser(user.id());
        assertEquals(new BigDecimal("350.00"), dashboard.pendingTotal());
        assertEquals(new BigDecimal("150.00"), dashboard.pendingThisMonth());

        billService.pay(user.id(), bill.installments().get(0).id());
        dashboard = dashboardService.forUser(user.id());
        assertEquals(new BigDecimal("200.00"), dashboard.pendingTotal());
        assertEquals(BigDecimal.ZERO, dashboard.pendingThisMonth());
    }

    private IncomeResponse findMonth(List<IncomeResponse> incomes, YearMonth month) {
        return incomes.stream().filter(item -> YearMonth.from(item.receiptDate()).equals(month))
            .findFirst().orElseThrow();
    }

    private UserResponse register(String name, String email) {
        return authService.register(new RegisterRequest(name, email, "SenhaSegura123"));
    }
}
