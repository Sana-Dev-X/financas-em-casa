package dev.sanadev.financas.income;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface IncomeRepository extends JpaRepository<Income, UUID> {
    @EntityGraph(attributePaths = {"owner", "series"})
    List<Income> findByOwnerIdOrderByReceiptDateDescCreatedAtDesc(UUID ownerId);

    @EntityGraph(attributePaths = {"owner", "series"})
    Optional<Income> findByIdAndOwnerId(UUID id, UUID ownerId);

    @EntityGraph(attributePaths = {"owner", "series"})
    List<Income> findBySeriesIdOrderByReceiptDateAsc(UUID seriesId);
}
