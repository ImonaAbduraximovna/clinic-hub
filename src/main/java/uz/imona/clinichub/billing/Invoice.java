package uz.imona.clinichub.billing;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import uz.imona.clinichub.appointment.Appointment;
import uz.imona.clinichub.common.BusinessRuleException;

@Entity
@Table(name = "invoice")
public class Invoice {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "appointment_id", unique = true)
    private Appointment appointment;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal amount;

    @Column(name = "paid_amount", nullable = false, precision = 12, scale = 2)
    private BigDecimal paidAmount = BigDecimal.ZERO;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private InvoiceStatus status = InvoiceStatus.UNPAID;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "paid_at")
    private LocalDateTime paidAt;

    @Version
    private Long version;

    protected Invoice() {
    }

    public Invoice(Appointment appointment, BigDecimal amount) {
        this.appointment = appointment;
        this.amount = amount;
        if (amount.signum() == 0) {
            this.status = InvoiceStatus.PAID;
        }
    }

    @PrePersist
    void onCreate() {
        createdAt = LocalDateTime.now();
        if (status == InvoiceStatus.PAID && paidAt == null) {
            paidAt = createdAt;
        }
    }

    /** Takes a payment; part payments are allowed, overpayment is not. */
    public void pay(BigDecimal payment, LocalDateTime when) {
        if (payment.signum() <= 0) {
            throw new BusinessRuleException("Payment must be positive");
        }
        if (status == InvoiceStatus.PAID) {
            throw new BusinessRuleException("Invoice " + id + " is already paid");
        }
        BigDecimal newTotal = paidAmount.add(payment);
        if (newTotal.compareTo(amount) > 0) {
            throw new BusinessRuleException("Payment exceeds the balance of " + balance());
        }
        paidAmount = newTotal;
        if (paidAmount.compareTo(amount) == 0) {
            status = InvoiceStatus.PAID;
            paidAt = when;
        } else {
            status = InvoiceStatus.PARTIALLY_PAID;
        }
    }

    public BigDecimal balance() {
        return amount.subtract(paidAmount);
    }

    public Long getId() {
        return id;
    }

    public Appointment getAppointment() {
        return appointment;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public BigDecimal getPaidAmount() {
        return paidAmount;
    }

    public InvoiceStatus getStatus() {
        return status;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getPaidAt() {
        return paidAt;
    }
}
