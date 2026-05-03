package test02.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import test02.model.UserProfilePhoto;

import java.time.Instant;
import java.util.Optional;

@Repository
public interface UserProfilePhotoRepository extends JpaRepository<UserProfilePhoto, Long> {

    /** Avoid loading BYTEA when only building cache-busting URL parameters. */
    @Query("select p.updatedAt from UserProfilePhoto p where p.userId = :userId")
    Optional<Instant> findUpdatedAtForUser(@Param("userId") Long userId);
}
