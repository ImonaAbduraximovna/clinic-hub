package uz.imona.clinichub.auth;

import java.util.List;
import org.springframework.security.oauth2.jwt.Jwt;

/** What a request is allowed to see, read from the caller's token. */
public record CurrentUser(String username, Role role, Long doctorId) {

    public static CurrentUser from(Jwt jwt) {
        List<String> roles = jwt.getClaimAsStringList("roles");
        Role role = Role.valueOf(roles.get(0));
        Object doctorClaim = jwt.getClaims().get("doctorId");
        Long doctorId = doctorClaim instanceof Number number ? number.longValue() : null;
        return new CurrentUser(jwt.getSubject(), role, doctorId);
    }

    public boolean isDoctor() {
        return role == Role.DOCTOR;
    }
}
