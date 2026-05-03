package test02.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import test02.model.User;
import test02.model.UserProfilePhoto;
import test02.repository.UserProfilePhotoRepository;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProfilePhotoServiceTest {

    @Mock
    private UserProfilePhotoRepository profilePhotoRepository;

    private ProfilePhotoService svc;

    @BeforeEach
    void setUp() {
        svc = new ProfilePhotoService(profilePhotoRepository, "", "/images/admin-default.png");
    }

    @Test
    void saveRejectsWhenWidthExceedsMaximum() throws Exception {
        User u = userWithId(3L);
        byte[] png = pngBytes(401, 200);
        MockMultipartFile f = new MockMultipartFile("profilePhoto", "a.png", "image/png", png);
        assertThatThrownBy(() -> svc.saveProfilePhoto(u, f))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage(ProfilePhotoUploadErrors.DIMENSIONS_TOO_LARGE);
    }

    @Test
    void saveAcceptsWhenSidesAtMaximum() throws Exception {
        User u = userWithId(4L);
        byte[] png = pngBytes(400, 400);
        MockMultipartFile f = new MockMultipartFile("profilePhoto", "a.png", "image/png", png);
        when(profilePhotoRepository.findById(4L)).thenReturn(Optional.empty());

        svc.saveProfilePhoto(u, f);

        ArgumentCaptor<UserProfilePhoto> cap = ArgumentCaptor.forClass(UserProfilePhoto.class);
        verify(profilePhotoRepository).save(cap.capture());
        assertThat(cap.getValue().getUserId()).isEqualTo(4L);
        assertThat(cap.getValue().getData()).hasSizeGreaterThanOrEqualTo(100);
        assertThat(cap.getValue().getContentType()).isEqualTo("image/png");
    }

    @Test
    void saveRejectsMimeAndFilenameMismatch() {
        User u = userWithId(5L);
        MockMultipartFile f = new MockMultipartFile("profilePhoto", "photo.png", "image/jpeg", new byte[]{1});
        assertThatThrownBy(() -> svc.saveProfilePhoto(u, f))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage(ProfilePhotoUploadErrors.BAD_TYPE);
    }

    @Test
    void saveRejectsWhenFileTooLarge() {
        User u = userWithId(6L);
        byte[] oversized = new byte[(int) ProfilePhotoService.MAX_FILE_BYTES + 1];
        oversized[oversized.length - 1] = 1;
        MockMultipartFile f = new MockMultipartFile("profilePhoto", "huge.dat", "image/png", oversized);
        assertThatThrownBy(() -> svc.saveProfilePhoto(u, f))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage(ProfilePhotoUploadErrors.FILE_TOO_LARGE);
    }

    private static User userWithId(long id) {
        User u = new User("u" + id + "@t", "h", "USER", true);
        u.setId(id);
        return u;
    }

    private static byte[] pngBytes(int w, int h) throws IOException {
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        ImageIO.write(img, "png", baos);
        return baos.toByteArray();
    }
}
