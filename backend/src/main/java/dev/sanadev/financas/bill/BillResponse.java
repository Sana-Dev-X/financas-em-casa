package dev.sanadev.financas.bill;

import dev.sanadev.financas.installment.InstallmentResponse;
import dev.sanadev.financas.installment.InstallmentStatus;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

public record BillResponse(
    UUID id, UUID ownerId, String ownerName, UUID createdById, String createdByName,
    ApprovalStatus approvalStatus, Instant respondedAt, String name, String description, String portalLink,
    Category category, BigDecimal amount, LocalDate firstDueDate, RecurrenceType recurrence, Integer totalInstallments,
    long paidInstallments, long pendingInstallments, BigDecimal pendingAmount,
    UUID transferRecipientId, String transferRecipientName, UUID transferRequestedById, String transferRequestedByName,
    TransferStatus transferStatus, Instant transferRequestedAt, Instant transferRespondedAt, Instant archivedAt,
    List<InstallmentResponse> installments
) {
    public static BillResponse from(Bill bill) {
        List<InstallmentResponse> installments = bill.getInstallments().stream()
            .sorted(Comparator.comparingInt(installment -> installment.getNumber()))
            .map(InstallmentResponse::from)
            .toList();
        long paid = installments.stream().filter(item -> item.status() == InstallmentStatus.PAID).count();
        BigDecimal pendingAmount = installments.stream()
            .filter(item -> item.status() == InstallmentStatus.PENDING)
            .map(InstallmentResponse::amount)
            .reduce(BigDecimal.ZERO, BigDecimal::add);
        return new BillResponse(bill.getId(), bill.getOwner().getId(), bill.getOwner().getName(),
            bill.getCreatedBy().getId(), bill.getCreatedBy().getName(), bill.getApprovalStatus(), bill.getRespondedAt(),
            bill.getName(), bill.getDescription(), bill.getPortalLink(), bill.getCategory(), bill.getAmount(),
            bill.getFirstDueDate(), bill.getRecurrence(), bill.getTotalInstallments(), paid, installments.size() - paid,
            pendingAmount, bill.getTransferRecipient() == null ? null : bill.getTransferRecipient().getId(),
            bill.getTransferRecipient() == null ? null : bill.getTransferRecipient().getName(),
            bill.getTransferRequestedBy() == null ? null : bill.getTransferRequestedBy().getId(),
            bill.getTransferRequestedBy() == null ? null : bill.getTransferRequestedBy().getName(),
            bill.getTransferStatus(), bill.getTransferRequestedAt(), bill.getTransferRespondedAt(), bill.getArchivedAt(),
            installments);
    }
}
