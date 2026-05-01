package test02;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

/**
 * Spring 6 / Thymeleaf 3.1+: #request is no longer available in template expressions.
 * Exposing the servlet request allows {@code @localeUrls.withLang(...)} links to resolve.
 */
@ControllerAdvice
public class ThymeleafMvcRequestAdvice {

    @ModelAttribute("mvcRequest")
    public HttpServletRequest mvcRequest(HttpServletRequest request) {
        return request;
    }
}
