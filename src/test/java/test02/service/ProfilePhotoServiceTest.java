package test02.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;
import test02.model.User;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ProfilePhotoServiceTest {

    @TempDir
    Path tempDir;

    @Test
    void saveRejectsWhenWidthExceedsMaximum() throws Exception {
        ProfilePhotoService svc = new ProfilePhotoService(tempDir.toString(), "", "/x.png");
        User u = new User("wide@test", "h", "USER", true);
        u.setId(3L);
        byte[] png = pngBytes(401, 200);
        MockMultipartFile f = new MockMultipartFile("profilePhoto", "a.png", "image/png", png);
        assertThatThrownBy(() -> svc.saveProfilePhoto(u, f))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage(ProfilePhotoUploadErrors.DIMENSIONS_TOO_LARGE);
        assertThat(isDirEmpty(tempDir)).isTrue();
    }

    @Test
    void saveAcceptsWhenSidesAtMaximum() throws Exception {
        ProfilePhotoService svc = new ProfilePhotoService(tempDir.toString(), "", "/x.png");
        User u = new User("edge@test", "h", "USER", true);
        u.setId(4L);
        byte[] png = pngBytes(400, 400);
        MockMultipartFile f = new MockMultipartFile("profilePhoto", "a.png", "image/png", png);
        svc.saveProfilePhoto(u, f);
        assertThat(Files.exists(tempDir.resolve("user-4.png"))).isTrue();
    }

    @Test
    void saveRejectsMimeAndFilenameMismatch() {
        ProfilePhotoService svc = new ProfilePhotoService(tempDir.toString(), "", "/x.png");
        User u = new User("mime@test", "h", "USER", true);
        u.setId(5L);
        MockMultipartFile f = new MockMultipartFile("profilePhoto", "photo.png", "image/jpeg", new byte[]{1});
        assertThatThrownBy(() -> svc.saveProfilePhoto(u, f))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage(ProfilePhotoUploadErrors.BAD_TYPE);
    }

    private static boolean isDirEmpty(Path dir) throws IOException {
        try (Stream<Path> entries = Files.list(dir)) {
            return entries.findAny().isEmpty();
        }
    }

    private static byte[] pngBytes(int w, int h) throws IOException {
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        ImageIO.write(img, "png", baos);
        return baos.toByteArray();
    }
}
