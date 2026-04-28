package test02.service;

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

    private final NotificationRepository notificationRepository;

    public NotificationService(NotificationRepository notificationRepository) {
        this.notificationRepository = notificationRepository;
    }

    @Transactional(readOnly = true)
    public List<NotificationView> getRecentForUser(Long userId) {
        return notificationRepository.findTop50ByUserIdOrderByCreatedAtDescIdDesc(userId).stream()
                .map(notification -> new NotificationView(
                        notification.getIconClass(),
                        notification.getIconSymbol(),
                        notification.getTitle(),
                        notification.getMessage()
                ))
                .toList();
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

    public record NotificationView(String iconClass, String iconSymbol, String title, String description) {
    }
}
