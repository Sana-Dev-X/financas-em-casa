package dev.sanadev.financas.bill;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface BillRepository extends JpaRepository<Bill, UUID> {
    @EntityGraph(attributePaths = {"owner", "createdBy", "installments"})
    @Query("select b from Bill b where b.owner.id = :ownerId and (b.approvalStatus = dev.sanadev.financas.bill.ApprovalStatus.APPROVED or b.approvalStatus is null) order by b.createdAt desc")
    List<Bill> findApprovedByOwnerId(UUID ownerId);

    @EntityGraph(attributePaths = {"owner", "createdBy", "installments"})
    List<Bill> findByOwnerIdAndApprovalStatusOrderByCreatedAtDesc(UUID ownerId, ApprovalStatus status);

    @EntityGraph(attributePaths = {"owner", "createdBy", "installments"})
    @Query("select b from Bill b where b.createdBy.id = :creatorId and b.owner.id <> :creatorId order by b.createdAt desc")
    List<Bill> findSharedByCreatorId(UUID creatorId);

    @EntityGraph(attributePaths = {"owner", "createdBy", "installments"})
    Optional<Bill> findByIdAndOwnerId(UUID id, UUID ownerId);

    @EntityGraph(attributePaths = {"owner", "createdBy", "transferRecipient", "transferRequestedBy", "installments"})
    Optional<Bill> findWithDetailsById(UUID id);

    @EntityGraph(attributePaths = {"owner", "createdBy", "transferRecipient", "transferRequestedBy", "installments"})
    List<Bill> findByTransferRecipientIdAndTransferStatusOrderByTransferRequestedAtDesc(UUID recipientId, TransferStatus status);

    @EntityGraph(attributePaths = {"owner", "createdBy", "transferRecipient", "transferRequestedBy", "installments"})
    List<Bill> findByTransferRequestedByIdOrderByTransferRequestedAtDesc(UUID requesterId);
}
