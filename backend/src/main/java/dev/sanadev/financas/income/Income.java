package dev.sanadev.financas.income;

import dev.sanadev.financas.user.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "incomes")
public class Income {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "owner_id", nullable = false)
    private User owner;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "series_id")
    private IncomeSeries series;

    @Column(nullable = false, length = 120)
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private IncomeType type;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal amount;

    @Column(nullable = false)
    private LocalDate receiptDate;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private IncomeRecurrence recurrence;

    private Instant receivedAt;

    private Boolean excluded;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    protected Income() {
    }

    public Income(User owner, String description, IncomeType type, BigDecimal amount, LocalDate receiptDate,
                  IncomeRecurrence recurrence) {
        this.owner = owner;
        this.description = description;
        this.type = type;
        this.amount = amount;
        this.receiptDate = receiptDate;
        this.recurrence = recurrence;
    }

    public Income(IncomeSeries series, User owner, String description, IncomeType type, BigDecimal amount,
                  LocalDate receiptDate) {
        this(owner, description, type, amount, receiptDate, IncomeRecurrence.MONTHLY);
        this.series = series;
    }

    @PrePersist
    void onCreate() { this.createdAt = Instant.now(); }

    public void update(String description, IncomeType type, BigDecimal amount, LocalDate receiptDate,
                       IncomeRecurrence recurrence) {
        this.description = description;
        this.type = type;
        this.amount = amount;
        this.receiptDate = receiptDate;
        this.recurrence = recurrence;
    }

    public void markReceived() { this.receivedAt = Instant.now(); }
    public void reverseReceipt() { this.receivedAt = null; }
    public void exclude() { this.excluded = true; }
    public boolean isReceived() { return receivedAt != null; }
    public boolean isExcluded() { return Boolean.TRUE.equals(excluded); }
    public UUID getId() { return id; }
    public User getOwner() { return owner; }
    public IncomeSeries getSeries() { return series; }
    public String getDescription() { return description; }
    public IncomeType getType() { return type; }
    public BigDecimal getAmount() { return amount; }
    public LocalDate getReceiptDate() { return receiptDate; }
    public IncomeRecurrence getRecurrence() { return recurrence; }
    public Instant getReceivedAt() { return receivedAt; }
    public Instant getCreatedAt() { return createdAt; }
}
