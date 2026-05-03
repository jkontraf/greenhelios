package test02;

import jakarta.validation.Valid;
import org.springframework.context.MessageSource;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.web.util.UriComponentsBuilder;
import test02.dto.MonthOption;
import test02.dto.NotificationType;
import test02.dto.ReportsExpenseDeleteResponse;
import test02.dto.ReportsExpenseDeleteResponse.ExpenseLegendRow;
import test02.model.User;
import test02.service.CurrentUserService;
import test02.service.NotificationService;
import test02.service.ReportService;

import java.security.Principal;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.Month;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.IntStream;

@Controller
public class ReportsController {

    private static final Set<String> REPORT_EXPENSE_CATEGORIES = Set.of(
            "Cleaning", "Maintenance", "Electricity", "Water", "Other");

    private final ReportService reportService;
    private final CurrentUserService currentUserService;
    private final NotificationService notificationService;
    private final MessageSource messageSource;
    private final MoneyFormatting moneyFormatting;

    public ReportsController(ReportService reportService,
                             CurrentUserService currentUserService,
                             NotificationService notificationService,
                             MessageSource messageSource,
                             MoneyFormatting moneyFormatting) {
        this.reportService = reportService;
        this.currentUserService = currentUserService;
        this.notificationService = notificationService;
        this.messageSource = messageSource;
        this.moneyFormatting = moneyFormatting;
    }

