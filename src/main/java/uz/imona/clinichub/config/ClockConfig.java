package uz.imona.clinichub.config;

import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class ClockConfig {

    /** All "now" checks go through this clock, in the clinic's own time zone. */
    @Bean
    Clock clinicClock(AppProperties properties) {
        return Clock.system(properties.clinicZone());
    }
}
