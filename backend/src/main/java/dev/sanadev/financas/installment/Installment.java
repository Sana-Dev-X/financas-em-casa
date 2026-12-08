package dev.sanadev.financas.installment;

import dev.sanadev.financas.bill.Bill;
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
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "installments", uniqueConstraints = @UniqueConstraint(columnNames = {"bill_id", "number"}))
public class Installment {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "bill_id", nullable = false)
    private Bill bill;

    @Column(nullable = false)
    private int number;

    @Column(nullable = false)
    private LocalDate dueDate;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal amount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private InstallmentStatus status = InstallmentStatus.PENDING;

    private Instant paidAt;

    protected Installment() {
    }

    public Installment(Bill bill, int number, LocalDate dueDate, BigDecimal amount) {
        this.bill = bill;
        this.number = number;
        this.dueDate = dueDate;
        this.amount = amount;
    }

    public void updateFinancialDetails(LocalDate dueDate, BigDecimal amount) {
        this.dueDate = dueDate;
        this.amount = amount;
    }

    public void markPaid() {
        this.status = InstallmentStatus.PAID;
        this.paidAt = Instant.now();
    }

    public void reversePayment() {
        this.status = InstallmentStatus.PENDING;
        this.paidAt = null;
    }

    public UUID getId() { return id; }
    public Bill getBill() { return bill; }
    public int getNumber() { return number; }
    public LocalDate getDueDate() { return dueDate; }
    public BigDecimal getAmount() { return amount; }
    public InstallmentStatus getStatus() { return status; }
    public Instant getPaidAt() { return paidAt; }
}
