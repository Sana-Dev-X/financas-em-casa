package dev.sanadev.financas.dashboard;

import dev.sanadev.financas.bill.BillResponse;
import dev.sanadev.financas.bill.BillService;
import dev.sanadev.financas.common.CurrentUser;
import java.util.List;
import java.util.UUID;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class DashboardController {
    private final DashboardService dashboardService;
    private final BillService billService;

    public DashboardController(DashboardService dashboardService, BillService billService) {
        this.dashboardService = dashboardService;
        this.billService = billService;
    }

    @GetMapping("/dashboard")
    public DashboardResponse dashboard(Authentication authentication) {
        return dashboardService.forUser(CurrentUser.id(authentication));
    }

    @GetMapping("/admin/dashboard")
    public AdminDashboardResponse adminDashboard() {
        return dashboardService.adminOverview();
    }

    @GetMapping("/admin/users/{userId}/dashboard")
    public DashboardResponse userDashboard(@PathVariable UUID userId) {
        return dashboardService.forUser(userId);
    }

    @GetMapping("/admin/users/{userId}/bills")
    public List<BillResponse> userBills(@PathVariable UUID userId) {
        return billService.list(userId);
    }
}
