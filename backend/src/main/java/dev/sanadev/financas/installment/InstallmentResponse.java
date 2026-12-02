package dev.sanadev.financas.installment;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record InstallmentResponse(
    UUID id, UUID billId, String billName, UUID ownerId, String ownerName,
    int number, LocalDate dueDate, BigDecimal amount, InstallmentStatus status, Instant paidAt
) {
    public static InstallmentResponse from(Installment installment) {
        return new InstallmentResponse(
            installment.getId(), installment.getBill().getId(), installment.getBill().getName(),
            installment.getBill().getOwner().getId(), installment.getBill().getOwner().getName(),
            installment.getNumber(), installment.getDueDate(), installment.getAmount(),
            installment.getStatus(), installment.getPaidAt());
    }
}
