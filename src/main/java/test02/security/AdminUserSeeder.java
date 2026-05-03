package test02.security;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import test02.model.User;
import test02.repository.UserRepository;

/**
 * Ensures the configured admin/demo account ({@code app.security.admin.*}) exists in the database so
 * "Sign in as demo user" works. Runs in {@code dev} and {@code prod}; skipped in tests and other profiles.
 * <p>
 * On Railway ({@code prod}), credentials come from {@code APP_ADMIN_USERNAME} / {@code APP_ADMIN_PASSWORD}.
 */
@Component
@Profile({"dev", "prod"})
public class AdminUserSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminUserSeeder.class);

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final Environment environment;

    public AdminUserSeeder(UserRepository userRepository, PasswordEncoder passwordEncoder, Environment environment) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.environment = environment;
    }

    @Override
    public void run(ApplicationArguments args) {
        String username = environment.getProperty("app.security.admin.username");
        String password = environment.getProperty("app.security.admin.password");

        if (isBlank(username) || isBlank(password)) {
            if (environment.acceptsProfiles(Profiles.of("dev"))) {
                throw new IllegalStateException(
                        "Dev admin credentials must be configured (e.g. application-dev.properties or env).");
            }
            log.warn(
                    "Skipping admin/demo bootstrap: APP_ADMIN_USERNAME or APP_ADMIN_PASSWORD is unset. "
                            + "Set both on Railway so the demo sign-in button can log in.");
            return;
        }

        User admin = userRepository.findByEmailIgnoreCase(username).orElseGet(() -> new User(username));
        admin.setRole("ADMIN");
        admin.setEnabled(true);
        if (admin.getPasswordHash() == null || !passwordEncoder.matches(password, admin.getPasswordHash())) {
            admin.setPasswordHash(passwordEncoder.encode(password));
        }
        userRepository.save(admin);
        log.info("Admin/demo user ensured for {}", username);
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
