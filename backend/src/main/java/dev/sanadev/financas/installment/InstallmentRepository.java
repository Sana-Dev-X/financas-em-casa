package dev.sanadev.financas.installment;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface InstallmentRepository extends JpaRepository<Installment, UUID> {
    @EntityGraph(attributePaths = {"bill", "bill.owner"})
    List<Installment> findByBillOwnerIdOrderByDueDateAscNumberAsc(UUID ownerId);

    @EntityGraph(attributePaths = {"bill", "bill.owner"})
    Optional<Installment> findByIdAndBillOwnerId(UUID id, UUID ownerId);

    @Query("select i from Installment i join fetch i.bill b join fetch b.owner")
    List<Installment> findAllDetailed();
}
