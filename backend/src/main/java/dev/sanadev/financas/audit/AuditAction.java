package dev.sanadev.financas.audit;

public enum AuditAction {
    UPDATED,
    DELETED,
    PAID,
    RECEIVED,
    TRANSFER_REQUESTED,
    TRANSFER_APPROVED,
    TRANSFER_REJECTED,
    ARCHIVED,
    UNARCHIVED,
    PAYMENT_REVERSED,
    RECEIPT_REVERSED
}
