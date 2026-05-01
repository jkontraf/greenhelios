package test02.web;

import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;

import java.io.IOException;
import java.util.regex.Pattern;

@Configuration
public class MvcRenderPrimingConfiguration {

    /**
     * Prevents failures like "Cannot create a session after the response has been committed"
     * and CSRF/session writes mid-stream on huge Thymeleaf pages:
     * <ul>
     *     <li>Raises the servlet response buffer so the HTML is rarely auto-flushed before the
     *     document ends.</li>
     *     <li>On GET navigations that are not static assets, creates the session eagerly so lazy
     *     session hooks run before any payload is written.</li>
     * </ul>
     */
    @Bean
    public FilterRegistrationBean<Filter> mvcRenderPrimingFilter() {
        FilterRegistrationBean<Filter> registration = new FilterRegistrationBean<>();
        registration.setFilter(new ServletRenderPrimingFilter());
        registration.setOrder(Ordered.HIGHEST_PRECEDENCE + 80);
        return registration;
    }

    static final class ServletRenderPrimingFilter implements Filter {

        private static final int BUFFER_BYTES = 512 * 1024;

        /** Paths that are clearly not full-page Thyme/Bootstrap HTML renders. */
        private static final Pattern STATIC_PATH =
                Pattern.compile("\\.(css|js|svg|png|gif|webp|jpg|jpeg|ico|woff2|ttf|map)(\\?.+)?$");

        private static boolean isStaticLikely(HttpServletRequest request) {
            String uri = request.getRequestURI();
            int q = uri.indexOf('?');
            String path = q > 0 ? uri.substring(0, q) : uri;
            if (path.startsWith("/css/")
                    || path.startsWith("/js/")
                    || path.startsWith("/images/")
                    || path.startsWith("/h2-console")) {
                return true;
            }
            return STATIC_PATH.matcher(path).find();
        }

        @Override
        public void doFilter(jakarta.servlet.ServletRequest req, jakarta.servlet.ServletResponse resp,
                             FilterChain chain) throws IOException, ServletException {

            if (req instanceof HttpServletRequest hr && resp instanceof HttpServletResponse r) {
                if (!isStaticLikely(hr) && !r.isCommitted()) {
                    try {
                        r.setBufferSize(BUFFER_BYTES);
                    } catch (IllegalStateException ignored) {
                    }
                    if ("GET".equalsIgnoreCase(hr.getMethod())) {
                        hr.getSession(true);
                    }
                }
            }
            chain.doFilter(req, resp);
        }
    }
}
