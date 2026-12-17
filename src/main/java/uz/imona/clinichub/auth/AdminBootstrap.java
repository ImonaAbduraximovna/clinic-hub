package uz.imona.clinichub.auth;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import uz.imona.clinichub.config.AppProperties;

/** Creates the first admin from configuration so a fresh install can log in. */
@Component
public class AdminBootstrap implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminBootstrap.class);

    private final AppUserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final AppProperties properties;

    public AdminBootstrap(AppUserRepository users, PasswordEncoder passwordEncoder, AppProperties properties) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.properties = properties;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (users.count() > 0) {
            return;
        }
        AppProperties.Bootstrap bootstrap = properties.bootstrap();
        users.save(new AppUser(bootstrap.adminUsername(),
                passwordEncoder.encode(bootstrap.adminPassword()), Role.ADMIN, null));
        log.info("Created first admin account '{}'. Change its password before going live.", bootstrap.adminUsername());
    }
}
