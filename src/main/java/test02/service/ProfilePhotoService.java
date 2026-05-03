package test02.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import test02.model.User;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

@Service
public class ProfilePhotoService {

    /** Maximum width and height in pixels (inclusive). */
    public static final int MAX_SIDE_PX = 400;

    private static final List<String> ALLOWED_EXTENSIONS = List.of("jpg", "jpeg", "png", "webp");
    private static final Set<String> ALLOWED_STORAGE_EXT = Set.of("jpg", "png", "webp");

    private final Path uploadDir;
    private final String configuredAdminUsername;
    private final String adminDefaultAvatarUrl;

    public ProfilePhotoService(
            @Value("${app.uploads.dir:uploads/profile-photos}") String uploadDir,
            @Value("${app.security.admin.username:}") String adminUsername,
            @Value("${app.admin.default-avatar:/images/admin-avatar.png}") String adminDefaultAvatarUrl) {
        this.uploadDir = Path.of(uploadDir);
        this.configuredAdminUsername = adminUsername == null ? "" : adminUsername.trim();
        this.adminDefaultAvatarUrl = adminDefaultAvatarUrl == null || adminDefaultAvatarUrl.isBlank()
                ? "/images/admin-avatar.png"
                : adminDefaultAvatarUrl.trim();
    }

    public Optional<String> findProfilePhotoUrl(User user) {
        if (user == null || user.getId() == null) {
            return Optional.empty();
        }

        for (String extension : ALLOWED_EXTENSIONS) {
            Path candidate = uploadDir.resolve(fileName(user.getId(), extension));
            if (Files.exists(candidate)) {
                return Optional.of("/profile-uploads/" + candidate.getFileName());
            }
        }

        if (!configuredAdminUsername.isEmpty()
                && user.getEmail() != null
                && user.getEmail().equalsIgnoreCase(configuredAdminUsername)) {
            return Optional.of(adminDefaultAvatarUrl);
        }

        return Optional.empty();
    }

    public void saveProfilePhoto(User user, MultipartFile file) throws IOException {
        if (user == null || user.getId() == null) {
            throw new IllegalStateException("Authenticated user is missing an id");
        }
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException(ProfilePhotoUploadErrors.NO_FILE);
        }

        String storageExtension = resolveStorageExtension(file);
        byte[] bytes = file.getBytes();
        validatePixelDimensions(bytes);

        Files.createDirectories(uploadDir);
        deleteExistingPhotos(user.getId());
        Path target = uploadDir.resolve(fileName(user.getId(), storageExtension));
        Files.write(target, bytes);
    }

    public Path uploadDirectory() {
        return uploadDir.toAbsolutePath().normalize();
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

    private void deleteExistingPhotos(Long userId) throws IOException {
        for (String extension : ALLOWED_EXTENSIONS) {
            Files.deleteIfExists(uploadDir.resolve(fileName(userId, extension)));
        }
    }

    private String fileName(Long userId, String extension) {
        return "user-" + userId + "." + extension;
    }
}
