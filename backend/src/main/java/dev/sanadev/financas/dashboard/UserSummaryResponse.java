package dev.sanadev.financas.dashboard;

import dev.sanadev.financas.user.Role;
import java.math.BigDecimal;
import java.util.UUID;

public record UserSummaryResponse(
    UUID id, String name, String email, Role role,
    BigDecimal pendingTotal, BigDecimal overdueTotal, long pendingCount
) {
}
