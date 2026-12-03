package dev.sanadev.financas.income;

import dev.sanadev.financas.common.ApiException;
import dev.sanadev.financas.user.User;
import dev.sanadev.financas.user.UserService;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class IncomeService {
    private final IncomeRepository incomeRepository;
    private final IncomeSeriesRepository seriesRepository;
    private final UserService userService;

    public IncomeService(IncomeRepository incomeRepository, IncomeSeriesRepository seriesRepository, UserService userService) {
        this.incomeRepository = incomeRepository;
        this.seriesRepository = seriesRepository;
        this.userService = userService;
    }

    @Transactional
    public IncomeResponse create(UUID ownerId, IncomeRequest request) {
        User owner = userService.getEntity(ownerId);
        if (request.recurrence() == IncomeRecurrence.MONTHLY) {
            IncomeSeries series = new IncomeSeries(owner, request.description().trim(), request.type(), request.amount(),
                request.receiptDate());
            seriesRepository.save(series);
            Income first = new Income(series, owner, request.description().trim(), request.type(), request.amount(),
                request.receiptDate());
            return IncomeResponse.from(incomeRepository.save(first));
        }
        Income income = new Income(owner, request.description().trim(), request.type(), request.amount(),
            request.receiptDate(), request.recurrence());
        return IncomeResponse.from(incomeRepository.save(income));
    }

    @Transactional
    public List<IncomeResponse> list(UUID ownerId) {
        ensureOccurrences(ownerId, YearMonth.now().plusMonths(12));
        return incomeRepository.findByOwnerIdOrderByReceiptDateDescCreatedAtDesc(ownerId).stream()
            .filter(income -> !income.isExcluded()).map(IncomeResponse::from).toList();
    }

    @Transactional
    public void ensureOccurrences(UUID ownerId, YearMonth to) {
        for (IncomeSeries series : seriesRepository.findByOwnerId(ownerId)) {
            ensureSeriesOccurrences(series, to);
        }
    }

    @Transactional
    public IncomeResponse update(UUID ownerId, UUID incomeId, UpdateIncomeRequest request) {
        Income income = findPendingOwned(ownerId, incomeId);
        if (request.recurrence() != income.getRecurrence()) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                "A recorrência não pode ser alterada em uma receita existente; cadastre uma nova entrada.");
        }
        if (request.scope() == IncomeEditScope.SERIES && income.getSeries() != null) {
            IncomeSeries series = income.getSeries();
            series.updateDefaults(request.description().trim(), request.type(), request.amount(),
                request.receiptDate().getDayOfMonth());
            List<Income> occurrences = incomeRepository.findBySeriesIdOrderByReceiptDateAsc(series.getId());
            for (Income occurrence : occurrences) {
                if (occurrence.isReceived() || occurrence.isExcluded()) continue;
                LocalDate date = series.dateFor(YearMonth.from(occurrence.getReceiptDate()));
                occurrence.update(series.getDescription(), series.getType(), series.getAmount(), date, IncomeRecurrence.MONTHLY);
            }
            return IncomeResponse.from(income);
        }
        income.update(request.description().trim(), request.type(), request.amount(), request.receiptDate(), request.recurrence());
        return IncomeResponse.from(income);
    }

    @Transactional
    public IncomeResponse receive(UUID ownerId, UUID incomeId) {
        Income income = findOwned(ownerId, incomeId);
        if (income.isReceived()) return IncomeResponse.from(income);
        income.markReceived();
        if (income.getSeries() != null) {
            ensureSeriesOccurrences(income.getSeries(), YearMonth.from(income.getReceiptDate()).plusMonths(1));
        } else if (income.getRecurrence() == IncomeRecurrence.MONTHLY) {
            Income next = new Income(income.getOwner(), income.getDescription(), income.getType(), income.getAmount(),
                income.getReceiptDate().plusMonths(1), income.getRecurrence());
            incomeRepository.save(next);
        }
        return IncomeResponse.from(income);
    }

    @Transactional
    public void delete(UUID ownerId, UUID incomeId) {
        Income income = findPendingOwned(ownerId, incomeId);
        if (income.getSeries() != null) {
            income.exclude();
        } else {
            incomeRepository.delete(income);
        }
    }

    private void ensureSeriesOccurrences(IncomeSeries series, YearMonth to) {
        YearMonth start = YearMonth.from(series.getStartDate());
        if (start.isAfter(to)) return;
        List<Income> existing = incomeRepository.findBySeriesIdOrderByReceiptDateAsc(series.getId());
        Set<YearMonth> existingMonths = new HashSet<>();
        for (Income income : existing) existingMonths.add(YearMonth.from(income.getReceiptDate()));
        for (YearMonth month = start; !month.isAfter(to); month = month.plusMonths(1)) {
            if (existingMonths.contains(month)) continue;
            Income occurrence = new Income(series, series.getOwner(), series.getDescription(), series.getType(),
                series.getAmount(), series.dateFor(month));
            incomeRepository.save(occurrence);
        }
    }

    private Income findOwned(UUID ownerId, UUID incomeId) {
        Income income = incomeRepository.findByIdAndOwnerId(incomeId, ownerId)
            .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Receita não encontrada."));
        if (income.isExcluded()) throw new ApiException(HttpStatus.NOT_FOUND, "Receita não encontrada.");
        return income;
    }

    private Income findPendingOwned(UUID ownerId, UUID incomeId) {
        Income income = findOwned(ownerId, incomeId);
        if (income.isReceived()) {
            throw new ApiException(HttpStatus.CONFLICT, "Uma receita já recebida faz parte do histórico e não pode ser alterada.");
        }
        return income;
    }
}
