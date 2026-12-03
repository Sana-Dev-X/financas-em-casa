package dev.sanadev.financas.report;

import java.math.BigDecimal;
import java.time.YearMonth;

public record MonthlyReportResponse(
    YearMonth month,
    BigDecimal expectedBills,
    BigDecimal paidExpenses,
    BigDecimal expectedIncomes,
    BigDecimal receivedIncomes,
    BigDecimal projectedBalance,
    BigDecimal actualBalance
) {
}
