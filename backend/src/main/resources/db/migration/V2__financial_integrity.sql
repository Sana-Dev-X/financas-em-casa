ALTER TABLE bills ADD COLUMN archived_at timestamp(6) with time zone;
ALTER TABLE financial_audit_logs ADD COLUMN owner_id uuid;

UPDATE financial_audit_logs SET owner_id = actor_id WHERE owner_id IS NULL;

ALTER TABLE financial_audit_logs DROP CONSTRAINT IF EXISTS financial_audit_logs_action_check;
ALTER TABLE financial_audit_logs ADD CONSTRAINT financial_audit_logs_action_check
    CHECK (action IN (
        'UPDATED', 'DELETED', 'PAID', 'RECEIVED', 'TRANSFER_REQUESTED', 'TRANSFER_APPROVED',
        'TRANSFER_REJECTED', 'ARCHIVED', 'UNARCHIVED', 'PAYMENT_REVERSED', 'RECEIPT_REVERSED'
    ));

CREATE INDEX idx_bills_owner_archived ON bills (owner_id, archived_at);
CREATE INDEX idx_audit_deleted_history ON financial_audit_logs (entity_type, entity_id, action, owner_id);
