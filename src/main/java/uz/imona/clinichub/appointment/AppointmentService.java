package uz.imona.clinichub.appointment;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import uz.imona.clinichub.auth.CurrentUser;
import uz.imona.clinichub.billing.BillingService;
import uz.imona.clinichub.common.BusinessRuleException;
import uz.imona.clinichub.common.ConflictException;
import uz.imona.clinichub.common.NotFoundException;
import uz.imona.clinichub.doctor.Doctor;
import uz.imona.clinichub.doctor.DoctorRepository;
import uz.imona.clinichub.doctor.DoctorSchedule;
import uz.imona.clinichub.patient.Patient;
import uz.imona.clinichub.patient.PatientRepository;

@Service
public class AppointmentService {

    private final AppointmentRepository appointments;
    private final DoctorRepository doctors;
    private final PatientRepository patients;
    private final BillingService billing;
    private final Clock clock;

    public AppointmentService(AppointmentRepository appointments, DoctorRepository doctors,
                              PatientRepository patients, BillingService billing, Clock clock) {
        this.appointments = appointments;
        this.doctors = doctors;
        this.patients = patients;
        this.billing = billing;
        this.clock = clock;
    }

    /**
     * Books one slot. Overlaps are rejected here with a clear message; the database
     * exclusion constraints catch the rare race where two clerks book the same slot.
     */
    @Transactional
    public AppointmentView book(Long doctorId, Long patientId, LocalDateTime startAt, String reason) {
        Doctor doctor = doctors.findById(doctorId).orElseThrow(() -> new NotFoundException("Doctor", doctorId));
        Patient patient = patients.findById(patientId).orElseThrow(() -> new NotFoundException("Patient", patientId));
        if (!doctor.isActive()) {
            throw new BusinessRuleException("Doctor " + doctor.getFullName() + " is not taking appointments");
        }
        if (startAt.isBefore(LocalDateTime.now(clock))) {
            throw new BusinessRuleException("Appointments cannot be booked in the past");
        }
        DoctorSchedule schedule = doctor.scheduleFor(startAt.getDayOfWeek())
                .orElseThrow(() -> new BusinessRuleException(
                        doctor.getFullName() + " does not work on " + startAt.getDayOfWeek()));
        WorkingHours hours = schedule.toWorkingHours();
        if (!hours.isSlotStart(startAt.toLocalTime())) {
            throw new BusinessRuleException("Start time must be one of the doctor's slots between "
                    + hours.start() + " and " + hours.end() + " every " + hours.slotMinutes() + " minutes");
        }
        LocalDateTime endAt = startAt.plusMinutes(hours.slotMinutes());
        if (appointments.countDoctorOverlaps(doctorId, startAt, endAt, AppointmentStatus.RELEASED) > 0) {
            throw new ConflictException("This slot is already taken");
        }
        if (appointments.countPatientOverlaps(patientId, startAt, endAt, AppointmentStatus.RELEASED) > 0) {
            throw new ConflictException("The patient already has an appointment at this time");
        }
        try {
            return AppointmentView.of(appointments.saveAndFlush(new Appointment(doctor, patient, startAt, endAt, reason)));
        } catch (DataIntegrityViolationException e) {
            throw new ConflictException("This slot was just taken by another booking");
        }
    }

    @Transactional(readOnly = true)
    public List<LocalDateTime> freeSlots(Long doctorId, LocalDate date) {
        Doctor doctor = doctors.findById(doctorId).orElseThrow(() -> new NotFoundException("Doctor", doctorId));
        if (!doctor.isActive()) {
            return List.of();
        }
        return doctor.scheduleFor(date.getDayOfWeek())
                .map(schedule -> {
                    List<SlotCalculator.Busy> busy = appointments
                            .findInRangeForDoctor(doctorId, date.atStartOfDay(), date.plusDays(1).atStartOfDay())
                            .stream()
                            .filter(a -> !AppointmentStatus.RELEASED.contains(a.getStatus()))
                            .map(a -> new SlotCalculator.Busy(a.getStartAt(), a.getEndAt()))
                            .toList();
                    return SlotCalculator.freeSlots(date, schedule.toWorkingHours(), busy, LocalDateTime.now(clock));
                })
                .orElse(List.of());
    }

    /** Day list. Doctors only ever see their own appointments. */
    @Transactional(readOnly = true)
    public List<AppointmentView> forDay(LocalDate date, Long doctorId, CurrentUser user) {
        Long effectiveDoctor = user.isDoctor() ? user.doctorId() : doctorId;
        LocalDateTime from = date.atStartOfDay();
        LocalDateTime to = date.plusDays(1).atStartOfDay();
        List<Appointment> found = effectiveDoctor == null
                ? appointments.findInRange(from, to)
                : appointments.findInRangeForDoctor(effectiveDoctor, from, to);
        return found.stream().map(AppointmentView::of).toList();
    }

    @Transactional(readOnly = true)
    public AppointmentView get(Long id, CurrentUser user) {
        Appointment appointment = find(id);
        checkDoctorOwnership(appointment, user);
        return AppointmentView.of(appointment);
    }

    /**
     * Moves an appointment through its lifecycle. Completing it records the diagnosis
     * and raises an invoice for the doctor's consultation fee.
     */
    @Transactional
    public AppointmentView changeStatus(Long id, AppointmentStatus next, String diagnosis, CurrentUser user) {
        Appointment appointment = find(id);
        checkDoctorOwnership(appointment, user);
        if (user.isDoctor() && next != AppointmentStatus.COMPLETED) {
            throw new AccessDeniedException("Doctors can only complete their appointments");
        }
        appointment.moveTo(next);
        if (next == AppointmentStatus.COMPLETED) {
            appointment.recordDiagnosis(diagnosis);
            billing.raiseInvoice(appointment);
        }
        return AppointmentView.of(appointment);
    }

    private Appointment find(Long id) {
        return appointments.findById(id).orElseThrow(() -> new NotFoundException("Appointment", id));
    }

    private static void checkDoctorOwnership(Appointment appointment, CurrentUser user) {
        if (user.isDoctor() && !appointment.getDoctor().getId().equals(user.doctorId())) {
            throw new AccessDeniedException("This appointment belongs to another doctor");
        }
    }

    public record AppointmentView(Long id, Long doctorId, String doctorName, Long patientId, String patientName,
                                  LocalDateTime startAt, LocalDateTime endAt, AppointmentStatus status,
                                  String reason, String diagnosis) {

        static AppointmentView of(Appointment a) {
            return new AppointmentView(a.getId(), a.getDoctor().getId(), a.getDoctor().getFullName(),
                    a.getPatient().getId(), a.getPatient().getFullName(), a.getStartAt(), a.getEndAt(),
                    a.getStatus(), a.getReason(), a.getDiagnosis());
        }
    }
}
