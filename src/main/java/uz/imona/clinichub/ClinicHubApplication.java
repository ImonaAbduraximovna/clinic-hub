package uz.imona.clinichub;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class ClinicHubApplication {

    public static void main(String[] args) {
        SpringApplication.run(ClinicHubApplication.class, args);
    }
}
