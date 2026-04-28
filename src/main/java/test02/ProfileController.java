package test02;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import test02.dto.NotificationType;
import test02.model.User;
import test02.repository.UserRepository;
import test02.service.CurrentUserService;
import test02.service.NotificationService;
import test02.service.ProfilePhotoService;

import java.io.IOException;
import java.security.Principal;

@Controller
public class ProfileController {

    private final UserRepository userRepository;
    private final CurrentUserService currentUserService;
    private final NotificationService notificationService;
    private final ProfilePhotoService profilePhotoService;

    public ProfileController(UserRepository userRepository,
                             CurrentUserService currentUserService,
                             NotificationService notificationService,
                             ProfilePhotoService profilePhotoService) {
        this.userRepository = userRepository;
        this.currentUserService = currentUserService;
        this.notificationService = notificationService;
        this.profilePhotoService = profilePhotoService;
    }

    @GetMapping("/profile")
    public String profilePage(Model model, Principal principal) {
        User user = currentUserService.resolveAuthenticatedUser(principal);
        if (!model.containsAttribute("profileForm")) {
            model.addAttribute("profileForm", ProfileForm.fromUser(user));
        }
        model.addAttribute("profileEmail", user.getEmail());
        model.addAttribute("profilePhotoUrl", profilePhotoService.findProfilePhotoUrl(user).orElse(null));

        return "profile";
    }

    @PostMapping("/profile/photo")
    public String uploadProfilePhoto(@RequestParam("profilePhoto") MultipartFile profilePhoto,
                                     Principal principal,
                                     RedirectAttributes redirectAttributes) {
        User user = currentUserService.resolveAuthenticatedUser(principal);
        try {
            profilePhotoService.saveProfilePhoto(user, profilePhoto);
            redirectAttributes.addFlashAttribute("profileSuccessMessage", "Profile photo uploaded successfully.");
        } catch (IllegalArgumentException | IOException ex) {
            redirectAttributes.addFlashAttribute("profileErrorMessage", ex.getMessage());
        }

        return "redirect:/profile";
    }

    @PostMapping("/profile")
    public String updateProfile(@Valid @ModelAttribute("profileForm") ProfileForm profileForm,
                                BindingResult bindingResult,
                                Principal principal,
                                Model model,
                                RedirectAttributes redirectAttributes) {
        User user = currentUserService.resolveAuthenticatedUser(principal);

        if (bindingResult.hasErrors()) {
            model.addAttribute("profileEmail", user.getEmail());
            model.addAttribute("profilePhotoUrl", profilePhotoService.findProfilePhotoUrl(user).orElse(null));

            return "profile";
        }

        user.setFirstName(profileForm.firstName().trim());
        user.setLastName(profileForm.lastName().trim());
        user.setCurrency(profileForm.currency().trim());
        user.setLanguage(profileForm.language().trim());
        user.setTimezone(profileForm.timezone().trim());
        user.setDateFormat(profileForm.dateFormat().trim());
        userRepository.save(user);
        notificationService.createNotification(
                user,
                "Profile Updated",
                "Your profile details were updated successfully.",
                NotificationType.PROFILE_UPDATED
        );

        redirectAttributes.addFlashAttribute("profileSuccessMessage", "Profile updated successfully.");

        return "redirect:/profile";
    }

    public record ProfileForm(
            @NotBlank(message = "First name is required")
            String firstName,
            @NotBlank(message = "Last name is required")
            String lastName,
            @NotBlank(message = "Currency is required")
            String currency,
            @NotBlank(message = "Language is required")
            String language,
            @NotBlank(message = "Timezone is required")
            String timezone,
            @NotBlank(message = "Date format is required")
            String dateFormat
    ) {
        static ProfileForm fromUser(User user) {
            return new ProfileForm(
                    defaultValue(user.getFirstName(), "Alex"),
                    defaultValue(user.getLastName(), "Morgan"),
                    defaultValue(user.getCurrency(), "EUR (€) - Euro"),
                    defaultValue(user.getLanguage(), "English (US)"),
                    defaultValue(user.getTimezone(), "UTC (Coordinated Universal Time)"),
                    defaultValue(user.getDateFormat(), "DD/MM/YYYY")
            );
        }

        private static String defaultValue(String value, String fallback) {
            return value == null || value.isBlank() ? fallback : value;
        }
    }
}