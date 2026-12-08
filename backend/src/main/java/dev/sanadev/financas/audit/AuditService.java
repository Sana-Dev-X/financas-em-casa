package dev.sanadev.financas.audit;

import dev.sanadev.financas.bill.Bill;
import dev.sanadev.financas.bill.BillRepository;
import dev.sanadev.financas.common.ApiException;
import dev.sanadev.financas.income.IncomeRepository;
import dev.sanadev.financas.user.User;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuditService {
    private final AuditLogRepository repository;
    private final BillRepository billRepository;
    private final IncomeRepository incomeRepository;

    public AuditService(AuditLogRepository repository, BillRepository billRepository, IncomeRepository incomeRepository) {
        this.repository = repository;
        this.billRepository = billRepository;
        this.incomeRepository = incomeRepository;
    }

    @Transactional
    public void record(AuditEntityType entityType, UUID entityId, AuditAction action, User actor, String summary,
                       String previousValues, String currentValues) {
        record(entityType, entityId, action, actor, actor.getId(), summary, previousValues, currentValues);
    }

    @Transactional
    public void record(AuditEntityType entityType, UUID entityId, AuditAction action, User actor, UUID ownerId,
                       String summary, String previousValues, String currentValues) {
        repository.save(new AuditLog(entityType, entityId, action, actor.getId(), actor.getName(), ownerId, summary,
            previousValues, currentValues));
    }

    @Transactional(readOnly = true)
    public List<AuditLogResponse> history(UUID userId, AuditEntityType entityType, UUID entityId) {
        boolean allowed = switch (entityType) {
            case BILL -> canReadBill(userId, entityId);
            case INCOME -> incomeRepository.findByIdAndOwnerId(entityId, userId)
                .filter(income -> !income.isExcluded()).isPresent();
        };
        if (!allowed) {
            allowed = repository.existsByEntityTypeAndEntityIdAndOwnerId(entityType, entityId, userId)
                || repository.existsByEntityTypeAndEntityIdAndOwnerIdIsNullAndActorId(entityType, entityId, userId);
        }
        if (!allowed) throw new ApiException(HttpStatus.NOT_FOUND, "Registro não encontrado.");
        return repository.findByEntityTypeAndEntityIdOrderByOccurredAtDesc(entityType, entityId).stream()
            .map(AuditLogResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public List<DeletedAuditEntryResponse> deleted(UUID userId, AuditEntityType entityType) {
        return repository.findByEntityTypeAndActionAndOwnerIdOrderByOccurredAtDesc(
            entityType, AuditAction.DELETED, userId).stream().map(DeletedAuditEntryResponse::from).toList();
    }

    private boolean canReadBill(UUID userId, UUID billId) {
        Bill bill = billRepository.findWithDetailsById(billId).orElse(null);
        if (bill == null) return false;
        return bill.getOwner().getId().equals(userId) || bill.getCreatedBy().getId().equals(userId)
            || (bill.getTransferRequestedBy() != null && bill.getTransferRequestedBy().getId().equals(userId));
    }
}
