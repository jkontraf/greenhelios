package test02;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import test02.model.User;
import test02.service.CurrentUserService;
import test02.service.NotificationService;

import java.security.Principal;
import java.util.List;

@Controller
public class NotificationsController {
    private final CurrentUserService currentUserService;
    private final NotificationService notificationService;

    public NotificationsController(CurrentUserService currentUserService, NotificationService notificationService) {
        this.currentUserService = currentUserService;
        this.notificationService = notificationService;
    }

    @GetMapping("/notifications")
    public String notificationsPage(Model model, Principal principal) {
        User user = currentUserService.resolveAuthenticatedUser(principal);
        List<NotificationService.NotificationView> notifications = notificationService.getRecentForUser(user.getId());

        model.addAttribute("notifications", notifications);
        model.addAttribute("notificationCount", notifications.size());
        model.addAttribute("hasNotifications", !notifications.isEmpty());

        return "notifications";
    }
}