package test02;

import org.springframework.core.env.Environment;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class LoginController {

    private final Environment environment;

    public LoginController(Environment environment) {
        this.environment = environment;
    }

    @GetMapping("/login")
    public String loginPage(Authentication authentication, Model model) {
        if (authentication != null
                && authentication.isAuthenticated()
                && !(authentication instanceof AnonymousAuthenticationToken)) {
            return "redirect:/dashboard";
        }
        // Demo shortcut + “OR” divider match whenever admin creds are configured (dev or prod).
        // Local default profile is dev; Railway uses prod with APP_ADMIN_* — same template, same UI.
        String demoUser = environment.getProperty("app.security.admin.username", "");
        if (demoUser != null && !demoUser.isBlank()) {
            model.addAttribute("loginDemoUsername", demoUser);
            model.addAttribute("loginDemoPassword", environment.getProperty("app.security.admin.password", ""));
        }
        return "login";
    }
}
