package test02;

import jakarta.validation.Valid;
import org.springframework.context.MessageSource;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.web.util.UriComponentsBuilder;
import test02.dto.MonthOption;
import test02.dto.NotificationType;
import test02.model.User;
import test02.service.CurrentUserService;
import test02.service.NotificationService;
import test02.service.ReportService;

import java.security.Principal;
import java.time.LocalDate;
import java.time.Month;
import java.time.format.TextStyle;
import java.util.List;
import java.util.Locale;
import java.util.stream.IntStream;

@Controller
public class ReportsController {
    private final ReportService reportService;
    private final CurrentUserService currentUserService;
    private final NotificationService notificationService;
    private final MessageSource messageSource;

    public ReportsController(ReportService reportService,
                             CurrentUserService currentUserService,
                             NotificationService notificationService,
                             MessageSource messageSource) {
        this.reportService = reportService;
        this.currentUserService = currentUserService;
        this.notificationService = notificationService;
        this.messageSource = messageSource;
    }

    @GetMapping("/reports")
    public String reportsPage(@RequestParam(required = false) Integer month,
                              @RequestParam(defaultValue = "last30") String range,
                              @RequestParam(required = false) String txQuery,
                              @RequestParam(required = false) String txType,
                              @RequestParam(required = false) String txStatus,
                              @RequestParam(required = false) String txProperty,
                              @RequestParam(required = false) Long propertyId,
                              @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
                              @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
                              Model model,
                              Principal principal) {
        User user = currentUserService.resolveAuthenticatedUser(principal);
        int selectedMonth = resolveSelectedMonth(month);
        String selectedRange = resolveRange(range);
        ReportService.ReportSnapshot snapshot = buildSnapshotForRange(selectedRange, selectedMonth, fromDate, toDate, user.getId(), propertyId);
        String selectedTxType = defaultValue(txType);
        String selectedTxStatus = defaultValue(txStatus);
        String selectedTxProperty = defaultValue(txProperty);
        String selectedTxQuery = defaultValue(txQuery);
        List<ReportService.TransactionRow> transactions = filterTransactions(
                snapshot.recentTransactions(),
                selectedTxQuery,
                selectedTxType,
                selectedTxStatus,
                selectedTxProperty
        );
        Locale locale = LocaleContextHolder.getLocale();
        String paginationText = transactions.isEmpty()
                ? messageSource.getMessage("reports.pagination.none", null, locale)
                : messageSource.getMessage("reports.pagination.text", new Object[]{transactions.size()}, locale);

        model.addAttribute("reportsSnapshot", snapshot);
        model.addAttribute("reportsTransactions", transactions);
        model.addAttribute("reportsExpenseBreakdown", snapshot.expenseBreakdown());
        model.addAttribute("reportsDailyFinancial", snapshot.dailyFinancial());
        model.addAttribute("reportsExpenseChartData", snapshot.expenseChartData());
        model.addAttribute("reportsDailyChartData", snapshot.dailyChartData());
        model.addAttribute("reportsPropertyOptions", snapshot.propertyOptions());
        model.addAttribute("reportsSelectedPropertyId", snapshot.selectedPropertyId());
        model.addAttribute("reportsSelectedPropertyTitle", snapshot.selectedPropertyTitle());
        model.addAttribute("reportsPaginationText", paginationText);
        model.addAttribute("reportsSelectedRange", selectedRange);
        model.addAttribute("reportsSelectedMonth", selectedMonth);
        model.addAttribute("reportsSelectedMonthName", monthName(selectedMonth, locale));
        model.addAttribute("reportsMonthOptions", monthOptions(locale));
        model.addAttribute("reportsFromDate", snapshot.fromDate());
        model.addAttribute("reportsToDate", snapshot.toDate());
        model.addAttribute("reportsDateFiltersOpen", "custom".equals(selectedRange));
        model.addAttribute("reportsTxQuery", selectedTxQuery);
        model.addAttribute("reportsTxType", selectedTxType);
        model.addAttribute("reportsTxStatus", selectedTxStatus);
        model.addAttribute("reportsTxProperty", selectedTxProperty);
        model.addAttribute("reportsTxFiltersOpen", hasTransactionFilters(selectedTxQuery, selectedTxType, selectedTxStatus, selectedTxProperty));
        if (!model.containsAttribute("transactionForm")) {
            model.addAttribute("transactionForm", defaultTransactionForm());
        }

        return "reports";
    }

    private String normalizeReturnRange(String raw) {
        if (raw == null || raw.isBlank()) {
            return "last30";
        }
        return switch (raw.toLowerCase(Locale.ROOT)) {
            case "month", "custom", "last30" -> raw.toLowerCase(Locale.ROOT);
            default -> "last30";
        };
    }

    /** Preserves Reports filters & date scope after POST redirect (flash does not replay GET query params). */
    private String buildReportsRedirectUrl(
            String returnRange,
            Integer returnMonth,
            LocalDate returnFromDate,
            LocalDate returnToDate,
            Long returnPropertyId,
            String returnTxQuery,
            String returnTxType,
            String returnTxStatus,
            String returnTxProperty
    ) {
        String range = normalizeReturnRange(returnRange);
        UriComponentsBuilder b = UriComponentsBuilder.fromPath("/reports").queryParam("range", range);
        if ("month".equals(range) && returnMonth != null && returnMonth >= 1 && returnMonth <= 12) {
            b.queryParam("month", returnMonth);
        }
        if ("custom".equals(range)) {
            if (returnFromDate != null) {
                b.queryParam("fromDate", returnFromDate);
            }
            if (returnToDate != null) {
                b.queryParam("toDate", returnToDate);
            }
        }
        if (returnPropertyId != null) {
            b.queryParam("propertyId", returnPropertyId);
        }
        if (returnTxQuery != null && !returnTxQuery.isBlank()) {
            b.queryParam("txQuery", returnTxQuery);
        }
        if (returnTxType != null && !returnTxType.isBlank()) {
            b.queryParam("txType", returnTxType);
        }
        if (returnTxStatus != null && !returnTxStatus.isBlank()) {
            b.queryParam("txStatus", returnTxStatus);
        }
        if (returnTxProperty != null && !returnTxProperty.isBlank()) {
            b.queryParam("txProperty", returnTxProperty);
        }
        return "redirect:" + b.build().toUriString();
    }

