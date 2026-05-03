package test02;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import test02.model.User;
import test02.service.CurrentUserService;
import test02.service.ProfilePhotoService;
import test02.service.ProfilePhotoService.StoredProfilePhoto;

import java.security.Principal;
import java.util.Optional;

@RestController
public class ProfilePhotoResourceController {

    private final CurrentUserService currentUserService;
    private final ProfilePhotoService profilePhotoService;

    public ProfilePhotoResourceController(CurrentUserService currentUserService,
                                          ProfilePhotoService profilePhotoService) {
        this.currentUserService = currentUserService;
        this.profilePhotoService = profilePhotoService;
    }

    @GetMapping("/profile/photo")
    public ResponseEntity<byte[]> currentUserPhoto(Principal principal) {
        User user = currentUserService.resolveAuthenticatedUser(principal);
        return toImageResponse(profilePhotoService.loadUploadedPhoto(user.getId()));
    }

    @GetMapping("/users/{userId}/profile-photo")
    public ResponseEntity<byte[]> photoForUser(@PathVariable Long userId, Principal principal) {
        User user = currentUserService.resolveAuthenticatedUser(principal);
        if (user.getId() == null || !user.getId().equals(userId)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        return toImageResponse(profilePhotoService.loadUploadedPhoto(userId));
    }

    private static ResponseEntity<byte[]> toImageResponse(Optional<StoredProfilePhoto> loaded) {
        return loaded.map(photo -> {
            MediaType ct;
            try {
                ct = MediaType.parseMediaType(photo.contentType());
            } catch (Exception ex) {
                ct = MediaType.APPLICATION_OCTET_STREAM;
            }
            return ResponseEntity.ok()
                    .header(HttpHeaders.CONTENT_DISPOSITION, "inline")
                    .header(HttpHeaders.CACHE_CONTROL, "private, max-age=3600")
                    .contentType(ct)
                    .body(photo.data());
        }).orElseGet(() -> ResponseEntity.notFound().build());
    }
}
