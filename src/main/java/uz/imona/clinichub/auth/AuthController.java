package uz.imona.clinichub.auth;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import uz.imona.clinichub.common.BusinessRuleException;
import uz.imona.clinichub.common.ConflictException;
import uz.imona.clinichub.common.NotFoundException;
import uz.imona.clinichub.doctor.DoctorRepository;

@RestController
public class AuthController {

    private final AppUserRepository users;
    private final DoctorRepository doctors;
    private final PasswordEncoder passwordEncoder;
    private final TokenService tokens;

    public AuthController(AppUserRepository users, DoctorRepository doctors,
                          PasswordEncoder passwordEncoder, TokenService tokens) {
        this.users = users;
        this.doctors = doctors;
        this.passwordEncoder = passwordEncoder;
        this.tokens = tokens;
    }

    @PostMapping("/api/auth/login")
    public TokenService.TokenResponse login(@Valid @RequestBody LoginRequest request) {
        AppUser user = users.findByUsername(request.username())
                .filter(found -> passwordEncoder.matches(request.password(), found.getPasswordHash()))
                .orElseThrow(() -> new BadCredentialsException("bad credentials"));
        return tokens.issue(user);
    }

    @PostMapping("/api/users")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public UserResponse createUser(@Valid @RequestBody CreateUserRequest request) {
        if (users.existsByUsername(request.username())) {
            throw new ConflictException("Username " + request.username() + " is taken");
        }
        if (request.role() == Role.DOCTOR) {
            if (request.doctorId() == null) {
                throw new BusinessRuleException("A DOCTOR account must be linked to a doctor");
            }
            if (!doctors.existsById(request.doctorId())) {
                throw new NotFoundException("Doctor", request.doctorId());
            }
        } else if (request.doctorId() != null) {
            throw new BusinessRuleException("Only DOCTOR accounts can be linked to a doctor");
        }
        AppUser saved = users.save(new AppUser(request.username(),
                passwordEncoder.encode(request.password()), request.role(), request.doctorId()));
        return new UserResponse(saved.getId(), saved.getUsername(), saved.getRole(), saved.getDoctorId());
    }

    public record LoginRequest(@NotBlank String username, @NotBlank String password) {
    }

    public record CreateUserRequest(
            @NotBlank @Size(min = 3, max = 50) String username,
            @NotBlank @Size(min = 8, max = 72) String password,
            @NotNull Role role,
            Long doctorId) {
    }

    public record UserResponse(Long id, String username, Role role, Long doctorId) {
    }
}
