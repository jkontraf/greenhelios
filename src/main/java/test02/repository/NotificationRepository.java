package test02.repository;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import test02.model.Notification;

import java.util.List;

public interface NotificationRepository extends JpaRepository<Notification, Long> {
    List<Notification> findTop50ByUserIdOrderByCreatedAtDescIdDesc(Long userId);

    @Query("SELECT n FROM Notification n WHERE n.user.id = :userId ORDER BY n.createdAt DESC, n.id DESC")
    List<Notification> findRecentForTopbar(@Param("userId") Long userId, Pageable pageable);

    long countByUserIdAndSeenIsFalse(Long userId);

    @Modifying
    @Query("UPDATE Notification n SET n.seen = true WHERE n.user.id = :userId AND n.seen = false")
    int markAllUnreadSeenForUser(@Param("userId") Long userId);
}
