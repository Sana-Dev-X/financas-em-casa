package dev.sanadev.financas.income;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface IncomeSeriesRepository extends JpaRepository<IncomeSeries, UUID> {
    List<IncomeSeries> findByOwnerId(UUID ownerId);
}
