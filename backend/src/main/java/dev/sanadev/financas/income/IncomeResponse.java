package dev.sanadev.financas.income;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record IncomeResponse(
    UUID id, UUID seriesId, String description, IncomeType type, BigDecimal amount, LocalDate receiptDate,
    IncomeRecurrence recurrence, Instant receivedAt, boolean received
) {
    public static IncomeResponse from(Income income) {
        return new IncomeResponse(income.getId(), income.getSeries() == null ? null : income.getSeries().getId(),
            income.getDescription(), income.getType(), income.getAmount(), income.getReceiptDate(),
            income.getRecurrence(), income.getReceivedAt(), income.isReceived());
    }
}
