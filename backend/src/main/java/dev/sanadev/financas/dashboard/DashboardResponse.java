package dev.sanadev.financas.dashboard;

import dev.sanadev.financas.installment.InstallmentResponse;
import java.math.BigDecimal;
import java.util.List;

public record DashboardResponse(
    BigDecimal pendingTotal,
    BigDecimal pendingThisMonth,
    BigDecimal overdueTotal,
    BigDecimal paidThisMonth,
    long pendingCount,
    long overdueCount,
    List<InstallmentResponse> upcomingInstallments
) {
}
