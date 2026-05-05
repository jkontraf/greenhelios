package test02.service;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import test02.BookingPricing;
import test02.MoneyFormatting;
import test02.model.Expense;
import test02.model.Income;
import test02.model.Property;
import test02.repository.ExpenseRepository;
import test02.repository.IncomeRepository;
import test02.repository.PropertyRepository;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class ReportService {

    private static final Logger log = LoggerFactory.getLogger(ReportService.class);

    private static final Set<String> EXPENSE_CATEGORIES = Set.of(
            "Cleaning", "Maintenance", "Electricity", "Water", "Other");

    private final IncomeRepository incomeRepository;
    private final ExpenseRepository expenseRepository;
    private final PropertyRepository propertyRepository;

    public ReportService(IncomeRepository incomeRepository,
                         ExpenseRepository expenseRepository,
                         PropertyRepository propertyRepository) {
        this.incomeRepository = incomeRepository;
        this.expenseRepository = expenseRepository;
        this.propertyRepository = propertyRepository;
    }

    @Transactional(readOnly = true)
    public ReportSnapshot buildSnapshot(int days, Long userId) {
        return buildSnapshot(days, userId, null);
    }

    @Transactional(readOnly = true)
    public ReportSnapshot buildSnapshot(int days, Long userId, Long propertyId) {
        int safeDays = Math.max(1, days);
        LocalDate to = LocalDate.now();
        LocalDate from = to.minusDays(safeDays - 1L);
        return buildSnapshot(userId, from, to, true, propertyId);
    }

    @Transactional(readOnly = true)
    public ReportSnapshot buildDateRangeSnapshot(LocalDate from, LocalDate to, Long userId) {
        return buildDateRangeSnapshot(from, to, userId, null);
    }

    @Transactional(readOnly = true)
    public ReportSnapshot buildDateRangeSnapshot(LocalDate from, LocalDate to, Long userId, Long propertyId) {
        LocalDate today = LocalDate.now();
        /*
         * MVC passes null when the custom picker is submitted empty; collapsing to {@code safeFrom == safeTo == today}
         * made KPI totals look like “today only”. Fall back to the same inclusive 30-day window as Last 30.
         */
        if (from == null && to == null) {
            LocalDate fallbackTo = today;
            LocalDate fallbackFrom = today.minusDays(29);
            log.debug(
                    "report date-range request had no boundaries; defaulting user {} propertyFilter {} to last 30 [{} .. {}]",
                    userId,
                    propertyId,
                    fallbackFrom,
                    fallbackTo);
            return buildSnapshot(userId, fallbackFrom, fallbackTo, true, propertyId);
        }
        LocalDate safeTo = to == null ? today : to;
        LocalDate safeFrom = from == null ? safeTo.minusDays(29) : from;
        if (safeFrom.isAfter(safeTo)) {
            log.debug(
                    "report date-range inverted [{} .. {}]; clamping user {} propertyFilter {}",
                    safeFrom,
                    safeTo,
                    userId,
                    propertyId);
            safeFrom = safeTo;
        }
        return buildSnapshot(userId, safeFrom, safeTo, true, propertyId);
    }

    @Transactional(readOnly = true)
    public ReportSnapshot buildMonthlySnapshot(int month, Long userId) {
        return buildMonthlySnapshot(month, userId, null);
    }

    @Transactional(readOnly = true)
    public ReportSnapshot buildMonthlySnapshot(int month, Long userId, Long propertyId) {
        int safeMonth = Math.min(12, Math.max(1, month));
        YearMonth selectedMonth = YearMonth.of(LocalDate.now().getYear(), safeMonth);
        return buildSnapshot(userId, selectedMonth.atDay(1), selectedMonth.atEndOfMonth(), true, propertyId);
    }

    @Transactional(readOnly = true)
    public ReportSnapshot buildDashboardSnapshot(String period, int month, Long userId) {
        LocalDate today = LocalDate.now();
        String safePeriod = period == null ? "month" : period.toLowerCase(Locale.ROOT);
        LocalDate from;
        LocalDate to;

        switch (safePeriod) {
            case "quarter" -> {
                int currentQuarterStartMonth = ((today.getMonthValue() - 1) / 3) * 3 + 1;
                from = LocalDate.of(today.getYear(), currentQuarterStartMonth, 1);
                to = from.plusMonths(3).minusDays(1);
            }
            case "year" -> {
                from = LocalDate.of(today.getYear(), 1, 1);
                to = LocalDate.of(today.getYear(), 12, 31);
            }
            default -> {
                int safeMonth = Math.min(12, Math.max(1, month));
                YearMonth selectedMonth = YearMonth.of(today.getYear(), safeMonth);
                from = selectedMonth.atDay(1);
                to = selectedMonth.atEndOfMonth();
            }
        }

        return buildSnapshot(userId, from, to, true, null);
    }

    private ReportSnapshot buildSnapshot(Long userId, LocalDate from, LocalDate to, boolean filterTransactionsByRange) {
        return buildSnapshot(userId, from, to, filterTransactionsByRange, null);
    }

    private ReportSnapshot buildSnapshot(Long userId, LocalDate from, LocalDate to, boolean filterTransactionsByRange, Long propertyId) {

        List<Property> properties = propertyRepository.findByUserId(userId).stream()
                .sorted(Comparator.comparing(Property::getId))
                .toList();
        Optional<Property> selectedProperty = resolveSelectedProperty(properties, propertyId);

        List<Property> bookingScope = selectedProperty.<List<Property>>map(List::of).orElse(properties);

        List<Income> incomesInRange = incomeRepository.findByPropertyUserIdAndDateBetweenOrderByDateAscIdAsc(userId, from, to)
                .stream()
                .filter(income -> matchesSelectedProperty(income.getProperty(), selectedProperty))
                .toList();
        List<Expense> expensesInRange = expenseRepository.findByPropertyUserIdAndDateBetweenOrderByDateAscIdAsc(userId, from, to)
                .stream()
                .filter(expense -> matchesSelectedProperty(expense.getProperty(), selectedProperty))
                .toList();

        BigDecimal manualIncomeTotal = incomesInRange.stream()
                .filter(ReportService::countsTowardManualIncome)
                .map(Income::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal bookingIncomeTotal = sumBookingIncomeInRange(bookingScope, from, to);
        BigDecimal totalRevenue = manualIncomeTotal.add(bookingIncomeTotal);
        BigDecimal totalExpenses = expensesInRange.stream()
                .map(e -> e.getAmount() == null ? BigDecimal.ZERO : e.getAmount().abs())
                .map(MoneyFormatting::scaled)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal netProfit = totalRevenue.subtract(totalExpenses);

        if (log.isDebugEnabled()) {
            log.debug(
                    "report aggregates user={} propertyFilter={} [{} .. {}]: incomes={} expenses={} manualIncome={} bookingIncome={} totalRevenue={} totalExpenses={} netProfit={}",
                    userId,
                    propertyId,
                    from,
                    to,
                    incomesInRange.size(),
                    expensesInRange.size(),
                    manualIncomeTotal,
                    bookingIncomeTotal,
                    totalRevenue,
                    totalExpenses,
                    netProfit);
        }

        long totalProperties = selectedProperty.isPresent() ? 1 : properties.size();
        long occupiedCount = (selectedProperty.isPresent() ? selectedProperty.stream() : properties.stream())
                .filter(p -> "Occupied".equalsIgnoreCase(p.getStatus()))
                .count();
        BigDecimal occupancyRate = totalProperties == 0
                ? BigDecimal.ZERO
                : BigDecimal.valueOf(occupiedCount * 100.0 / totalProperties).setScale(1, RoundingMode.HALF_UP);

        List<TransactionRow> rows = filterTransactionsByRange
                ? mergeTransactionsInRange(incomesInRange, expensesInRange)
                : mergeTransactions(userId);
        List<TransactionRow> recentTransactions = rows;
        List<TransactionRow> reportExpenseTransactions = expensesInRange.stream()
                .map(this::toTransactionRow)
                .sorted(Comparator.comparing(TransactionRow::date).reversed())
                .toList();

        String paginationText = rows.size() + " transactions in range";

        Map<String, BigDecimal> expenseBreakdown = buildExpenseBreakdown(expensesInRange);
        List<DailyNetAmount> dailyFinancial = buildDailyFinancial(incomesInRange, expensesInRange, bookingScope, from, to);
        ExpenseChartData expenseChartData = buildExpenseChartData(expenseBreakdown);
        DailyChartData dailyChartData = buildDailyChartData(dailyFinancial);
        List<PropertyOption> propertyOptions = properties.stream()
                .map(property -> new PropertyOption(property.getId(), property.getTitle()))
                .toList();

        return new ReportSnapshot(
                from,
                to,
                totalRevenue,
                totalExpenses,
                netProfit,
                occupancyRate,
                recentTransactions,
                reportExpenseTransactions,
                rows.size(),
                paginationText,
                expenseBreakdown,
                dailyFinancial,
                expenseChartData,
                dailyChartData,
                propertyOptions,
                selectedProperty.map(Property::getId).orElse(null),
                selectedProperty.map(Property::getTitle).orElse("")
        );
    }

    @Transactional(readOnly = true)
    public DailyChartData buildMonthlyDailyChartData(Long userId, int month) {
        int safeMonth = Math.min(12, Math.max(1, month));
        YearMonth selectedMonth = YearMonth.of(LocalDate.now().getYear(), safeMonth);
        LocalDate from = selectedMonth.atDay(1);
        LocalDate to = selectedMonth.atEndOfMonth();

        Map<LocalDate, BigDecimal> incomeByDate = new LinkedHashMap<>();
        incomeRepository
                .findByPropertyUserIdAndDateBetweenOrderByDateAscIdAsc(userId, from, to)
                .forEach(income -> {
                    if (countsTowardManualIncome(income)) {
                        incomeByDate.merge(income.getDate(), income.getAmount(), BigDecimal::add);
                    }
                });

        List<Property> userProperties = propertyRepository.findByUserId(userId);
        accumulateBookingIncomeByCalendarDay(incomeByDate, userProperties, from, to);

        Map<LocalDate, BigDecimal> expenseByDate = expenseRepository
                .findByPropertyUserIdAndDateBetweenOrderByDateAscIdAsc(userId, from, to)
                .stream()
                .collect(Collectors.groupingBy(
                        Expense::getDate,
                        LinkedHashMap::new,
                        Collectors.reducing(BigDecimal.ZERO, Expense::getAmount, BigDecimal::add)
                ));

        List<DailyNetAmount> dailyFinancial = new ArrayList<>();
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("d", Locale.ENGLISH);
        for (LocalDate cursor = from; !cursor.isAfter(to); cursor = cursor.plusDays(1)) {
            BigDecimal dailyIncome = incomeByDate.getOrDefault(cursor, BigDecimal.ZERO);
            BigDecimal dailyExpense = expenseByDate.getOrDefault(cursor, BigDecimal.ZERO);
            dailyFinancial.add(new DailyNetAmount(formatter.format(cursor), dailyIncome.subtract(dailyExpense)));
        }

        return buildDailyChartData(dailyFinancial);
    }

    @Transactional
    public TransactionCreationResult createTransaction(TransactionForm form, Long userId) {
        Optional<Property> propertyOpt = propertyRepository.findByIdAndUserId(form.propertyId(), userId);
        if (propertyOpt.isEmpty()) {
            return TransactionCreationResult.failure("Property not found for current user");
        }

        Property property = propertyOpt.get();
        String normalizedType = normalizeTransactionType(form.type());

        if (!"INCOME".equals(normalizedType) && !"EXPENSE".equals(normalizedType)) {
            return TransactionCreationResult.failure("Unsupported transaction type");
        }

        BigDecimal amount = MoneyFormatting.scaled(form.amount());

        if ("INCOME".equals(normalizedType)) {
            Income income = new Income(
                    amount,
                    form.date(),
                    normalizedManualIncomeCategory(),
                    form.description(),
                    property
            );
            incomeRepository.save(income);
            return TransactionCreationResult.success("Income transaction saved");
        }

        Expense expense = new Expense(
                normalizeExpenseCategory(form.category()),
                amount,
                form.date(),
                form.description(),
                property
        );
        expenseRepository.save(expense);

        return TransactionCreationResult.success("Expense transaction saved");
    }

    /**
     * Removes a persisted manual expense that belongs to the given user ({@link Expense#getProperty()}
     * owner's id). Booking income lives on {@link Income} rows and occupancy math, not {@link Expense},
     * so this path never deletes calculated booking revenue.
     */
    @Transactional
    public boolean deleteManualExpenseOwnedBy(Long expenseId, Long userId) {
        if (expenseId == null || userId == null) {
            return false;
        }
        Optional<Expense> row = expenseRepository.findByIdAndProperty_User_Id(expenseId, userId);
        if (row.isEmpty()) {
            return false;
        }
        expenseRepository.delete(row.get());
        return true;
    }

    private Map<String, BigDecimal> buildExpenseBreakdown(Long userId, LocalDate from, LocalDate to) {
        List<Object[]> raw = expenseRepository.sumAmountByCategoryInRange(userId, from, to);
        Map<String, BigDecimal> totals = new LinkedHashMap<>();
        for (Object[] row : raw) {
            String key = normalizeExpenseCategory(row[0] == null ? null : String.valueOf(row[0]));
            BigDecimal value = row[1] == null ? BigDecimal.ZERO : (BigDecimal) row[1];
            totals.merge(key, value, BigDecimal::add);
        }
        return totals;
    }

    private Map<String, BigDecimal> buildExpenseBreakdown(List<Expense> expenses) {
        return expenses.stream()
                .collect(Collectors.groupingBy(
                        expense -> normalizeExpenseCategory(expense.getCategory()),
                        LinkedHashMap::new,
                        Collectors.mapping(
                                e -> e.getAmount() == null ? BigDecimal.ZERO : e.getAmount().abs(),
                                Collectors.reducing(BigDecimal.ZERO, BigDecimal::add))));
    }

    private List<DailyNetAmount> buildDailyFinancial(List<Income> incomes, List<Expense> expenses,
                                                     List<Property> bookingScope,
                                                     LocalDate from, LocalDate to) {
        List<DailyNetAmount> result = new ArrayList<>();
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("EEE", Locale.ENGLISH);
        for (LocalDate cursor = from; !cursor.isAfter(to); cursor = cursor.plusDays(1)) {
            LocalDate currentDate = cursor;
            BigDecimal dailyManualIncome = incomes.stream()
                    .filter(i -> currentDate.equals(i.getDate()))
                    .filter(ReportService::countsTowardManualIncome)
                    .map(Income::getAmount)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            BigDecimal dailyBookingIncome = bookingIncomeForCalendarDay(bookingScope, currentDate);
            BigDecimal dailyIncome = dailyManualIncome.add(dailyBookingIncome);
            BigDecimal dailyExpense = expenses.stream()
                    .filter(e -> currentDate.equals(e.getDate()))
                    .map(e -> e.getAmount() == null ? BigDecimal.ZERO : e.getAmount().abs())
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            result.add(new DailyNetAmount(formatter.format(currentDate), dailyIncome.subtract(dailyExpense)));
        }
        return result;
    }

    /**
     * Portion of booking revenue (daily rate × overlapping booked days) for occupied listings in {@code scope},
     * intersected with the inclusive report window {@code [reportFrom, reportTo]}.
     */
    private BigDecimal sumBookingIncomeInRange(List<Property> scope, LocalDate reportFrom, LocalDate reportTo) {
        BigDecimal sum = BigDecimal.ZERO;
        for (Property p : scope) {
            sum = sum.add(bookingIncomeSliceForReportRange(p, reportFrom, reportTo));
        }
        return sum.setScale(2, RoundingMode.HALF_UP);
    }

    private BigDecimal bookingIncomeSliceForReportRange(Property p, LocalDate reportFrom, LocalDate reportTo) {
        if (!p.isOccupied() || !p.isBookingDateRangeComplete() || !p.isDailyRatePositive()) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        LocalDate bookedLastInclusive = p.getDateTo().minusDays(1);
        if (bookedLastInclusive.isBefore(p.getDateFrom())) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        LocalDate sliceStart = p.getDateFrom().isAfter(reportFrom) ? p.getDateFrom() : reportFrom;
        LocalDate sliceEnd = bookedLastInclusive.isBefore(reportTo) ? bookedLastInclusive : reportTo;
        if (sliceStart.isAfter(sliceEnd)) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        return BookingPricing.calculateBookingTotal(p.getRevenue(), sliceStart, sliceEnd.plusDays(1));
    }

    private BigDecimal bookingIncomeForCalendarDay(List<Property> scope, LocalDate day) {
        BigDecimal sum = BigDecimal.ZERO;
        for (Property p : scope) {
            if (!p.isOccupied() || !p.isBookingDateRangeComplete() || !p.isDailyRatePositive()) {
                continue;
            }
            LocalDate bookedLastInclusive = p.getDateTo().minusDays(1);
            if (bookedLastInclusive.isBefore(p.getDateFrom())) {
                continue;
            }
            if (day.isBefore(p.getDateFrom()) || day.isAfter(bookedLastInclusive)) {
                continue;
            }
            sum = sum.add(p.getRevenue());
        }
        return sum.setScale(2, RoundingMode.HALF_UP);
    }

    private void accumulateBookingIncomeByCalendarDay(Map<LocalDate, BigDecimal> incomeByDate,
                                                      List<Property> scope,
                                                      LocalDate from,
                                                      LocalDate to) {
        for (LocalDate d = from; !d.isAfter(to); d = d.plusDays(1)) {
            BigDecimal bump = bookingIncomeForCalendarDay(scope, d);
            if (bump.signum() != 0) {
                incomeByDate.merge(d, bump, BigDecimal::add);
            }
        }
    }

    /** Manual income transactions are tracked as Other; booking revenue comes from Occupied listings only. */
    private static String normalizedManualIncomeCategory() {
        return "Other";
    }

    /** Legacy rows may still carry category Booking; exclude them from aggregates to avoid doubling with computed booking revenue. */
    private static boolean countsTowardManualIncome(Income income) {
        String cat = income.getCategory();
        return cat == null || cat.isBlank() || "Other".equalsIgnoreCase(cat.trim());
    }

    private String normalizeExpenseCategory(String category) {
        if (category == null || category.isBlank()) {
            return "Other";
        }
        String trimmed = category.trim();
        for (String allowed : EXPENSE_CATEGORIES) {
            if (allowed.equalsIgnoreCase(trimmed)) {
                return allowed;
            }
        }
        return "Other";
    }

    private ExpenseChartData buildExpenseChartData(Map<String, BigDecimal> expenseBreakdown) {
        List<String> labels = new ArrayList<>();
        List<BigDecimal> values = new ArrayList<>();
        expenseBreakdown.forEach((key, value) -> {
            labels.add(key);
            values.add(value == null ? BigDecimal.ZERO : value);
        });
        return new ExpenseChartData(labels, values);
    }

    private DailyChartData buildDailyChartData(List<DailyNetAmount> dailyFinancial) {
        List<String> labels = new ArrayList<>();
        List<BigDecimal> values = new ArrayList<>();
        for (DailyNetAmount point : dailyFinancial) {
            labels.add(point.label());
            values.add(point.amount() == null ? BigDecimal.ZERO : point.amount());
        }
        return new DailyChartData(labels, values);
    }

    private List<TransactionRow> mergeTransactions(Long userId) {
        List<TransactionRow> rows = new ArrayList<>();

        incomeRepository.findTop50ByPropertyUserIdOrderByDateDescIdDesc(userId)
                .forEach(income -> rows.add(toTransactionRow(income)));

        expenseRepository.findTop50ByPropertyUserIdOrderByDateDescIdDesc(userId)
                .forEach(expense -> rows.add(toTransactionRow(expense)));

        rows.sort(Comparator.comparing(TransactionRow::date).reversed());
        return rows;
    }

    private List<TransactionRow> mergeTransactionsInRange(Long userId, LocalDate from, LocalDate to) {
        List<TransactionRow> rows = new ArrayList<>();

        incomeRepository.findByPropertyUserIdAndDateBetweenOrderByDateAscIdAsc(userId, from, to)
                .forEach(income -> rows.add(toTransactionRow(income)));

        expenseRepository.findByPropertyUserIdAndDateBetweenOrderByDateAscIdAsc(userId, from, to)
                .forEach(expense -> rows.add(toTransactionRow(expense)));

        rows.sort(Comparator.comparing(TransactionRow::date).reversed());
        return rows;
    }

    private List<TransactionRow> mergeTransactionsInRange(List<Income> incomes, List<Expense> expenses) {
        List<TransactionRow> rows = new ArrayList<>();
        incomes.forEach(income -> rows.add(toTransactionRow(income)));
        expenses.forEach(expense -> rows.add(toTransactionRow(expense)));
        rows.sort(Comparator.comparing(TransactionRow::date).reversed());
        return rows;
    }

    Optional<Property> resolveSelectedProperty(List<Property> properties, Long propertyId) {
        if (properties.isEmpty() || propertyId == null) {
            return Optional.empty();
        }
        return properties.stream()
                .filter(property -> property.getId().equals(propertyId))
                .findFirst();
    }

    private boolean matchesSelectedProperty(Property property, Optional<Property> selectedProperty) {
        return selectedProperty.isEmpty()
                || (property != null && property.getId() != null && property.getId().equals(selectedProperty.get().getId()));
    }

    private String normalizeTransactionType(String type) {
        if (type == null || type.isBlank()) {
            return "";
        }
        return type.trim().toUpperCase(Locale.ROOT);
    }

    private TransactionRow toTransactionRow(Income income) {
        String cat = income.getCategory();
        String category = cat == null || cat.isBlank() ? "Other" : cat.trim();
        return new TransactionRow(
                income.getDate(),
                descriptionOrDefault(income.getDescription(), "Income"),
                income.getProperty().getTitle(),
                "INCOME",
                income.getAmount(),
                "Completed",
                category,
                null
        );
    }

    private TransactionRow toTransactionRow(Expense expense) {
        return new TransactionRow(
                expense.getDate(),
                descriptionOrDefault(expense.getDescription(), "Expense"),
                expense.getProperty().getTitle(),
                "EXPENSE",
                expense.getAmount(),
                "Paid",
                normalizeExpenseCategory(expense.getCategory()),
                expense.getId()
        );
    }

    private String descriptionOrDefault(String description, String defaultValue) {
        return description == null || description.isBlank() ? defaultValue : description;
    }

    public record ReportSnapshot(
            LocalDate fromDate,
            LocalDate toDate,
            BigDecimal totalRevenue,
            BigDecimal totalExpenses,
            BigDecimal netProfit,
            BigDecimal occupancyRate,
            List<TransactionRow> recentTransactions,
            List<TransactionRow> reportExpenseTransactions,
            int totalTransactions,
            String paginationText,
            Map<String, BigDecimal> expenseBreakdown,
            List<DailyNetAmount> dailyFinancial,
            ExpenseChartData expenseChartData,
            DailyChartData dailyChartData,
            List<PropertyOption> propertyOptions,
            Long selectedPropertyId,
            String selectedPropertyTitle
    ) {
    }

    public record ExpenseChartData(List<String> labels, List<BigDecimal> values) {
    }

    public record DailyChartData(List<String> labels, List<BigDecimal> values) {
    }

    public record PropertyOption(Long id, String title) {
    }

    public record DailyNetAmount(String label, BigDecimal amount) {
    }

    public record TransactionRow(
            LocalDate date,
            String description,
            String propertyTitle,
            String type,
            BigDecimal amount,
            String status,
            /** Expense canonical category ({@code Cleaning}, …); income rows use persisted income category. */
            String category,
            /** Populated only for expense rows originating from {@link Expense}; {@code null} for income merges. */
            Long expenseId
    ) {
    }

    public record TransactionCreationResult(boolean success, String message) {
        public static TransactionCreationResult success(String message) {
            return new TransactionCreationResult(true, message);
        }

        public static TransactionCreationResult failure(String message) {
            return new TransactionCreationResult(false, message);
        }
    }

    public record TransactionForm(
            @NotBlank(message = "Transaction type is required")
            @Pattern(regexp = "(?i)INCOME|EXPENSE", message = "Transaction type must be INCOME or EXPENSE")
            String type,
            @NotNull(message = "Property is required")
            Long propertyId,
            String category,
            @NotNull(message = "Date is required")
            LocalDate date,
            @NotNull(message = "Amount is required")
            @DecimalMin(value = "0.01", message = "Amount must be greater than zero")
            BigDecimal amount,
            String description
    ) {
    }
}
