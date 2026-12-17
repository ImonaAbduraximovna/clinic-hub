package uz.imona.clinichub.config;

import java.time.Duration;
import java.time.ZoneId;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app")
public record AppProperties(ZoneId clinicZone, Jwt jwt, Bootstrap bootstrap) {

    public record Jwt(String secret, Duration ttl, String issuer) {
    }

    /** First admin account, created only when the user table is empty. */
    public record Bootstrap(String adminUsername, String adminPassword) {
    }
}
