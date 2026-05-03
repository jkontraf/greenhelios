package test02;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.context.MessageSource;
import org.springframework.context.i18n.LocaleContextHolder;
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
import test02.service.ProfilePhotoUploadErrors;

import java.io.IOException;
import java.security.Principal;
import java.util.Locale;

@Controller
public class ProfileController {

    private final UserRepository userRepository;
    private final CurrentUserService currentUserService;
    private final NotificationService notificationService;
    private final ProfilePhotoService profilePhotoService;
    private final MessageSource messageSource;

    public ProfileController(UserRepository userRepository,
                             CurrentUserService currentUserService,
                             NotificationService notificationService,
                             ProfilePhotoService profilePhotoService,
                             MessageSource messageSource) {
        this.userRepository = userRepository;
        this.currentUserService = currentUserService;
        this.notificationService = notificationService;
        this.profilePhotoService = profilePhotoService;
        this.messageSource = messageSource;
    }

    @GetMapping("/profile")
    public String profilePage(Model model, Principal principal) {
        User user = currentUserService.resolveAuthenticatedUser(principal);
        if (!model.containsAttribute("profileForm")) {
            model.addAttribute("profileForm", ProfileForm.fromUser(user));
        }
        model.addAttribute("profileEmail", user.getEmail());
        model.addAttribute("profilePhotoUrl", profilePhotoService.findProfilePhotoUrl(user).orElse(null));
        model.addAttribute("profilePhotoMaxSidePx", ProfilePhotoService.MAX_SIDE_PX);

        return "profile";
    }

    @PostMapping("/profile/photo")
    public String uploadProfilePhoto(@RequestParam("profilePhoto") MultipartFile profilePhoto,
                                     Principal principal,
                                     RedirectAttributes redirectAttributes) {
        User user = currentUserService.resolveAuthenticatedUser(principal);
        Locale locale = LocaleContextHolder.getLocale();
        try {
            profilePhotoService.saveProfilePhoto(user, profilePhoto);
            redirectAttributes.addFlashAttribute(
                    "profileSuccessMessage",
                    messageSource.getMessage("profile.flash.photoUploaded", null, locale));
        } catch (IllegalArgumentException | IOException ex) {
            redirectAttributes.addFlashAttribute(
                    "profileErrorMessage",
                    resolvePhotoUploadError(ex, locale));
        } catch (RuntimeException ignored) {
            redirectAttributes.addFlashAttribute(
                    "profileErrorMessage",
                    messageSource.getMessage("profile.photo.error.generic", null, locale));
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
            model.addAttribute("profilePhotoMaxSidePx", ProfilePhotoService.MAX_SIDE_PX);

            return "profile";
        }

        user.setFirstName(profileForm.firstName().trim());
        user.setLastName(profileForm.lastName().trim());
        user.setCurrency(profileForm.currency().trim());
        user.setLanguage(profileForm.language().trim());
        user.setTimezone(profileForm.timezone().trim());
        user.setDateFormat(profileForm.dateFormat().trim());
        userRepository.save(user);
        Locale locale = LocaleContextHolder.getLocale();
        notificationService.createNotification(
                user,
                messageSource.getMessage("profile.notif.saveTitle", null, locale),
                messageSource.getMessage("profile.notif.saveBody", null, locale),
                NotificationType.PROFILE_UPDATED
        );

        redirectAttributes.addFlashAttribute(
                "profileSuccessMessage",
                messageSource.getMessage("profile.flash.saved", null, locale));

        return "redirect:/profile";
    }

    private String resolvePhotoUploadError(Throwable ex, Locale locale) {
        if (ex instanceof IllegalArgumentException iae) {
            String message = iae.getMessage();
            if (ProfilePhotoUploadErrors.NO_FILE.equals(message)) {
                return messageSource.getMessage("profile.photo.error.noFile", null, locale);
            }
            if (ProfilePhotoUploadErrors.BAD_TYPE.equals(message)) {
                return messageSource.getMessage("profile.photo.error.type", null, locale);
            }
            if (ProfilePhotoUploadErrors.DIMENSIONS_TOO_LARGE.equals(message)) {
                return messageSource.getMessage("profile.photo.error.dimensionsTooLarge", null, locale);
            }
            if (ProfilePhotoUploadErrors.UNREADABLE_IMAGE.equals(message)) {
                return messageSource.getMessage("profile.photo.error.unreadable", null, locale);
            }
            if (ProfilePhotoUploadErrors.FILE_TOO_LARGE.equals(message)) {
                return messageSource.getMessage("profile.photo.error.fileTooLarge", null, locale);
            }
        }
        if (ex instanceof IOException) {
            return messageSource.getMessage("profile.photo.error.io", null, locale);
        }
        return messageSource.getMessage("profile.photo.error.generic", null, locale);
    }

    public record ProfileForm(
            @NotBlank(message = "{profile.validation.firstNameRequired}")
            String firstName,
            @NotBlank(message = "{profile.validation.lastNameRequired}")
            String lastName,
            @NotBlank(message = "{profile.validation.currencyRequired}")
            String currency,
            @NotBlank(message = "{profile.validation.languageRequired}")
            String language,
            @NotBlank(message = "{profile.validation.timezoneRequired}")
            String timezone,
            @NotBlank(message = "{profile.validation.dateFormatRequired}")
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