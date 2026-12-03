package dev.sanadev.financas.income;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;

public record UpdateIncomeRequest(
    @NotBlank @Size(max = 120) String description,
    @NotNull IncomeType type,
    @NotNull @DecimalMin("0.01") @Digits(integer = 17, fraction = 2) BigDecimal amount,
    @NotNull LocalDate receiptDate,
    @NotNull IncomeRecurrence recurrence,
    @NotNull IncomeEditScope scope
) {
}
