package dev.sanadev.financas.bill;

import java.time.LocalDate;

public enum RecurrenceType {
    NONE,
    WEEKLY,
    MONTHLY,
    YEARLY;

    public LocalDate nextDate(LocalDate date) {
        return switch (this) {
            case NONE, MONTHLY -> date.plusMonths(1);
            case WEEKLY -> date.plusWeeks(1);
            case YEARLY -> date.plusYears(1);
        };
    }
}
