package uz.imona.clinichub.report;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import uz.imona.clinichub.appointment.Appointment;
import uz.imona.clinichub.appointment.AppointmentRepository;
import uz.imona.clinichub.appointment.AppointmentStatus;
import uz.imona.clinichub.billing.Invoice;
import uz.imona.clinichub.billing.InvoiceRepository;

/** End-of-day numbers for the clinic manager. */
@RestController
@RequestMapping("/api/reports")
@PreAuthorize("hasRole('ADMIN')")
public class ReportController {

    private final AppointmentRepository appointments;
    private final InvoiceRepository invoices;

    public ReportController(AppointmentRepository appointments, InvoiceRepository invoices) {
        this.appointments = appointments;
        this.invoices = invoices;
    }

    @GetMapping("/daily")
    @Transactional(readOnly = true)
    public DailyReport daily(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        LocalDateTime from = date.atStartOfDay();
        LocalDateTime to = date.plusDays(1).atStartOfDay();
        List<Appointment> day = appointments.findInRange(from, to);
        List<Invoice> billed = invoices.findForAppointmentsBetween(from, to);

        Map<String, DoctorLine> perDoctor = new TreeMap<>();
        for (Appointment a : day) {
            perDoctor.merge(a.getDoctor().getFullName(),
                    new DoctorLine(a.getDoctor().getFullName(), 1,
                            a.getStatus() == AppointmentStatus.COMPLETED ? 1 : 0, BigDecimal.ZERO),
                    DoctorLine::plus);
        }
        for (Invoice invoice : billed) {
            String name = invoice.getAppointment().getDoctor().getFullName();
            perDoctor.merge(name, new DoctorLine(name, 0, 0, invoice.getAmount()), DoctorLine::plus);
        }

        return new DailyReport(
                date,
                day.size(),
                count(day, AppointmentStatus.COMPLETED),
                count(day, AppointmentStatus.CANCELLED),
                count(day, AppointmentStatus.NO_SHOW),
                billed.stream().map(Invoice::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add),
                billed.stream().map(Invoice::getPaidAmount).reduce(BigDecimal.ZERO, BigDecimal::add),
                perDoctor.values().stream().sorted(Comparator.comparing(DoctorLine::billed).reversed()).toList());
    }

    private static long count(List<Appointment> day, AppointmentStatus status) {
        return day.stream().filter(a -> a.getStatus() == status).count();
    }

    public record DailyReport(LocalDate date, int appointments, long completed, long cancelled, long noShows,
                              BigDecimal billed, BigDecimal collected, List<DoctorLine> doctors) {
    }

    public record DoctorLine(String doctor, int appointments, int completed, BigDecimal billed) {

        DoctorLine plus(DoctorLine other) {
            return new DoctorLine(doctor, appointments + other.appointments, completed + other.completed,
                    billed.add(other.billed));
        }
    }
}
