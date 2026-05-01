package test02.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import test02.model.User;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

@Service
public class ProfilePhotoService {

    private static final List<String> ALLOWED_EXTENSIONS = List.of("jpg", "jpeg", "png", "webp");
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
            throw new IllegalArgumentException("Please choose an image to upload");
        }

        String extension = extensionFor(file);
        Files.createDirectories(uploadDir);
        deleteExistingPhotos(user.getId());
        Files.copy(file.getInputStream(), uploadDir.resolve(fileName(user.getId(), extension)), StandardCopyOption.REPLACE_EXISTING);
    }

    public Path uploadDirectory() {
        return uploadDir.toAbsolutePath().normalize();
    }

    private void deleteExistingPhotos(Long userId) throws IOException {
        for (String extension : ALLOWED_EXTENSIONS) {
            Files.deleteIfExists(uploadDir.resolve(fileName(userId, extension)));
        }
    }

    private String extensionFor(MultipartFile file) {
        String contentType = file.getContentType() == null ? "" : file.getContentType().toLowerCase(Locale.ROOT);
        return switch (contentType) {
            case "image/jpeg" -> "jpg";
            case "image/png" -> "png";
            case "image/webp" -> "webp";
            default -> throw new IllegalArgumentException("Only JPG, PNG, or WEBP images are supported");
        };
    }

    private String fileName(Long userId, String extension) {
        return "user-" + userId + "." + extension;
    }
}
