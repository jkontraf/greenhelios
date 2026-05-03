package test02;

import org.springframework.context.MessageSource;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.ResponseBody;
import test02.model.User;
import test02.service.CurrentUserService;
import test02.service.NotificationService;

import java.security.Principal;
import java.util.List;
import java.util.Locale;

@Controller
public class NotificationsController {
    private final CurrentUserService currentUserService;
    private final NotificationService notificationService;
    private final MessageSource messageSource;

    public NotificationsController(CurrentUserService currentUserService,
                                   NotificationService notificationService,
                                   MessageSource messageSource) {
        this.currentUserService = currentUserService;
        this.notificationService = notificationService;
        this.messageSource = messageSource;
    }

    @GetMapping("/notifications")
    public String notificationsPage(Model model, Principal principal) {
        User user = currentUserService.resolveAuthenticatedUser(principal);
        notificationService.markAllSeenForUser(user.getId());
        List<NotificationService.NotificationView> notifications = notificationService.getRecentForUser(user.getId());
        int count = notifications.size();
        Locale locale = LocaleContextHolder.getLocale();

        model.addAttribute("notifications", notifications);
        model.addAttribute("notificationCount", count);
        model.addAttribute("hasNotifications", !notifications.isEmpty());
        model.addAttribute("notificationsCountLabel",
                messageSource.getMessage("notifications.count", new Object[]{count}, locale));

        return "notifications";
    }

    @PostMapping("/notifications/mark-read")
    @ResponseBody
    public ResponseEntity<Void> markNotificationsRead(Principal principal) {
        User user = currentUserService.resolveAuthenticatedUser(principal);
        notificationService.markAllSeenForUser(user.getId());
        return ResponseEntity.noContent().build();
    }
}
