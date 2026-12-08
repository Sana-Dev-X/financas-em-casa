package dev.sanadev.financas.bill;

import dev.sanadev.financas.installment.Installment;
import dev.sanadev.financas.user.User;
import jakarta.persistence.CascadeType;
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
import jakarta.persistence.OneToMany;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "bills")
public class Bill {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "owner_id", nullable = false)
    private User owner;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by_id")
    private User createdBy;

    @Column(nullable = false, length = 120)
    private String name;

    @Column(length = 500)
    private String description;

    @Column(length = 500)
    private String portalLink;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Category category;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal amount;

    @Column(nullable = false)
    private LocalDate firstDueDate;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private RecurrenceType recurrence;

    private Integer totalInstallments;

    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private ApprovalStatus approvalStatus;

    private Instant respondedAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "transfer_recipient_id")
    private User transferRecipient;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "transfer_requested_by_id")
    private User transferRequestedBy;

    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private TransferStatus transferStatus;

    private Instant transferRequestedAt;
    private Instant transferRespondedAt;
    private Instant archivedAt;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @OneToMany(mappedBy = "bill", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<Installment> installments = new ArrayList<>();

    protected Bill() {
    }

    public Bill(User createdBy, User owner, String name, String description, Category category, BigDecimal amount,
                LocalDate firstDueDate, RecurrenceType recurrence, Integer totalInstallments, String portalLink,
                ApprovalStatus approvalStatus) {
        this.createdBy = createdBy;
        this.owner = owner;
        this.name = name;
        this.description = description;
        this.category = category;
        this.amount = amount;
        this.firstDueDate = firstDueDate;
        this.recurrence = recurrence;
        this.totalInstallments = totalInstallments;
        this.portalLink = portalLink;
        this.approvalStatus = approvalStatus;
    }

    @PrePersist
    void onCreate() {
        this.createdAt = Instant.now();
        if (this.createdBy == null) this.createdBy = this.owner;
        if (this.approvalStatus == null) this.approvalStatus = ApprovalStatus.APPROVED;
    }

    public void update(String name, String description, Category category, BigDecimal amount, LocalDate firstDueDate,
                       RecurrenceType recurrence, Integer totalInstallments, String portalLink) {
        this.name = name;
        this.description = description;
        this.category = category;
        this.amount = amount;
        this.firstDueDate = firstDueDate;
        this.recurrence = recurrence;
        this.totalInstallments = totalInstallments;
        this.portalLink = portalLink;
    }

    public void approve() {
        this.approvalStatus = ApprovalStatus.APPROVED;
        this.respondedAt = Instant.now();
    }

    public void reject() {
        this.approvalStatus = ApprovalStatus.REJECTED;
        this.respondedAt = Instant.now();
    }

    public void requestTransfer(User recipient) {
        this.transferRecipient = recipient;
        this.transferRequestedBy = this.owner;
        this.transferStatus = TransferStatus.PENDING_APPROVAL;
        this.transferRequestedAt = Instant.now();
        this.transferRespondedAt = null;
    }

    public void approveTransfer() {
        this.owner = this.transferRecipient;
        this.transferStatus = TransferStatus.APPROVED;
        this.transferRespondedAt = Instant.now();
    }

    public void rejectTransfer() {
        this.transferStatus = TransferStatus.REJECTED;
        this.transferRespondedAt = Instant.now();
    }

    public void archive() { this.archivedAt = Instant.now(); }
    public void unarchive() { this.archivedAt = null; }
    public boolean isApproved() { return getApprovalStatus() == ApprovalStatus.APPROVED; }
    public boolean isArchived() { return archivedAt != null; }
    public boolean isShared() { return !getCreatedBy().getId().equals(owner.getId()); }
    public boolean hasPendingTransfer() { return transferStatus == TransferStatus.PENDING_APPROVAL; }
    public UUID getId() { return id; }
    public User getOwner() { return owner; }
    public User getCreatedBy() { return createdBy == null ? owner : createdBy; }
    public String getName() { return name; }
    public String getDescription() { return description; }
    public String getPortalLink() { return portalLink; }
    public Category getCategory() { return category; }
    public BigDecimal getAmount() { return amount; }
    public LocalDate getFirstDueDate() { return firstDueDate; }
    public RecurrenceType getRecurrence() { return recurrence; }
    public Integer getTotalInstallments() { return totalInstallments; }
    public ApprovalStatus getApprovalStatus() { return approvalStatus == null ? ApprovalStatus.APPROVED : approvalStatus; }
    public Instant getRespondedAt() { return respondedAt; }
    public User getTransferRecipient() { return transferRecipient; }
    public User getTransferRequestedBy() { return transferRequestedBy; }
    public TransferStatus getTransferStatus() { return transferStatus; }
    public Instant getTransferRequestedAt() { return transferRequestedAt; }
    public Instant getTransferRespondedAt() { return transferRespondedAt; }
    public Instant getArchivedAt() { return archivedAt; }
    public Instant getCreatedAt() { return createdAt; }
    public List<Installment> getInstallments() { return installments; }
}
