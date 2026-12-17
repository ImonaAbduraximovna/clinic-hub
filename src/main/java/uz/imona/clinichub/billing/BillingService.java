package uz.imona.clinichub.billing;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.EnumSet;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import uz.imona.clinichub.appointment.Appointment;
import uz.imona.clinichub.common.NotFoundException;

@Service
public class BillingService {

    private final InvoiceRepository invoices;
    private final Clock clock;

    public BillingService(InvoiceRepository invoices, Clock clock) {
        this.invoices = invoices;
        this.clock = clock;
    }

    /** Called when a visit is completed: one invoice per appointment, at the doctor's fee. */
    @Transactional
    public Invoice raiseInvoice(Appointment appointment) {
        return invoices.save(new Invoice(appointment, appointment.getDoctor().getConsultationFee()));
    }

    @Transactional
    public InvoiceView pay(Long invoiceId, BigDecimal amount) {
        Invoice invoice = invoices.findWithDetails(invoiceId)
                .orElseThrow(() -> new NotFoundException("Invoice", invoiceId));
        invoice.pay(amount, LocalDateTime.now(clock));
        return InvoiceView.of(invoice);
    }

    @Transactional(readOnly = true)
    public List<InvoiceView> outstanding() {
        return invoices.findByStatusIn(EnumSet.of(InvoiceStatus.UNPAID, InvoiceStatus.PARTIALLY_PAID))
                .stream().map(InvoiceView::of).toList();
    }

    @Transactional(readOnly = true)
    public InvoiceView get(Long id) {
        return invoices.findWithDetails(id).map(InvoiceView::of)
                .orElseThrow(() -> new NotFoundException("Invoice", id));
    }

    public record InvoiceView(Long id, Long appointmentId, String patientName, String doctorName,
                              BigDecimal amount, BigDecimal paidAmount, BigDecimal balance,
                              InvoiceStatus status, LocalDateTime createdAt, LocalDateTime paidAt) {

        static InvoiceView of(Invoice invoice) {
            Appointment a = invoice.getAppointment();
            return new InvoiceView(invoice.getId(), a.getId(), a.getPatient().getFullName(),
                    a.getDoctor().getFullName(), invoice.getAmount(), invoice.getPaidAmount(), invoice.balance(),
                    invoice.getStatus(), invoice.getCreatedAt(), invoice.getPaidAt());
        }
    }
}
