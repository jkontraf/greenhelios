package test02;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.context.MessageSource;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.Locale;
import java.util.Optional;

@ControllerAdvice
public class ProfileMultipartExceptionHandler {

    private final MessageSource messageSource;

    public ProfileMultipartExceptionHandler(MessageSource messageSource) {
        this.messageSource = messageSource;
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public String handleMultipartTooLarge(
            MaxUploadSizeExceededException ignored,
            HttpServletRequest request,
            RedirectAttributes redirectAttributes) {
        String path = Optional.ofNullable(request != null ? request.getRequestURI() : null).orElse("");
        if (!path.endsWith("/profile/photo")) {
            return "redirect:/dashboard";
        }

        Locale locale = LocaleContextHolder.getLocale();
        redirectAttributes.addFlashAttribute(
                "profileErrorMessage",
                messageSource.getMessage("profile.photo.error.requestTooLarge", null, locale));
        return "redirect:/profile";
    }
}
