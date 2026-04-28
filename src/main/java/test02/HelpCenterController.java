package test02;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;
import java.util.Locale;

@Controller
public class HelpCenterController {

    @GetMapping("/help-center")
    public String helpCenterPage(@RequestParam(name = "q", required = false) String q, Model model) {
        List<HelpArticle> allArticles = defaultArticles();
        String query = q == null ? "" : q.trim();
        String normalizedQuery = query.toLowerCase(Locale.ROOT);

        List<HelpArticle> filteredArticles = query.isBlank()
                ? allArticles
                : allArticles.stream()
                .filter(article -> matchesQuery(article, normalizedQuery))
                .toList();

        model.addAttribute("helpQuery", query);
        model.addAttribute("helpArticles", filteredArticles);
        model.addAttribute("helpHasResults", !filteredArticles.isEmpty());
        model.addAttribute("helpResultCount", filteredArticles.size());

        return "help-center";
    }

    private boolean matchesQuery(HelpArticle article, String normalizedQuery) {
        return article.title().toLowerCase(Locale.ROOT).contains(normalizedQuery)
                || article.description().toLowerCase(Locale.ROOT).contains(normalizedQuery);
    }

    private List<HelpArticle> defaultArticles() {
        return List.of(
                new HelpArticle("Account & Profile", "Manage account settings, profile details, and user preferences."),
                new HelpArticle("Billing & Payments", "View invoices, payment methods, and subscription details."),
                new HelpArticle("Security & Privacy", "Password best practices, login protection, and account safety."),
                new HelpArticle("Reports & Analytics", "Understand dashboard metrics and financial summaries."),
                new HelpArticle("Integrations", "Connect third-party tools and external services."),
                new HelpArticle("Mobile App", "Troubleshoot common issues on mobile devices.")
        );
    }

    private record HelpArticle(String title, String description) {
    }
}