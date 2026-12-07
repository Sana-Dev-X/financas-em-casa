package dev.sanadev.financas.bill;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record TransferBillRequest(
    @NotBlank @Email @Size(max = 160) String targetUserEmail
) {
}