    private ReportService.ReportSnapshot buildSnapshotForRange(String range, int selectedMonth, LocalDate fromDate, LocalDate toDate, Long userId, Long propertyId) {
        return switch (range) {
            case "month" -> reportService.buildMonthlySnapshot(selectedMonth, userId, propertyId);
            case "custom" -> reportService.buildDateRangeSnapshot(fromDate, toDate, userId, propertyId);
            default -> reportService.buildSnapshot(30, userId, propertyId);
        };
    }

    private String resolveRange(String range) {
        if (range == null) {
            return "last30";
        }
        return switch (range.toLowerCase(Locale.ROOT)) {
            case "month", "custom" -> range.toLowerCase(Locale.ROOT);
            default -> "last30";
        };
    }

    private List<ReportService.TransactionRow> filterTransactions(List<ReportService.TransactionRow> transactions,
                                                                  String query,
                                                                  String type,
                                                                  String status,
                                                                  String property) {
        var filteredTransactions = transactions.stream();
        if (!type.isBlank()) {
            filteredTransactions = filteredTransactions.filter(transaction -> transaction.type().equalsIgnoreCase(type));
        }
        if (!status.isBlank()) {
            filteredTransactions = filteredTransactions.filter(transaction -> transaction.status().equalsIgnoreCase(status));
        }
        if (!property.isBlank()) {
            filteredTransactions = filteredTransactions.filter(transaction -> transaction.propertyTitle().equalsIgnoreCase(property));
        }
        if (!query.isBlank()) {
            String normalizedQuery = query.toLowerCase(Locale.ROOT);
            filteredTransactions = filteredTransactions.filter(transaction ->
                    contains(transaction.description(), normalizedQuery)
                            || contains(transaction.propertyTitle(), normalizedQuery)
                            || contains(transaction.type(), normalizedQuery)
                            || contains(transaction.status(), normalizedQuery)
                            || contains(String.valueOf(transaction.amount()), normalizedQuery)
            );
        }

        return filteredTransactions.toList();
    }

    private boolean hasTransactionFilters(String query, String type, String status, String property) {
        return !query.isBlank() || !type.isBlank() || !status.isBlank() || !property.isBlank();
    }

    private boolean contains(String value, String query) {
        return value != null && value.toLowerCase(Locale.ROOT).contains(query);
    }

    private String defaultValue(String value) {
        return value == null ? "" : value.trim();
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

    @PostMapping("/reports/transactions")
    public String createTransaction(@Valid @ModelAttribute("transactionForm") ReportService.TransactionForm form,
                                    BindingResult bindingResult,
                                    @RequestParam(required = false) String returnRange,
                                    @RequestParam(required = false) Integer returnMonth,
                                    @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate returnFromDate,
                                    @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate returnToDate,
                                    @RequestParam(required = false) Long returnPropertyId,
                                    @RequestParam(required = false) String returnTxQuery,
                                    @RequestParam(required = false) String returnTxType,
                                    @RequestParam(required = false) String returnTxStatus,
                                    @RequestParam(required = false) String returnTxProperty,
                                    RedirectAttributes redirectAttributes,
                                    Principal principal) {
        Locale locale = LocaleContextHolder.getLocale();
        User user = currentUserService.resolveAuthenticatedUser(principal);
        String redirect = buildReportsRedirectUrl(
                returnRange,
                returnMonth,
                returnFromDate,
                returnToDate,
                returnPropertyId,
                returnTxQuery,
                returnTxType,
                returnTxStatus,
                returnTxProperty
        );
        if (bindingResult.hasErrors()) {
            redirectAttributes.addFlashAttribute("org.springframework.validation.BindingResult.transactionForm", bindingResult);
            redirectAttributes.addFlashAttribute("transactionForm", form);
            redirectAttributes.addFlashAttribute(
                    "reportsTransactionError",
                    messageSource.getMessage("reports.flash.validationFailed", null, locale)
            );
            return redirect;
        }

        ReportService.TransactionCreationResult result = reportService.createTransaction(form, user.getId());
        if (!result.success()) {
            redirectAttributes.addFlashAttribute("transactionForm", form);
            redirectAttributes.addFlashAttribute(
                    "reportsTransactionError",
                    messageSource.getMessage("reports.flash.transactionFailed", null, locale)
            );
            return redirect;
        }
        String successMessage = messageSource.getMessage("reports.flash.transactionAdded", null, locale);
        notificationService.createNotification(
                user,
                "Transaction Added",
                successMessage,
                NotificationType.TRANSACTION_ADDED
        );

        redirectAttributes.addFlashAttribute("reportsTransactionSuccess", successMessage);
        return redirect;
    }

    private ReportService.TransactionForm defaultTransactionForm() {
        return new ReportService.TransactionForm(
                "INCOME",
                null,
                "Other",
                null,
                null,
                ""
        );
    }
}