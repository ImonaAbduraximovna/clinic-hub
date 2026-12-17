package uz.imona.clinichub.appointment;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import uz.imona.clinichub.appointment.AppointmentService.AppointmentView;
import uz.imona.clinichub.auth.CurrentUser;

@RestController
@RequestMapping("/api/appointments")
public class AppointmentController {

    private final AppointmentService service;

    public AppointmentController(AppointmentService service) {
        this.service = service;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ADMIN', 'RECEPTION')")
    public AppointmentView book(@Valid @RequestBody BookRequest request) {
        return service.book(request.doctorId(), request.patientId(), request.startAt(), request.reason());
    }

    @GetMapping
    public List<AppointmentView> forDay(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
                                        @RequestParam(required = false) Long doctorId,
                                        @AuthenticationPrincipal Jwt jwt) {
        return service.forDay(date, doctorId, CurrentUser.from(jwt));
    }

    @GetMapping("/{id}")
    public AppointmentView get(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        return service.get(id, CurrentUser.from(jwt));
    }

    @PatchMapping("/{id}/status")
    public AppointmentView changeStatus(@PathVariable Long id, @Valid @RequestBody StatusRequest request,
                                        @AuthenticationPrincipal Jwt jwt) {
        return service.changeStatus(id, request.status(), request.diagnosis(), CurrentUser.from(jwt));
    }

    public record BookRequest(
            @NotNull Long doctorId,
            @NotNull Long patientId,
            @NotNull LocalDateTime startAt,
            @Size(max = 255) String reason) {
    }

    public record StatusRequest(@NotNull AppointmentStatus status, @Size(max = 2000) String diagnosis) {
    }
}
