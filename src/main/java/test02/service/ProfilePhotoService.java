package test02.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import test02.model.User;
import test02.model.UserProfilePhoto;
import test02.repository.UserProfilePhotoRepository;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

@Service
public class ProfilePhotoService {

    /** Maximum width and height in pixels (inclusive). */
    public static final int MAX_SIDE_PX = 400;

    /** Upper bound on upload size (bytes) before dimension checks. */
    public static final long MAX_FILE_BYTES = 768 * 1024;

    private static final Set<String> ALLOWED_STORAGE_EXT = Set.of("jpg", "png", "webp");

    private final UserProfilePhotoRepository profilePhotoRepository;
    private final String configuredAdminUsername;
    private final String adminDefaultAvatarUrl;

    public ProfilePhotoService(
            UserProfilePhotoRepository profilePhotoRepository,
            @Value("${app.security.admin.username:}") String adminUsername,
            @Value("${app.admin.default-avatar:/images/admin-avatar.png}") String adminDefaultAvatarUrl) {
        this.profilePhotoRepository = profilePhotoRepository;
        this.configuredAdminUsername = adminUsername == null ? "" : adminUsername.trim();
        this.adminDefaultAvatarUrl = adminDefaultAvatarUrl == null || adminDefaultAvatarUrl.isBlank()
                ? "/images/admin-avatar.png"
                : adminDefaultAvatarUrl.trim();
    }

    /**
     * URL for the profile image shown in the UI: DB-backed upload with cache-busting query param,
     * or the bundled default avatar for the configured admin account when no upload exists.
     */
    public Optional<String> findProfilePhotoUrl(User user) {
        if (user == null || user.getId() == null) {
            return Optional.empty();
        }

        Optional<String> dbUrl = profilePhotoRepository
                .findUpdatedAtForUser(user.getId())
                .map(ts -> "/profile/photo?v=" + ts.toEpochMilli());
        if (dbUrl.isPresent()) {
            return dbUrl;
        }

        if (!configuredAdminUsername.isEmpty()
                && user.getEmail() != null
                && user.getEmail().equalsIgnoreCase(configuredAdminUsername)) {
            return Optional.of(adminDefaultAvatarUrl);
        }

        return Optional.empty();
    }

    /** Binary payload for authenticated image endpoints (never the default bundled avatar path). */
    @Transactional(readOnly = true)
    public Optional<StoredProfilePhoto> loadUploadedPhoto(Long userId) {
        if (userId == null) {
            return Optional.empty();
        }
        return profilePhotoRepository.findById(userId).map(StoredProfilePhoto::fromEntity);
    }

    @Transactional
    public void saveProfilePhoto(User user, MultipartFile file) throws IOException {
        if (user == null || user.getId() == null) {
            throw new IllegalStateException("Authenticated user is missing an id");
        }
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException(ProfilePhotoUploadErrors.NO_FILE);
        }

        long declaredSize = file.getSize();
        if (declaredSize > MAX_FILE_BYTES) {
            throw new IllegalArgumentException(ProfilePhotoUploadErrors.FILE_TOO_LARGE);
        }

        String normalizedContentType = resolveStorageExtension(file);
        String mimeForStorage = mimeForStoredFormat(normalizedContentType);
        byte[] bytes = file.getBytes();
        if (bytes.length > MAX_FILE_BYTES) {
            throw new IllegalArgumentException(ProfilePhotoUploadErrors.FILE_TOO_LARGE);
        }
        validatePixelDimensions(bytes);

        String safeName = sanitizedOriginalFilename(file.getOriginalFilename(), normalizedContentType);

        UserProfilePhoto entity = profilePhotoRepository.findById(user.getId()).orElse(new UserProfilePhoto());
        entity.setUserId(user.getId());
        entity.setFileName(safeName);
        entity.setContentType(mimeForStorage);
        entity.setData(bytes);
        profilePhotoRepository.save(entity);
    }

    private static String mimeForStoredFormat(String storageExtension) {
        return switch (storageExtension) {
            case "jpg" -> "image/jpeg";
            case "png" -> "image/png";
            case "webp" -> "image/webp";
            default -> throw new IllegalStateException(storageExtension);
        };
    }

    private static String sanitizedOriginalFilename(String originalFilename, String storageExtension) {
        if (originalFilename == null || originalFilename.isBlank()) {
            return "profile." + storageExtension;
        }
        String base = originalFilename.trim();
        if (base.length() > 220) {
            base = base.substring(base.length() - 220);
        }
        base = base.replaceAll("[\\\\/:*?\"<>|%\\x00-\\x1f]", "_");
        return base.toLowerCase(Locale.ROOT);
    }

    private static void validatePixelDimensions(byte[] bytes) throws IOException {
        BufferedImage img;
        try (var in = new ByteArrayInputStream(bytes)) {
            img = ImageIO.read(in);
        }
        if (img == null) {
            throw new IllegalArgumentException(ProfilePhotoUploadErrors.UNREADABLE_IMAGE);
        }
        if (img.getWidth() > MAX_SIDE_PX || img.getHeight() > MAX_SIDE_PX) {
            throw new IllegalArgumentException(ProfilePhotoUploadErrors.DIMENSIONS_TOO_LARGE);
        }
    }

    /**
     * Validates MIME / filename and returns the normalized on-disk/storage extension ({@code jpg}, {@code png}, {@code webp}).
     */
    private static String resolveStorageExtension(MultipartFile file) {
        String mime = file.getContentType() == null ? "" : file.getContentType().toLowerCase(Locale.ROOT).trim();
        String fromMime = extensionFromMime(mime);
        String fromName = normalizeFilenameExtension(extractFilenameExtension(file.getOriginalFilename()));

        if (fromMime != null) {
            if (fromName != null && !fromName.equals(fromMime)) {
                throw new IllegalArgumentException(ProfilePhotoUploadErrors.BAD_TYPE);
            }
            return fromMime;
        }
        if (fromName != null && ALLOWED_STORAGE_EXT.contains(fromName)
                && (mime.isEmpty() || "application/octet-stream".equals(mime))) {
            return fromName;
        }
        throw new IllegalArgumentException(ProfilePhotoUploadErrors.BAD_TYPE);
    }

    private static String extensionFromMime(String mime) {
        return switch (mime) {
            case "image/jpeg", "image/jpg", "image/pjpeg" -> "jpg";
            case "image/png" -> "png";
            case "image/webp" -> "webp";
            default -> null;
        };
    }

    private static String extractFilenameExtension(String originalFilename) {
        if (originalFilename == null || originalFilename.isBlank()) {
            return null;
        }
        int dot = originalFilename.lastIndexOf('.');
        if (dot < 0 || dot >= originalFilename.length() - 1) {
            return null;
        }
        return originalFilename.substring(dot + 1).trim();
    }

    private static String normalizeFilenameExtension(String ext) {
        if (ext == null || ext.isBlank()) {
            return null;
        }
        ext = ext.toLowerCase(Locale.ROOT);
        if ("jpeg".equals(ext)) {
            return "jpg";
        }
        return ext;
    }

    public record StoredProfilePhoto(byte[] data, String contentType, java.time.Instant updatedAt) {
        static StoredProfilePhoto fromEntity(UserProfilePhoto e) {
            return new StoredProfilePhoto(e.getData(), e.getContentType(), e.getUpdatedAt());
        }
    }
}
