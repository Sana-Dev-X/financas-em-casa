package dev.sanadev.financas.bill;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BillRepository extends JpaRepository<Bill, UUID> {
    @EntityGraph(attributePaths = {"owner", "installments"})
    List<Bill> findByOwnerIdOrderByCreatedAtDesc(UUID ownerId);

    @EntityGraph(attributePaths = {"owner", "installments"})
    Optional<Bill> findByIdAndOwnerId(UUID id, UUID ownerId);
}
