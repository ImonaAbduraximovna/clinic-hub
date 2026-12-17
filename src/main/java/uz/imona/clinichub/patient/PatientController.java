package uz.imona.clinichub.patient;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Pattern;
import java.time.LocalDate;
import java.time.LocalDateTime;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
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
import uz.imona.clinichub.common.ConflictException;
import uz.imona.clinichub.common.NotFoundException;
import uz.imona.clinichub.common.PageResponse;

@RestController
@RequestMapping("/api/patients")
public class PatientController {

    private final PatientRepository patients;

    public PatientController(PatientRepository patients) {
        this.patients = patients;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'RECEPTION', 'DOCTOR')")
    public PageResponse<PatientResponse> search(@RequestParam(defaultValue = "") String q,
                                                @RequestParam(defaultValue = "0") int page,
                                                @RequestParam(defaultValue = "20") int size) {
        PageRequest pageRequest = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100),
                Sort.by("fullName"));
        return PageResponse.of(patients.search(q.trim(), pageRequest), PatientResponse::of);
    }

    @GetMapping("/{id}")
    public PatientResponse get(@PathVariable Long id) {
        return PatientResponse.of(find(id));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ADMIN', 'RECEPTION')")
    @Transactional
    public PatientResponse register(@Valid @RequestBody PatientRequest request) {
        if (patients.existsByPhone(request.phone())) {
            throw new ConflictException("A patient with phone " + request.phone() + " is already registered");
        }
        return PatientResponse.of(patients.save(new Patient(request.fullName(), request.phone(), request.birthDate())));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'RECEPTION')")
    @Transactional
    public PatientResponse update(@PathVariable Long id, @Valid @RequestBody PatientRequest request) {
        Patient patient = find(id);
        if (patients.existsByPhoneAndIdNot(request.phone(), id)) {
            throw new ConflictException("A patient with phone " + request.phone() + " is already registered");
        }
        patient.update(request.fullName(), request.phone(), request.birthDate());
        return PatientResponse.of(patient);
    }

    private Patient find(Long id) {
        return patients.findById(id).orElseThrow(() -> new NotFoundException("Patient", id));
    }

    public record PatientRequest(
            @NotBlank String fullName,
            @NotBlank @Pattern(regexp = "\\+?[0-9]{9,15}", message = "must be 9 to 15 digits, optionally starting with +")
            String phone,
            @Past LocalDate birthDate) {
    }

    public record PatientResponse(Long id, String fullName, String phone, LocalDate birthDate, LocalDateTime createdAt) {

        static PatientResponse of(Patient patient) {
            return new PatientResponse(patient.getId(), patient.getFullName(), patient.getPhone(),
                    patient.getBirthDate(), patient.getCreatedAt());
        }
    }
}
