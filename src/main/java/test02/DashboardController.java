package test02;

import org.springframework.context.MessageSource;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import test02.dto.MonthOption;
import test02.model.User;
import test02.service.CurrentUserService;
import test02.service.ReportService;

import java.security.Principal;
import java.time.LocalDate;
import java.time.Month;
import java.time.format.TextStyle;
import java.util.List;
import java.util.Locale;
import java.util.stream.IntStream;

@Controller
public class DashboardController {
    private final ReportService reportService;
    private final CurrentUserService currentUserService;
    private final MessageSource messageSource;
    private final MoneyFormatting moneyFormatting;

    public DashboardController(ReportService reportService,
                               CurrentUserService currentUserService,
                               MessageSource messageSource,
                               MoneyFormatting moneyFormatting) {
        this.reportService = reportService;
        this.currentUserService = currentUserService;
        this.messageSource = messageSource;
        this.moneyFormatting = moneyFormatting;
    }

    @GetMapping("/dashboard")
    public String dashboardPage(@RequestParam(defaultValue = "30") int days,
                                @RequestParam(defaultValue = "month") String period,
                                @RequestParam(required = false) Integer month,
                                Model model,
                                Principal principal) {
        User user = currentUserService.resolveAuthenticatedUser(principal);
        String selectedPeriod = resolveSelectedPeriod(period);
        int selectedMonth = resolveSelectedMonth(month);
        ReportService.ReportSnapshot snapshot = reportService.buildDashboardSnapshot(selectedPeriod, selectedMonth, user.getId());
        List<ReportService.TransactionRow> recent = snapshot.recentTransactions() == null
                ? List.of()
                : snapshot.recentTransactions().stream().limit(5).toList();

        Locale locale = LocaleContextHolder.getLocale();

        model.addAttribute("dashboardTotalIncome", moneyFormatting.formatEur(snapshot.totalRevenue()));
        model.addAttribute("dashboardTotalExpenses", moneyFormatting.formatEur(snapshot.totalExpenses()));
        model.addAttribute("dashboardNetBalance", moneyFormatting.formatEur(snapshot.netProfit()));
        model.addAttribute("dashboardTransactionCount", snapshot.totalTransactions());
        model.addAttribute("dashboardRecentTransactions", recent);
        model.addAttribute("dashboardHasTransactions", !recent.isEmpty());
        model.addAttribute("dashboardRangeLabel", periodLabel(selectedPeriod, locale));
        model.addAttribute("dashboardExpenseChartData", snapshot.expenseChartData());
        model.addAttribute("dashboardDailyChartData", snapshot.dailyChartData());
        model.addAttribute("dashboardSelectedPeriod", selectedPeriod);
        model.addAttribute("dashboardSelectedMonth", selectedMonth);
        model.addAttribute("dashboardSelectedMonthName", monthName(selectedMonth, locale));
        model.addAttribute("dashboardMonthOptions", monthOptions(locale));

        return "dashboard";
    }

    private String resolveSelectedPeriod(String period) {
        if ("quarter".equalsIgnoreCase(period) || "year".equalsIgnoreCase(period)) {
            return period.toLowerCase(Locale.ROOT);
        }
        return "month";
    }

    private String periodLabel(String period, Locale locale) {
        String code = switch (period) {
            case "quarter" -> "dashboard.period.quarter";
            case "year" -> "dashboard.period.year";
            default -> "dashboard.period.month";
        };
        return messageSource.getMessage(code, null, locale);
    }

    private int resolveSelectedMonth(Integer month) {
        if (month == null || month < 1 || month > 12) {
            return LocalDate.now().getMonthValue();
        }
        return month;
    }

    private List<MonthOption> monthOptions(Locale locale) {
        return IntStream.rangeClosed(1, 12)
                .mapToObj(month -> new MonthOption(month, monthName(month, locale)))
                .toList();
    }

    private String monthName(int month, Locale locale) {
        return Month.of(month).getDisplayName(TextStyle.FULL, locale);
    }
}
