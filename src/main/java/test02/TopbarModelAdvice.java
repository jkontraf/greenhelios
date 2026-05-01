package test02;

import jakarta.annotation.Nullable;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;
import test02.model.User;
import test02.service.CurrentUserService;
import test02.service.ProfilePhotoService;

import java.security.Principal;

@ControllerAdvice
public class TopbarModelAdvice {

    private final CurrentUserService currentUserService;
    private final ProfilePhotoService profilePhotoService;

    public TopbarModelAdvice(CurrentUserService currentUserService, ProfilePhotoService profilePhotoService) {
        this.currentUserService = currentUserService;
        this.profilePhotoService = profilePhotoService;
    }

    /**
     * Profile image URL for the signed-in user (upload, or bundled admin default when applicable).
     */
    @ModelAttribute("topbarProfilePhotoUrl")
    public String topbarProfilePhotoUrl(@Nullable Principal principal) {
        if (principal == null || principal.getName() == null || principal.getName().isBlank()) {
            return null;
        }
        if ("anonymousUser".equalsIgnoreCase(principal.getName())) {
            return null;
        }
        try {
            User user = currentUserService.resolveAuthenticatedUser(principal);
            return profilePhotoService.findProfilePhotoUrl(user).orElse(null);
        } catch (RuntimeException ignored) {
            return null;
        }
    }
}
