package test02;

import jakarta.annotation.Nullable;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;
import test02.model.User;
import test02.service.CurrentUserService;
import test02.service.NotificationService;

import java.security.Principal;
import java.util.Collections;
import java.util.List;

/**
 * Populates the authenticated top-bar notification dropdown; fails safe (empty / zero counts).
 */
@ControllerAdvice
public class TopbarNotificationsAdvice {

    private final CurrentUserService currentUserService;
    private final NotificationService notificationService;

    public TopbarNotificationsAdvice(CurrentUserService currentUserService,
                                     NotificationService notificationService) {
        this.currentUserService = currentUserService;
        this.notificationService = notificationService;
    }

    @ModelAttribute("topbarUnreadNotificationCount")
    public long topbarUnreadNotificationCount(@Nullable Principal principal) {
        try {
            User user = resolveNonAnonymousUser(principal);
            return user != null ? notificationService.countUnseenForUser(user.getId()) : 0L;
        } catch (RuntimeException ignored) {
            return 0L;
        }
    }

    @ModelAttribute("topbarNotificationPreview")
    public List<NotificationService.NotificationView> topbarNotificationPreview(@Nullable Principal principal) {
        try {
            User user = resolveNonAnonymousUser(principal);
            return user != null ? notificationService.getPreviewForTopbar(user.getId()) : Collections.emptyList();
        } catch (RuntimeException ignored) {
            return Collections.emptyList();
        }
    }

    private User resolveNonAnonymousUser(@Nullable Principal principal) {
        if (principal == null || principal.getName() == null || principal.getName().isBlank()) {
            return null;
        }
        if ("anonymousUser".equalsIgnoreCase(principal.getName())) {
            return null;
        }
        return currentUserService.resolveAuthenticatedUser(principal);
    }
}
