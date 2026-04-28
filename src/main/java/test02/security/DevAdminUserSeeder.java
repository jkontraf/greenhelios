package test02.security;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import test02.model.User;
import test02.repository.UserRepository;

@Component
@Profile("dev")
public class DevAdminUserSeeder implements ApplicationRunner {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final Environment environment;

    public DevAdminUserSeeder(UserRepository userRepository, PasswordEncoder passwordEncoder, Environment environment) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.environment = environment;
    }

    @Override
    public void run(ApplicationArguments args) {
        String username = environment.getProperty("app.security.admin.username");
        String password = environment.getProperty("app.security.admin.password");

        if (isBlank(username) || isBlank(password)) {
            throw new IllegalStateException("Dev admin credentials must be configured in application-dev.properties");
        }

        User admin = userRepository.findByEmailIgnoreCase(username).orElseGet(() -> new User(username));
        admin.setRole("ADMIN");
        admin.setEnabled(true);
        if (admin.getPasswordHash() == null || !passwordEncoder.matches(password, admin.getPasswordHash())) {
            admin.setPasswordHash(passwordEncoder.encode(password));
        }
        userRepository.save(admin);
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
