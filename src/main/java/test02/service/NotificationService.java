package test02.service;

import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import test02.dto.NotificationType;
import test02.model.Notification;
import test02.model.User;
import test02.repository.NotificationRepository;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class NotificationService {

    /** Items shown inside the authenticated top-bar notification dropdown */
    static final int TOPBAR_PREVIEW_LIMIT = 8;

    private final NotificationRepository notificationRepository;

    public NotificationService(NotificationRepository notificationRepository) {
        this.notificationRepository = notificationRepository;
    }

    @Transactional(readOnly = true)
    public List<NotificationView> getRecentForUser(Long userId) {
        return notificationRepository.findTop50ByUserIdOrderByCreatedAtDescIdDesc(userId).stream()
                .map(this::toView)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<NotificationView> getPreviewForTopbar(Long userId) {
        PageRequest pageable = PageRequest.of(0, TOPBAR_PREVIEW_LIMIT);
        return notificationRepository.findRecentForTopbar(userId, pageable).stream()
                .map(this::toView)
                .toList();
    }

    @Transactional(readOnly = true)
    public long countUnseenForUser(Long userId) {
        return notificationRepository.countByUserIdAndSeenIsFalse(userId);
    }

    /** Marks every notification row for the user as seen (sidebar + bell badge). */
    @Transactional
    public void markAllSeenForUser(Long userId) {
        notificationRepository.markAllUnreadSeenForUser(userId);
    }

    @Transactional
    public void createNotification(User user, String title, String message, NotificationType type) {
        Notification notification = new Notification(
                user,
                title,
                message,
                type.iconClass,
                type.iconSymbol,
                LocalDateTime.now()
        );
        notificationRepository.save(notification);
    }

    private NotificationView toView(Notification notification) {
        return new NotificationView(
                notification.getIconClass(),
                notification.getIconSymbol(),
                notification.getTitle(),
                notification.getMessage()
        );
    }

    public record NotificationView(String iconClass, String iconSymbol, String title, String description) {
    }
}
