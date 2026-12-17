package uz.imona.clinichub.doctor;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import uz.imona.clinichub.appointment.AppointmentService;
import uz.imona.clinichub.common.BusinessRuleException;
import uz.imona.clinichub.common.NotFoundException;

@RestController
@RequestMapping("/api/doctors")
public class DoctorController {

    private final DoctorRepository doctors;
    private final AppointmentService appointments;

    public DoctorController(DoctorRepository doctors, AppointmentService appointments) {
        this.doctors = doctors;
        this.appointments = appointments;
    }

    @GetMapping
    @Transactional(readOnly = true)
    public List<DoctorResponse> list(@RequestParam(defaultValue = "false") boolean includeInactive) {
        List<Doctor> found = includeInactive ? doctors.findAllByOrderByFullName() : doctors.findByActiveTrueOrderByFullName();
        return found.stream().map(DoctorResponse::of).toList();
    }

    @GetMapping("/{id}")
    @Transactional(readOnly = true)
    public DoctorResponse get(@PathVariable Long id) {
        return DoctorResponse.of(find(id));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public DoctorResponse create(@Valid @RequestBody DoctorRequest request) {
        Doctor doctor = new Doctor(request.fullName(), request.specialty(), request.room(), request.consultationFee());
        doctor.replaceSchedule(toSchedule(request.schedule()));
        return DoctorResponse.of(doctors.save(doctor));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public DoctorResponse update(@PathVariable Long id, @Valid @RequestBody DoctorRequest request) {
        Doctor doctor = find(id);
        doctor.update(request.fullName(), request.specialty(), request.room(), request.consultationFee(),
                request.active() == null || request.active());
        List<DoctorSchedule> schedule = toSchedule(request.schedule());
        // Hibernate inserts before it deletes orphans; flush the removal first so the
        // unique (doctor_id, day_of_week) constraint never sees two rows for one day.
        doctor.replaceSchedule(List.of());
        doctors.flush();
        doctor.replaceSchedule(schedule);
        return DoctorResponse.of(doctor);
    }

    /** Free bookable start times for one doctor on one day. */
    @GetMapping("/{id}/slots")
    public List<LocalDateTime> freeSlots(@PathVariable Long id,
                                         @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return appointments.freeSlots(id, date);
    }

    private Doctor find(Long id) {
        return doctors.findById(id).orElseThrow(() -> new NotFoundException("Doctor", id));
    }

    private static List<DoctorSchedule> toSchedule(List<ScheduleItem> items) {
        if (items == null) {
            return List.of();
        }
        Set<DayOfWeek> seen = new HashSet<>();
        for (ScheduleItem item : items) {
            if (!seen.add(item.dayOfWeek())) {
                throw new BusinessRuleException("Schedule lists " + item.dayOfWeek() + " twice");
            }
            if (!item.start().isBefore(item.end())) {
                throw new BusinessRuleException("Schedule for " + item.dayOfWeek() + " must start before it ends");
            }
        }
        return items.stream()
                .map(item -> new DoctorSchedule(item.dayOfWeek(), item.start(), item.end(), item.slotMinutes()))
                .toList();
    }

    public record ScheduleItem(
            @NotNull DayOfWeek dayOfWeek,
            @NotNull LocalTime start,
            @NotNull LocalTime end,
            @Min(5) @Max(240) int slotMinutes) {
    }

    public record DoctorRequest(
            @NotBlank String fullName,
            @NotBlank String specialty,
            String room,
            @NotNull @PositiveOrZero BigDecimal consultationFee,
            Boolean active,
            List<@Valid ScheduleItem> schedule) {
    }

    public record DoctorResponse(Long id, String fullName, String specialty, String room,
                                 BigDecimal consultationFee, boolean active, List<ScheduleItem> schedule) {

        static DoctorResponse of(Doctor doctor) {
            List<ScheduleItem> schedule = doctor.getSchedule().stream()
                    .map(s -> new ScheduleItem(s.getDayOfWeek(), s.getStartTime(), s.getEndTime(), s.getSlotMinutes()))
                    .sorted((a, b) -> a.dayOfWeek().compareTo(b.dayOfWeek()))
                    .toList();
            return new DoctorResponse(doctor.getId(), doctor.getFullName(), doctor.getSpecialty(), doctor.getRoom(),
                    doctor.getConsultationFee(), doctor.isActive(), schedule);
        }
    }
}
