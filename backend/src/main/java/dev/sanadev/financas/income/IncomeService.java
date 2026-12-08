package dev.sanadev.financas.income;

import dev.sanadev.financas.audit.AuditAction;
import dev.sanadev.financas.audit.AuditEntityType;
import dev.sanadev.financas.audit.AuditService;
import dev.sanadev.financas.common.ApiException;
import dev.sanadev.financas.user.User;
import dev.sanadev.financas.user.UserService;
import java.time.Clock;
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
    private final AuditService auditService;
    private final Clock clock;

    public IncomeService(IncomeRepository incomeRepository, IncomeSeriesRepository seriesRepository, UserService userService,
                         AuditService auditService, Clock clock) {
        this.incomeRepository = incomeRepository;
        this.seriesRepository = seriesRepository;
        this.userService = userService;
        this.auditService = auditService;
        this.clock = clock;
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
        ensureOccurrences(ownerId, YearMonth.now(clock).plusMonths(12));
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
        Income income = findOwned(ownerId, incomeId);
        User actor = userService.getEntity(ownerId);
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
                String previous = snapshot(occurrence);
                java.time.LocalDate date = series.dateFor(YearMonth.from(occurrence.getReceiptDate()));
                occurrence.update(series.getDescription(), series.getType(), series.getAmount(), date, IncomeRecurrence.MONTHLY);
                auditService.record(AuditEntityType.INCOME, occurrence.getId(), AuditAction.UPDATED, actor,
                    "Ocorrência atualizada pela edição da série mensal.", previous, snapshot(occurrence));
            }
            return IncomeResponse.from(income);
        }
        String previous = snapshot(income);
        income.update(request.description().trim(), request.type(), request.amount(), request.receiptDate(), request.recurrence());
        String summary = income.isReceived()
            ? "Receita recebida atualizada; a confirmação e a data de recebimento foram preservadas."
            : "Dados da receita prevista atualizados.";
        auditService.record(AuditEntityType.INCOME, incomeId, AuditAction.UPDATED, actor, summary, previous, snapshot(income));
        return IncomeResponse.from(income);
    }

    @Transactional
    public IncomeResponse receive(UUID ownerId, UUID incomeId) {
        Income income = findOwned(ownerId, incomeId);
        if (income.isReceived()) return IncomeResponse.from(income);
        String previous = snapshot(income);
        income.markReceived();
        if (income.getSeries() != null) {
            ensureSeriesOccurrences(income.getSeries(), YearMonth.from(income.getReceiptDate()).plusMonths(1));
        } else if (income.getRecurrence() == IncomeRecurrence.MONTHLY) {
            Income next = new Income(income.getOwner(), income.getDescription(), income.getType(), income.getAmount(),
                income.getReceiptDate().plusMonths(1), income.getRecurrence());
            incomeRepository.save(next);
        }
        User actor = userService.getEntity(ownerId);
        auditService.record(AuditEntityType.INCOME, incomeId, AuditAction.RECEIVED, actor,
            "Recebimento da receita " + income.getDescription() + " registrado.", previous, snapshot(income));
        return IncomeResponse.from(income);
    }

    @Transactional
    public IncomeResponse reverseReceipt(UUID ownerId, UUID incomeId) {
        Income income = findOwned(ownerId, incomeId);
        if (!income.isReceived()) return IncomeResponse.from(income);
        String previous = snapshot(income);
        income.reverseReceipt();
        User actor = userService.getEntity(ownerId);
        auditService.record(AuditEntityType.INCOME, incomeId, AuditAction.RECEIPT_REVERSED, actor,
            "Recebimento da receita " + income.getDescription() + " estornado.", previous, snapshot(income));
        return IncomeResponse.from(income);
    }

    @Transactional
    public void delete(UUID ownerId, UUID incomeId) {
        Income income = findOwned(ownerId, incomeId);
        User actor = userService.getEntity(ownerId);
        String previous = snapshot(income);
        String current = income.getSeries() != null
            ? "Ocorrência mensal excluída logicamente; histórico de auditoria preservado."
            : "Receita excluída; histórico de auditoria preservado.";
        String summary = income.isReceived() ? "Receita recebida excluída." : "Receita prevista excluída.";
        auditService.record(AuditEntityType.INCOME, incomeId, AuditAction.DELETED, actor, summary, previous, current);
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

    private String snapshot(Income income) {
        return "Receita: " + income.getDescription() + "\nTipo: " + income.getType() + "\nValor: " + income.getAmount()
            + "\nData prevista: " + income.getReceiptDate() + "\nRecorrência: " + income.getRecurrence()
            + "\nRecebimento: " + (income.getReceivedAt() == null ? "não realizado" : income.getReceivedAt());
    }
}
