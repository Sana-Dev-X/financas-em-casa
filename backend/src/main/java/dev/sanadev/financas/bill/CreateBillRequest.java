package dev.sanadev.financas.bill;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;

public record CreateBillRequest(
    @NotBlank @Size(max = 120) String name,
    @Size(max = 500) String description,
    @NotNull Category category,
    @NotNull @DecimalMin("0.01") @Digits(integer = 17, fraction = 2) BigDecimal amount,
    @NotNull LocalDate firstDueDate,
    @NotNull RecurrenceType recurrence,
    @Min(1) @Max(120) Integer totalInstallments,
    @Size(max = 500) String portalLink,
    @Email @Size(max = 160) String targetUserEmail
) {
    public CreateBillRequest withNormalizedInstallments() {
        Integer normalized = recurrence == RecurrenceType.NONE && totalInstallments == null
            ? Integer.valueOf(1) : totalInstallments;
        return new CreateBillRequest(name, description, category, amount, firstDueDate, recurrence, normalized,
            portalLink, targetUserEmail);
    }
}
