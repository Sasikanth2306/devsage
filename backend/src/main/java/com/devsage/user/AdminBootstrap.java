package com.devsage.user;

import com.devsage.config.DevSageProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/** Creates the first admin from configuration if it does not exist yet. */
@Component
@Order(1)
public class AdminBootstrap implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminBootstrap.class);

    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final DevSageProperties.Bootstrap cfg;

    public AdminBootstrap(UserRepository users, PasswordEncoder encoder, DevSageProperties props) {
        this.users = users;
        this.encoder = encoder;
        this.cfg = props.bootstrap();
    }

    @Override
    public void run(ApplicationArguments args) {
        if (cfg.adminPassword() == null || cfg.adminPassword().isBlank() || users.existsByUsername(cfg.adminUsername())) {
            return;
        }
        users.save(new User(cfg.adminUsername(), cfg.adminEmail(), encoder.encode(cfg.adminPassword()),
                "Administrator", Role.ADMIN, "platform"));
        log.info("Created bootstrap admin '{}'", cfg.adminUsername());
    }
}
