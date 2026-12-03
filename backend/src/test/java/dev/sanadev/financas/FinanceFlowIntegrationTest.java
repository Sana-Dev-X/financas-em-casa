package dev.sanadev.financas;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.sanadev.financas.auth.AuthResponse;
import dev.sanadev.financas.auth.AuthService;
import dev.sanadev.financas.auth.LoginRequest;
import dev.sanadev.financas.auth.RegisterRequest;
import dev.sanadev.financas.bill.BillResponse;
import dev.sanadev.financas.bill.BillService;
import dev.sanadev.financas.bill.Category;
import dev.sanadev.financas.bill.CreateBillRequest;
import dev.sanadev.financas.bill.RecurrenceType;
import dev.sanadev.financas.common.ApiException;
import dev.sanadev.financas.dashboard.DashboardService;
import dev.sanadev.financas.user.Role;
import dev.sanadev.financas.user.UserResponse;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class FinanceFlowIntegrationTest {
    @Autowired AuthService authService;
    @Autowired BillService billService;
    @Autowired DashboardService dashboardService;

    @Test
    void shouldRegisterBasicUserAuthenticateAndGenerateFixedInstallments() {
        UserResponse user = authService.register(new RegisterRequest("Maria", "maria@example.com", "SenhaSegura123"));
        assertEquals(Role.BASIC, user.role());

        AuthResponse auth = authService.login(new LoginRequest("MARIA@example.com", "SenhaSegura123"));
        assertNotNull(auth.token());
        assertEquals(user.id(), auth.user().id());

        BillResponse bill = billService.create(user.id(), new CreateBillRequest(
            "Curso", "Parcelamento do curso", Category.EDUCATION, new BigDecimal("250.00"),
            LocalDate.of(2026, 12, 10), RecurrenceType.NONE, 3, null, null));

        assertEquals(3, bill.installments().size());
        assertEquals(LocalDate.of(2027, 2, 10), bill.installments().get(2).dueDate());
        assertEquals(new BigDecimal("750.00"), dashboardService.forUser(user.id()).pendingTotal());

        billService.pay(user.id(), bill.installments().get(0).id());
        assertEquals(new BigDecimal("500.00"), dashboardService.forUser(user.id()).pendingTotal());
        assertEquals(new BigDecimal("250.00"), dashboardService.forUser(user.id()).paidThisMonth());
    }

    @Test
    void shouldGenerateNextInstallmentOnlyAfterPayingOpenEndedRecurrence() {
        UserResponse user = authService.register(new RegisterRequest("João", "joao@example.com", "SenhaSegura123"));
        BillResponse bill = billService.create(user.id(), new CreateBillRequest(
            "Internet", null, Category.UTILITIES, new BigDecimal("99.90"),
            LocalDate.of(2026, 12, 5), RecurrenceType.MONTHLY, null, "https://portal.exemplo.com", null));
        assertEquals(1, bill.installments().size());

        billService.pay(user.id(), bill.installments().get(0).id());
        BillResponse updated = billService.get(user.id(), bill.id());
        assertEquals(2, updated.installments().size());
        assertEquals(LocalDate.of(2027, 1, 5), updated.installments().get(1).dueDate());
        assertEquals(new BigDecimal("99.90"), dashboardService.forUser(user.id()).pendingTotal());
        assertEquals("https://portal.exemplo.com", updated.portalLink());
    }

    @Test
    void shouldRejectDuplicateEmailAndProtectBillOwnership() {
        authService.register(new RegisterRequest("Maria", "maria@example.com", "SenhaSegura123"));
        assertThrows(ApiException.class, () -> authService.register(
            new RegisterRequest("Outra", "maria@example.com", "OutraSenha123")));

        UserResponse other = authService.register(new RegisterRequest("João", "joao@example.com", "SenhaSegura123"));
        BillResponse bill = billService.create(other.id(), new CreateBillRequest(
            "Aluguel", null, Category.HOUSING, new BigDecimal("1200.00"),
            LocalDate.of(2026, 12, 5), RecurrenceType.MONTHLY, 12, null, null));
        UserResponse maria = authService.login(new LoginRequest("maria@example.com", "SenhaSegura123")).user();
        assertThrows(ApiException.class, () -> billService.get(maria.id(), bill.id()));
    }

    @Test
    void shouldExposeConsolidatedAndIndividualDataToAdminService() {
        UserResponse user = authService.register(new RegisterRequest("Maria", "maria@example.com", "SenhaSegura123"));
        billService.create(user.id(), new CreateBillRequest(
            "Plano de saúde", null, Category.HEALTH, new BigDecimal("300.00"),
            LocalDate.now().plusDays(5), RecurrenceType.MONTHLY, 2, null, null));

        var overview = dashboardService.adminOverview();
        assertTrue(overview.totalUsers() >= 2);
        assertTrue(overview.users().stream().anyMatch(item -> item.id().equals(user.id())));
        assertEquals(new BigDecimal("600.00"), dashboardService.forUser(user.id()).pendingTotal());
        assertEquals(UUID.class, user.id().getClass());
    }
}
