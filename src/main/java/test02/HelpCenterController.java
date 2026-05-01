package test02;

import org.springframework.context.MessageSource;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;
import java.util.Locale;
import java.util.stream.IntStream;

@Controller
public class HelpCenterController {

    private final MessageSource messageSource;

    public HelpCenterController(MessageSource messageSource) {
        this.messageSource = messageSource;
    }

    @GetMapping("/help-center")
    public String helpCenterPage(@RequestParam(name = "q", required = false) String q, Model model) {
        Locale locale = LocaleContextHolder.getLocale();
        List<HelpArticle> allArticles = localizedArticles(locale);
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

    private List<HelpArticle> localizedArticles(Locale locale) {
        return IntStream.rangeClosed(1, 6).mapToObj(i -> new HelpArticle(
                messageSource.getMessage("help.article." + i + ".title", null, locale),
                messageSource.getMessage("help.article." + i + ".desc", null, locale)
        )).toList();
    }

    private boolean matchesQuery(HelpArticle article, String normalizedQuery) {
        return article.title().toLowerCase(Locale.ROOT).contains(normalizedQuery)
                || article.description().toLowerCase(Locale.ROOT).contains(normalizedQuery);
    }

    public record HelpArticle(String title, String description) {
    }
}
