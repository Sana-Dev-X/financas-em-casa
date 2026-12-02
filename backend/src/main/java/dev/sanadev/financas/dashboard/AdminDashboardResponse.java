package dev.sanadev.financas.dashboard;

import java.math.BigDecimal;
import java.util.List;

public record AdminDashboardResponse(
    long totalUsers, BigDecimal pendingTotal, BigDecimal overdueTotal,
    BigDecimal paidThisMonth, List<UserSummaryResponse> users
) {
}