    @GetMapping("/reports")
    public String reportsPage(@RequestParam(required = false) Integer month,
                              @RequestParam(defaultValue = "last30") String range,
                              @RequestParam(required = false) String txQuery,
                              @RequestParam(required = false) String txCategory,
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
        String selectedTxProperty = defaultValue(txProperty);
        String selectedTxQuery = defaultValue(txQuery);
        String selectedTxCategory = defaultValue(txCategory);
        List<ReportService.TransactionRow> expenseRows = filterReportExpenses(
                snapshot.reportExpenseTransactions(),
                selectedTxQuery,
                selectedTxCategory,
                selectedTxProperty
        );
        Locale locale = LocaleContextHolder.getLocale();
        String paginationText = expenseRows.isEmpty()
                ? messageSource.getMessage("reports.pagination.expenses.none", null, locale)
                : messageSource.getMessage("reports.pagination.expenses.text", new Object[]{expenseRows.size()}, locale);

        model.addAttribute("reportsSnapshot", snapshot);
        model.addAttribute("reportsTransactions", expenseRows);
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
        model.addAttribute("reportsTxCategory", selectedTxCategory);
        model.addAttribute("reportsTxProperty", selectedTxProperty);
        model.addAttribute("reportsTxFiltersOpen", hasTransactionFilters(selectedTxQuery, selectedTxCategory, selectedTxProperty));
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
            String returnTxCategory,
            String returnTxProperty
    ) {
        String ra = normalizeReturnRange(returnRange);
        UriComponentsBuilder b = UriComponentsBuilder.fromPath("/reports").queryParam("range", ra);
        if ("month".equals(ra) && returnMonth != null && returnMonth >= 1 && returnMonth <= 12) {
            b.queryParam("month", returnMonth);
        }
        if ("custom".equals(ra)) {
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
        if (returnTxCategory != null && !returnTxCategory.isBlank()) {
            b.queryParam("txCategory", returnTxCategory);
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

    private static String canonicalExpenseCategory(String raw) {
        if (raw == null || raw.isBlank()) {
            return "Other";
        }
        String trimmed = raw.trim();
        for (String allowed : REPORT_EXPENSE_CATEGORIES) {
            if (allowed.equalsIgnoreCase(trimmed)) {
                return allowed;
            }
        }
        return "Other";
    }

    private List<ReportService.TransactionRow> filterReportExpenses(List<ReportService.TransactionRow> expenseRowsOnly,
                                                                     String query,
                                                                     String expenseCategoryFilter,
                                                                     String property) {
        var stream = expenseRowsOnly.stream();
        if (!expenseCategoryFilter.isBlank()) {
            String needle = canonicalExpenseCategory(expenseCategoryFilter);
            stream = stream.filter(t -> canonicalExpenseCategory(t.category()).equals(needle));
        }
        if (!property.isBlank()) {
            stream = stream.filter(transaction -> transaction.propertyTitle().equalsIgnoreCase(property));
        }
        if (!query.isBlank()) {
            String normalizedQuery = query.toLowerCase(Locale.ROOT);
            stream = stream.filter(transaction ->
                    contains(transaction.description(), normalizedQuery)
                            || contains(transaction.category(), normalizedQuery)
                            || contains(transaction.propertyTitle(), normalizedQuery)
                            || contains(transaction.status(), normalizedQuery)
                            || contains(String.valueOf(transaction.amount()), normalizedQuery)
            );
        }

        return stream.toList();
    }

    private boolean hasTransactionFilters(String query, String categoryFilter, String property) {
        return !query.isBlank() || !categoryFilter.isBlank() || !property.isBlank();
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
                                    @RequestParam(required = false) String returnTxCategory,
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
                returnTxCategory,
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

    @PostMapping(value = "/reports/expenses/delete", consumes = MediaType.APPLICATION_FORM_URLENCODED_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    @ResponseBody
    public ResponseEntity<ReportsExpenseDeleteResponse> deleteExpense(
            @RequestParam Long expenseId,
            @RequestParam(defaultValue = "last30") String range,
            @RequestParam(required = false) Integer month,
            @RequestParam(required = false) Long propertyId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestParam(required = false) String txQuery,
            @RequestParam(required = false) String txCategory,
            @RequestParam(required = false) String txProperty,
            Principal principal) {
        Locale locale = LocaleContextHolder.getLocale();
        User user = currentUserService.resolveAuthenticatedUser(principal);
        if (!reportService.deleteManualExpenseOwnedBy(expenseId, user.getId())) {
            return ResponseEntity.badRequest().body(
                    ReportsExpenseDeleteResponse.failure(
                            messageSource.getMessage("reports.delete.error", null, locale)
                    ));
        }

        ReportService.ReportSnapshot snap = buildSnapshotForRange(
                resolveRange(range),
                resolveSelectedMonth(month),
                fromDate,
                toDate,
                user.getId(),
                propertyId
        );

        ReportsExpenseDeleteResponse body = buildExpenseDeleteRefreshPayload(snap, txQuery, txCategory, txProperty, locale);
        return ResponseEntity.ok(body);
    }

    private ReportsExpenseDeleteResponse buildExpenseDeleteRefreshPayload(
            ReportService.ReportSnapshot snap,
            String txQueryRaw,
            String txCategoryRaw,
            String txPropertyRaw,
            Locale locale) {
        List<ReportService.TransactionRow> rows = filterReportExpenses(
                snap.reportExpenseTransactions(),
                defaultValue(txQueryRaw),
                defaultValue(txCategoryRaw),
                defaultValue(txPropertyRaw));
        String paginationText = rows.isEmpty()
                ? messageSource.getMessage("reports.pagination.expenses.none", null, locale)
                : messageSource.getMessage("reports.pagination.expenses.text", new Object[]{rows.size()}, locale);

        Map<String, BigDecimal> bd = snap.expenseBreakdown();
        List<ExpenseLegendRow> legend = new ArrayList<>();
        boolean empty = bd == null || bd.isEmpty();
        if (!empty) {
            bd.forEach((key, amt) ->
                    legend.add(new ExpenseLegendRow(localizedExpenseCategory(key, locale), moneyFormatting.formatEur(amt))));
        }

        ReportService.ExpenseChartData ec = snap.expenseChartData();
        ReportService.DailyChartData dc = snap.dailyChartData();
        List<String> expenseLabels = ec != null ? ec.labels() : List.of();
        List<BigDecimal> expenseValues = ec != null ? ec.values() : List.of();
        List<String> dailyLabels = dc != null ? dc.labels() : List.of();
        List<BigDecimal> dailyVals = dc != null ? dc.values() : List.of();

        return new ReportsExpenseDeleteResponse(
                true,
                messageSource.getMessage("reports.delete.success", null, locale),
                moneyFormatting.formatEur(snap.totalRevenue()),
                moneyFormatting.formatEur(snap.totalExpenses()),
                snap.occupancyRate() != null ? snap.occupancyRate() + "%" : "0.0%",
                paginationText,
                expenseLabels,
                expenseValues,
                dailyLabels,
                dailyVals,
                legend,
                empty
        );
    }

    private String localizedExpenseCategory(String canonicalKey, Locale locale) {
        return messageSource.getMessage(
                "reports.modal." + canonicalKey.toLowerCase(Locale.ROOT),
                null,
                locale);
    }

    private ReportService.TransactionForm defaultTransactionForm() {
        return new ReportService.TransactionForm(
                "EXPENSE",
                null,
                "",
                null,
                null,
                ""
        );
    }
}
