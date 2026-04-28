package test02.security;

import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import test02.repository.UserRepository;

@Service
public class DatabaseUserDetailsService implements UserDetailsService {

    private final UserRepository userRepository;

    public DatabaseUserDetailsService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Override
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        test02.model.User appUser = userRepository.findByEmailIgnoreCase(username)
                .orElseThrow(() -> new UsernameNotFoundException("User not found"));

        if (!appUser.isEnabled() || appUser.getPasswordHash() == null || appUser.getPasswordHash().isBlank()) {
            throw new UsernameNotFoundException("User is not available for authentication");
        }

        String role = appUser.getRole() == null || appUser.getRole().isBlank()
                ? "USER"
                : appUser.getRole().replaceFirst("^ROLE_", "").toUpperCase();

        return User.withUsername(appUser.getEmail())
                .password(appUser.getPasswordHash())
                .roles(role)
                .disabled(!appUser.isEnabled())
                .build();
    }
}
