package test02;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import test02.dto.MonthOption;
import test02.model.User;
import test02.service.CurrentUserService;
import test02.service.ReportService;

import java.math.BigDecimal;
import java.math.RoundingMode;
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

    public DashboardController(ReportService reportService, CurrentUserService currentUserService) {
        this.reportService = reportService;
        this.currentUserService = currentUserService;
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
        List<ReportService.TransactionRow> recent = snapshot.recentTransactions() == null ? List.of() : snapshot.recentTransactions();

        model.addAttribute("dashboardTotalIncome", formatMoney(snapshot.totalRevenue()));
        model.addAttribute("dashboardTotalExpenses", formatMoney(snapshot.totalExpenses()));
        model.addAttribute("dashboardNetBalance", formatMoney(snapshot.netProfit()));
        model.addAttribute("dashboardTransactionCount", snapshot.totalTransactions());
        model.addAttribute("dashboardRecentTransactions", recent);
        model.addAttribute("dashboardHasTransactions", !recent.isEmpty());
        model.addAttribute("dashboardRangeLabel", periodLabel(selectedPeriod));
        model.addAttribute("dashboardExpenseChartData", snapshot.expenseChartData());
        model.addAttribute("dashboardDailyChartData", snapshot.dailyChartData());
        model.addAttribute("dashboardSelectedPeriod", selectedPeriod);
        model.addAttribute("dashboardSelectedMonth", selectedMonth);
        model.addAttribute("dashboardSelectedMonthName", monthName(selectedMonth));
        model.addAttribute("dashboardMonthOptions", monthOptions());

        return "dashboard";
    }

    private String formatMoney(BigDecimal value) {
        BigDecimal safe = value == null ? BigDecimal.ZERO : value;
        return "$" + safe.setScale(2, RoundingMode.HALF_UP);
    }

    private String resolveSelectedPeriod(String period) {
        if ("quarter".equalsIgnoreCase(period) || "year".equalsIgnoreCase(period)) {
            return period.toLowerCase(Locale.ROOT);
        }
        return "month";
    }

    private String periodLabel(String period) {
        return switch (period) {
            case "quarter" -> "Current quarter";
            case "year" -> "Current year";
            default -> "Selected month";
        };
    }

    private int resolveSelectedMonth(Integer month) {
        if (month == null || month < 1 || month > 12) {
            return LocalDate.now().getMonthValue();
        }
        return month;
    }

    private List<MonthOption> monthOptions() {
        return IntStream.rangeClosed(1, 12)
                .mapToObj(month -> new MonthOption(month, monthName(month)))
                .toList();
    }

    private String monthName(int month) {
        return Month.of(month).getDisplayName(TextStyle.FULL, Locale.ENGLISH);
    }
}