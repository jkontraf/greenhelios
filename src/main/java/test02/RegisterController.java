package test02;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.context.MessageSource;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import test02.model.User;
import test02.repository.UserRepository;

import java.util.Locale;

@Controller
public class RegisterController {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final MessageSource messageSource;

    public RegisterController(UserRepository userRepository,
                              PasswordEncoder passwordEncoder,
                              MessageSource messageSource) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.messageSource = messageSource;
    }

    @GetMapping("/register")
    public String registerForm(Model model, Authentication authentication) {
        if (authentication != null
                && authentication.isAuthenticated()
                && !(authentication instanceof AnonymousAuthenticationToken)) {
            return "redirect:/dashboard";
        }
        if (!model.containsAttribute("registerForm")) {
            model.addAttribute("registerForm", new RegisterForm());
        }
        return "register";
    }

    @PostMapping("/register")
    public String registerSubmit(@Valid @ModelAttribute("registerForm") RegisterForm form,
                                 BindingResult bindingResult,
                                 RedirectAttributes redirectAttributes) {
        Locale locale = LocaleContextHolder.getLocale();

        if (bindingResult.hasErrors()) {
            return "register";
        }

        String email = form.getEmail().trim();

        if (!form.getPassword().equals(form.getConfirmPassword())) {
            bindingResult.reject("passwordMismatch",
                    messageSource.getMessage("register.error.passwordMismatch", null, locale));
        }
        if (userRepository.findByEmailIgnoreCase(email).isPresent()) {
            bindingResult.reject("duplicateEmail",
                    messageSource.getMessage("register.error.duplicateEmail", null, locale));
        }
        if (bindingResult.hasErrors()) {
            return "register";
        }

        User user = new User(email);
        user.setPasswordHash(passwordEncoder.encode(form.getPassword()));
        user.setRole("USER");
        user.setEnabled(true);
        userRepository.save(user);

        redirectAttributes.addFlashAttribute("registerSuccessMessage",
                messageSource.getMessage("register.flash.success", null, locale));

        return "redirect:/login";
    }

    public static class RegisterForm {
        @NotBlank(message = "{register.validation.emailRequired}")
        @Email(message = "{register.validation.emailInvalid}")
        private String email;

        @NotBlank(message = "{register.validation.passwordRequired}")
        @Size(min = 8, max = 100, message = "{register.validation.passwordSize}")
        private String password;

        @NotBlank(message = "{register.validation.confirmRequired}")
        private String confirmPassword;

        public String getEmail() {
            return email;
        }

        public void setEmail(String email) {
            this.email = email;
        }

        public String getPassword() {
            return password;
        }

        public void setPassword(String password) {
            this.password = password;
        }

        public String getConfirmPassword() {
            return confirmPassword;
        }

        public void setConfirmPassword(String confirmPassword) {
            this.confirmPassword = confirmPassword;
        }
    }
}
