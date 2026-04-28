package test02.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import test02.model.Notification;

import java.util.List;

public interface NotificationRepository extends JpaRepository<Notification, Long> {
    List<Notification> findTop50ByUserIdOrderByCreatedAtDescIdDesc(Long userId);
}
