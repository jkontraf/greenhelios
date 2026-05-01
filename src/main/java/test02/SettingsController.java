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
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import test02.dto.NotificationType;
import test02.model.User;
import test02.repository.UserRepository;
import test02.service.CurrentUserService;
import test02.service.NotificationService;

import java.security.Principal;
import java.util.Locale;

@Controller
public class SettingsController {

    private final UserRepository userRepository;
    private final CurrentUserService currentUserService;
    private final NotificationService notificationService;
    private final MessageSource messageSource;

    public SettingsController(UserRepository userRepository,
                              CurrentUserService currentUserService,
                              NotificationService notificationService,
                              MessageSource messageSource) {
        this.userRepository = userRepository;
        this.currentUserService = currentUserService;
        this.notificationService = notificationService;
        this.messageSource = messageSource;
    }

    @GetMapping("/settings")
    public String settingsPage(Model model, Principal principal) {
        User user = currentUserService.resolveAuthenticatedUser(principal);
        if (!model.containsAttribute("settingsForm")) {
            model.addAttribute("settingsForm", SettingsForm.fromUser(user));
        }

        return "settings";
    }

    @PostMapping("/settings")
    public String updateSettings(@Valid @ModelAttribute("settingsForm") SettingsForm settingsForm,
                                 BindingResult bindingResult,
                                 Principal principal,
                                 RedirectAttributes redirectAttributes,
                                 Model model) {
        User user = currentUserService.resolveAuthenticatedUser(principal);

        if (bindingResult.hasErrors()) {
            model.addAttribute("settingsForm", settingsForm);
            return "settings";
        }

        user.setLanguage(settingsForm.getLanguage().trim());
        user.setEmailProductUpdates(settingsForm.isEmailProductUpdates());
        user.setEmailSecurityAlerts(settingsForm.isEmailSecurityAlerts());
        user.setEmailBillingReports(settingsForm.isEmailBillingReports());
        user.setEmailTaskReminders(settingsForm.isEmailTaskReminders());
        user.setPushDirectMessages(settingsForm.isPushDirectMessages());
        user.setPushMentions(settingsForm.isPushMentions());
        userRepository.save(user);
        Locale locale = LocaleContextHolder.getLocale();
        notificationService.createNotification(
                user,
                messageSource.getMessage("settings.notif.title", null, locale),
                messageSource.getMessage("settings.notif.body", null, locale),
                NotificationType.SETTINGS_UPDATED
        );

        redirectAttributes.addFlashAttribute(
                "settingsSuccessMessage",
                messageSource.getMessage("settings.flash.saved", null, locale)
        );

        return "redirect:/settings";
    }

    public static class SettingsForm {
        private boolean emailProductUpdates;
        private boolean emailSecurityAlerts;
        private boolean emailBillingReports;
        private boolean emailTaskReminders;
        private boolean pushDirectMessages;
        private boolean pushMentions;
        @NotBlank(message = "{settings.validation.languageRequired}")
        private String language;

        public static SettingsForm fromUser(User user) {
            SettingsForm form = new SettingsForm();
            form.setEmailProductUpdates(user.isEmailProductUpdates());
            form.setEmailSecurityAlerts(user.isEmailSecurityAlerts());
            form.setEmailBillingReports(user.isEmailBillingReports());
            form.setEmailTaskReminders(user.isEmailTaskReminders());
            form.setPushDirectMessages(user.isPushDirectMessages());
            form.setPushMentions(user.isPushMentions());
            form.setLanguage(user.getLanguage() == null || user.getLanguage().isBlank() ? "English (US)" : user.getLanguage());
            return form;
        }

        public boolean isEmailProductUpdates() {
            return emailProductUpdates;
        }

        public void setEmailProductUpdates(boolean emailProductUpdates) {
            this.emailProductUpdates = emailProductUpdates;
        }

        public boolean isEmailSecurityAlerts() {
            return emailSecurityAlerts;
        }

        public void setEmailSecurityAlerts(boolean emailSecurityAlerts) {
            this.emailSecurityAlerts = emailSecurityAlerts;
        }

        public boolean isEmailBillingReports() {
            return emailBillingReports;
        }

        public void setEmailBillingReports(boolean emailBillingReports) {
            this.emailBillingReports = emailBillingReports;
        }

        public boolean isEmailTaskReminders() {
            return emailTaskReminders;
        }

        public void setEmailTaskReminders(boolean emailTaskReminders) {
            this.emailTaskReminders = emailTaskReminders;
        }

        public boolean isPushDirectMessages() {
            return pushDirectMessages;
        }

        public void setPushDirectMessages(boolean pushDirectMessages) {
            this.pushDirectMessages = pushDirectMessages;
        }

        public boolean isPushMentions() {
            return pushMentions;
        }

        public void setPushMentions(boolean pushMentions) {
            this.pushMentions = pushMentions;
        }

        public String getLanguage() {
            return language;
        }

        public void setLanguage(String language) {
            this.language = language;
        }
    }
}