package dev.sanadev.financas.report;

import dev.sanadev.financas.bill.Bill;
import dev.sanadev.financas.bill.BillRepository;
import dev.sanadev.financas.common.ApiException;
import dev.sanadev.financas.income.Income;
import dev.sanadev.financas.income.IncomeRepository;
import dev.sanadev.financas.income.IncomeService;
import dev.sanadev.financas.installment.Installment;
import dev.sanadev.financas.installment.InstallmentStatus;
import dev.sanadev.financas.user.UserService;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ReportService {
    private static final int MAX_MONTHS = 24;
    private final BillRepository billRepository;
    private final IncomeRepository incomeRepository;
    private final IncomeService incomeService;
    private final UserService userService;
    private final Clock clock;

    public ReportService(BillRepository billRepository, IncomeRepository incomeRepository, IncomeService incomeService,
                         UserService userService, Clock clock) {
        this.billRepository = billRepository;
        this.incomeRepository = incomeRepository;
        this.incomeService = incomeService;
        this.userService = userService;
        this.clock = clock;
    }

    @Transactional
    public List<MonthlyReportResponse> monthly(UUID userId, String fromValue, String toValue) {
        userService.getEntity(userId);
        YearMonth from = parseMonth(fromValue, "inicial");
        YearMonth to = parseMonth(toValue, "final");
        if (from.isAfter(to)) throw new ApiException(HttpStatus.BAD_REQUEST, "O mês inicial deve vir antes do mês final.");
        if (from.plusMonths(MAX_MONTHS - 1).isBefore(to)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Consulte no máximo 24 meses por vez.");
        }

        incomeService.ensureOccurrences(userId, to);
        List<Bill> bills = billRepository.findApprovedByOwnerId(userId);
        List<Income> incomes = incomeRepository.findByOwnerIdOrderByReceiptDateDescCreatedAtDesc(userId).stream()
            .filter(income -> !income.isExcluded()).toList();
        List<MonthlyReportResponse> report = new ArrayList<>();
        for (YearMonth month = from; !month.isAfter(to); month = month.plusMonths(1)) {
            YearMonth current = month;
            BigDecimal expectedBills = bills.stream().flatMap(bill -> bill.getInstallments().stream())
                .filter(item -> YearMonth.from(item.getDueDate()).equals(current) && includeInExpected(item, current))
                .map(Installment::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
            BigDecimal paidExpenses = bills.stream().flatMap(bill -> bill.getInstallments().stream())
                .filter(item -> inMonth(item.getPaidAt() == null ? null : item.getPaidAt().atZone(clock.getZone()), current))
                .map(Installment::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
            BigDecimal expectedIncomes = incomes.stream()
                .filter(item -> YearMonth.from(item.getReceiptDate()).equals(current))
                .map(Income::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
            BigDecimal receivedIncomes = incomes.stream()
                .filter(item -> inMonth(item.getReceivedAt() == null ? null : item.getReceivedAt().atZone(clock.getZone()), current))
                .map(Income::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
            report.add(new MonthlyReportResponse(current, expectedBills, paidExpenses, expectedIncomes, receivedIncomes,
                expectedIncomes.subtract(expectedBills), receivedIncomes.subtract(paidExpenses)));
        }
        return report;
    }

    private boolean includeInExpected(Installment installment, YearMonth month) {
        if (installment.getStatus() == InstallmentStatus.PAID || !installment.getBill().isArchived()) return true;
        YearMonth archivedMonth = YearMonth.from(installment.getBill().getArchivedAt().atZone(clock.getZone()));
        return month.isBefore(archivedMonth);
    }

    private YearMonth parseMonth(String value, String label) {
        try {
            return YearMonth.parse(value);
        } catch (DateTimeParseException | NullPointerException exception) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Informe o mês " + label + " no formato yyyy-MM.");
        }
    }

    private boolean inMonth(java.time.ZonedDateTime date, YearMonth month) {
        return date != null && YearMonth.from(date).equals(month);
    }
}
