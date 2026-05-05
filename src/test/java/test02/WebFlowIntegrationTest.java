package test02;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import test02.model.Notification;
import test02.model.Property;
import test02.model.Expense;
import test02.model.User;
import test02.repository.ExpenseRepository;
import test02.repository.IncomeRepository;
import test02.repository.NotificationRepository;
import test02.repository.PropertyRepository;
import test02.repository.UserProfilePhotoRepository;
import test02.repository.UserRepository;
import test02.service.ProfilePhotoService;
import test02.service.ReportService;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.List;
import java.util.Objects;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@SpringBootTest
@AutoConfigureMockMvc
class WebFlowIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private PropertyRepository propertyRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private IncomeRepository incomeRepository;

    @Autowired
    private ExpenseRepository expenseRepository;

    @Autowired
    private NotificationRepository notificationRepository;

    @Autowired
    private ReportService reportService;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private UserProfilePhotoRepository userProfilePhotoRepository;

    @BeforeEach
    void cleanState() {
        notificationRepository.deleteAll();
        incomeRepository.deleteAll();
        expenseRepository.deleteAll();
        propertyRepository.deleteAll();
        userRepository.deleteAll();
    }

    @Test
    void unauthenticatedDashboardRedirectsToLogin() throws Exception {
        mockMvc.perform(get("/dashboard"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("**/login"));
    }

    @Test
    void loginPageLoadsForAnonymous() throws Exception {
        mockMvc.perform(get("/login"))
                .andExpect(status().isOk())
                .andExpect(view().name("login"))
                .andExpect(content().string(containsString("/forgot-password")));
    }

    @Test
    void forgotPasswordPageLoadsForAnonymousWithDemoMessage() throws Exception {
        mockMvc.perform(get("/forgot-password"))
                .andExpect(status().isOk())
                .andExpect(view().name("forgot-password"))
                .andExpect(content().string(containsString("Password reset is not available in demo mode")));
    }

    @Test
    @WithMockUser
    void authenticatedUserRedirectedAwayFromForgotPassword() throws Exception {
        mockMvc.perform(get("/forgot-password"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/dashboard"));
    }

    /** Smoke: theme-boot defaults to dark unless localStorage gh-theme is explicitly 'light'. */
    @Test
    void loginPageThemeBootPrefersDarkUnlessLightPersisted() throws Exception {
        mockMvc.perform(get("/login"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("if (t === 'light')")))
                .andExpect(content().string(containsString("root.setAttribute('data-theme', 'dark')")))
                .andExpect(content().string(containsString("root.setAttribute('data-bs-theme', 'dark')")))
                .andExpect(content().string(containsString("/theme-toggle.js")));
    }

    @Test
    @WithMockUser
    void authenticatedUserRedirectedAwayFromLoginPage() throws Exception {
        mockMvc.perform(get("/login"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/dashboard"));
    }

    @Test
    void persistedAdminCanLoginUsingFormFlow() throws Exception {
        userRepository.save(new User("admin@greenhelios.local", passwordEncoder.encode("dev-admin-change-me"), "ADMIN", true));

        mockMvc.perform(formLogin("/login")
                        .user("username", "admin@greenhelios.local")
                        .password("password", "dev-admin-change-me"))
                .andExpect(authenticated().withUsername("admin@greenhelios.local"));
    }

    @Test
    @WithMockUser(username = "admin@greenhelios.com", roles = {"ADMIN"})
    void reportsPageRendersForAuthenticatedUser() throws Exception {
        userRepository.save(new User("admin@greenhelios.com", passwordEncoder.encode("x"), "ADMIN", true));
        mockMvc.perform(get("/reports"))
                .andExpect(status().isOk())
                .andExpect(view().name("reports"))
                .andExpect(model().attributeExists("reportsSnapshot"))
                .andExpect(model().attributeExists("recentExpenses"))
                .andExpect(model().attributeExists("reportsExpenseChartData"))
                .andExpect(model().attributeExists("reportsDailyChartData"))
                .andExpect(model().attributeExists("transactionForm"));
    }

    @Test
    @WithMockUser(username = "admin@greenhelios.com", roles = {"ADMIN"})
    void postReportsTransactionSucceedsWithValidInput() throws Exception {
        User user = userRepository.save(new User("admin@greenhelios.com", passwordEncoder.encode("x"), "ADMIN", true));
        Property property = new Property(
                null, "Integration Property", "Athens", "Residential",
                "80 sqm", "Occupied", new BigDecimal("1000"), "A", 2, 1, 2, "property-card__image--one", user
        );
        property = propertyRepository.save(property);

        mockMvc.perform(post("/reports/transactions")
                        .with(csrf())
                        .param("type", "INCOME")
                        .param("propertyId", property.getId().toString())
                        .param("category", "Booking")
                        .param("date", "2026-04-23")
                        .param("amount", "250.00")
                        .param("description", "Integration income"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/reports?range=month&month=" + LocalDate.now().getMonthValue()));

        assertThat(incomeRepository.findAll()).hasSize(1);
        assertThat(incomeRepository.findAll().getFirst().getCategory()).isEqualTo("Other");
        assertThat(notificationRepository.findTop50ByUserIdOrderByCreatedAtDescIdDesc(user.getId()))
                .anyMatch(notification -> "Transaction Added".equals(notification.getTitle()));
    }

    @Test
    @WithMockUser(username = "admin@greenhelios.com", roles = {"ADMIN"})
    void postReportsExpense_parsesCurrencyAndThousands() throws Exception {
        User user = userRepository.save(new User("admin@greenhelios.com", passwordEncoder.encode("x"), "ADMIN", true));
        Property property = propertyRepository.save(new Property(
                null, "Expense Parse Apt", "Athens", "Residential",
                "80 sqm", "Occupied", new BigDecimal("1000"), "A", 2, 1, 2, "property-card__image--one", user
        ));
        LocalDate today = LocalDate.now();

        mockMvc.perform(post("/reports/transactions")
                        .with(csrf())
                        .param("type", "EXPENSE")
                        .param("propertyId", property.getId().toString())
                        .param("category", "Cleaning")
                        .param("date", today.toString())
                        .param("amount", "€1.234,56")
                        .param("description", "EU formatted expense"))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attributeExists("reportsTransactionSuccess"));

        assertThat(expenseRepository.findAll()).hasSize(1);
        assertThat(expenseRepository.findAll().getFirst().getAmount()).isEqualByComparingTo(new BigDecimal("1234.56"));
        assertThat(expenseRepository.findAll().getFirst().getCategory()).isEqualTo("Cleaning");
    }

    @Test
    @WithMockUser(username = "admin@greenhelios.com", roles = {"ADMIN"})
    void postReportsExpense_multipleSumToMonthlyDashboardSnapshot() throws Exception {
        User user = userRepository.save(new User("admin@greenhelios.com", passwordEncoder.encode("x"), "ADMIN", true));
        Property property = propertyRepository.save(new Property(
                null, "Totals Apt", "Athens", "Residential",
                "80 sqm", "Vacant", new BigDecimal("1000"), "A", 2, 1, 2, "property-card__image--one", user
        ));
        LocalDate d1 = LocalDate.now().withDayOfMonth(5);
        LocalDate d2 = LocalDate.now().withDayOfMonth(10);

        mockMvc.perform(post("/reports/transactions")
                        .with(csrf())
                        .param("type", "EXPENSE")
                        .param("propertyId", property.getId().toString())
                        .param("category", "Cleaning")
                        .param("date", d1.toString())
                        .param("amount", "100.25")
                        .param("description", "Expense one"))
                .andExpect(status().is3xxRedirection());

        mockMvc.perform(post("/reports/transactions")
                        .with(csrf())
                        .param("type", "EXPENSE")
                        .param("propertyId", property.getId().toString())
                        .param("category", "Electricity")
                        .param("date", d2.toString())
                        .param("amount", "250,75")
                        .param("description", "Expense two"))
                .andExpect(status().is3xxRedirection());

        assertThat(expenseRepository.findAll()).hasSize(2);

        int monthValue = LocalDate.now().getMonthValue();
        var snapshot = reportService.buildDashboardSnapshot("month", monthValue, user.getId());
        assertThat(snapshot.totalExpenses()).isEqualByComparingTo(new BigDecimal("351.00"));

        mockMvc.perform(post("/reports/transactions")
                        .with(csrf())
                        .param("type", "INCOME")
                        .param("propertyId", property.getId().toString())
                        .param("category", "Other")
                        .param("date", d1.plusDays(1).toString())
                        .param("amount", "500.00")
                        .param("description", "Rent"))
                .andExpect(status().is3xxRedirection());

        snapshot = reportService.buildDashboardSnapshot("month", monthValue, user.getId());
        assertThat(snapshot.totalRevenue()).isEqualByComparingTo(new BigDecimal("500.00"));
        assertThat(snapshot.netProfit()).isEqualByComparingTo(new BigDecimal("149.00"));
    }

    @Test
    @WithMockUser(username = "reports-month-sum@test.local", roles = {"ADMIN"})
    void reportService_buildMonthlySnapshot_sumsMultipleExpenseDatesInCalendarMonth() {
        User user = userRepository.save(new User("reports-month-sum@test.local", passwordEncoder.encode("x"), "ADMIN", true));
        Property property = propertyRepository.save(new Property(
                null, "Month Sum Apt", "Athens", "Residential",
                "80 sqm", "Vacant", new BigDecimal("100"), "A", 2, 1, 2, "property-card__image--one", user));

        YearMonth ym = YearMonth.now();
        int len = ym.lengthOfMonth();
        expenseRepository.save(new Expense(
                "Cleaning", new BigDecimal("10"), ym.atDay(Math.min(3, len)), "e3", property));
        expenseRepository.save(new Expense(
                "Water", new BigDecimal("20"), ym.atDay(Math.min(14, len)), "e14", property));
        expenseRepository.save(new Expense(
                "Other", new BigDecimal("30"), ym.atDay(len), "eLast", property));

        ReportService.ReportSnapshot snapshot =
                reportService.buildMonthlySnapshot(ym.getMonthValue(), user.getId(), null);

        assertThat(snapshot.totalExpenses()).isEqualByComparingTo(new BigDecimal("60.00"));
    }

    @Test
    @WithMockUser(username = "reports-prop-filter@test.local", roles = {"ADMIN"})
    void reportService_propertyFilterTotalsOnlyMatchingExpenses() {
        User user = userRepository.save(new User("reports-prop-filter@test.local", passwordEncoder.encode("x"), "ADMIN", true));
        Property a = propertyRepository.save(new Property(
                null, "Only A", "Athens", "Residential",
                "80 sqm", "Vacant", new BigDecimal("100"), "A", 2, 1, 2, "property-card__image--one", user));
        Property b = propertyRepository.save(new Property(
                null, "Only B", "Athens", "Residential",
                "90 sqm", "Vacant", new BigDecimal("200"), "A", 2, 1, 2, "property-card__image--one", user));
        YearMonth ym = YearMonth.now();
        int day = Math.min(10, ym.lengthOfMonth());
        LocalDate d = ym.atDay(day);

        expenseRepository.save(new Expense("Cleaning", new BigDecimal("5"), d, "on A", a));
        expenseRepository.save(new Expense("Cleaning", new BigDecimal("7"), d, "on B", b));

        ReportService.ReportSnapshot forA =
                reportService.buildMonthlySnapshot(ym.getMonthValue(), user.getId(), a.getId());
        assertThat(forA.totalExpenses()).isEqualByComparingTo(new BigDecimal("5.00"));

        ReportService.ReportSnapshot all =
                reportService.buildMonthlySnapshot(ym.getMonthValue(), user.getId(), null);
        assertThat(all.totalExpenses()).isEqualByComparingTo(new BigDecimal("12.00"));
    }

    @Test
    @WithMockUser(username = "reports-custom-fallback@test.local", roles = {"ADMIN"})
    void getReports_customRangeWithoutDates_usesThirtyDayWindowInModelSnapshot() throws Exception {
        userRepository.save(new User("reports-custom-fallback@test.local", passwordEncoder.encode("x"), "ADMIN", true));

        ReportService.ReportSnapshot snapshot = (ReportService.ReportSnapshot)
                mockMvc.perform(get("/reports").param("range", "custom"))
                        .andExpect(status().isOk())
                        .andExpect(view().name("reports"))
                        .andReturn()
                        .getModelAndView()
                        .getModel()
                        .get("reportsSnapshot");

        assertThat(snapshot).isNotNull();
        assertThat(snapshot.toDate()).isEqualTo(LocalDate.now());
        assertThat(snapshot.fromDate()).isEqualTo(LocalDate.now().minusDays(29));
    }

    @Test
    @WithMockUser(username = "reports-recent-three@test.local", roles = {"ADMIN"})
    void getReports_monthListsAllExpensesInRecentTableModel() throws Exception {
        User user = userRepository.save(new User("reports-recent-three@test.local", passwordEncoder.encode("x"), "ADMIN", true));
        Property property = propertyRepository.save(new Property(
                null, "Three Row Apt", "Athens", "Residential",
                "80 sqm", "Vacant", new BigDecimal("100"), "A", 2, 1, 2, "property-card__image--one", user));
        LocalDate d1 = LocalDate.of(2026, 5, 5);
        LocalDate d2 = LocalDate.of(2026, 5, 15);
        LocalDate d3 = LocalDate.of(2026, 5, 25);
        expenseRepository.save(new Expense("Cleaning", new BigDecimal("10"), d1, "first", property));
        expenseRepository.save(new Expense("Water", new BigDecimal("20"), d2, "second", property));
        expenseRepository.save(new Expense("Other", new BigDecimal("30"), d3, "third", property));

        @SuppressWarnings("unchecked")
        List<ReportService.TransactionRow> rows = (List<ReportService.TransactionRow>) Objects.requireNonNull(
                Objects.requireNonNull(
                                mockMvc.perform(get("/reports").param("range", "month").param("month", "5"))
                                        .andExpect(status().isOk())
                                        .andExpect(view().name("reports"))
                                        .andReturn()
                                        .getModelAndView())
                        .getModel()
                        .get("recentExpenses"));

        assertThat(rows).hasSize(3);
    }

    @Test
    @WithMockUser(username = "reports-recent-props@test.local", roles = {"ADMIN"})
    void getReports_monthAllPropertiesVsScopedProperty_recentTableModelMatchesFilter() throws Exception {
        User user = userRepository.save(new User("reports-recent-props@test.local", passwordEncoder.encode("x"), "ADMIN", true));
        Property a = propertyRepository.save(new Property(
                null, "Prop A Table", "Athens", "Residential",
                "80 sqm", "Vacant", new BigDecimal("100"), "A", 2, 1, 2, "property-card__image--one", user));
        Property b = propertyRepository.save(new Property(
                null, "Prop B Table", "Athens", "Residential",
                "90 sqm", "Vacant", new BigDecimal("200"), "A", 2, 1, 2, "property-card__image--one", user));
        LocalDate d = LocalDate.of(2026, 5, 12);
        expenseRepository.save(new Expense("Cleaning", new BigDecimal("1"), d, "onlyA", a));
        expenseRepository.save(new Expense("Cleaning", new BigDecimal("2"), d, "onlyB", b));

        @SuppressWarnings("unchecked")
        List<ReportService.TransactionRow> allRows = (List<ReportService.TransactionRow>) Objects.requireNonNull(
                Objects.requireNonNull(
                                mockMvc.perform(get("/reports").param("range", "month").param("month", "5"))
                                        .andExpect(status().isOk())
                                        .andReturn()
                                        .getModelAndView())
                        .getModel()
                        .get("recentExpenses"));
        assertThat(allRows).hasSize(2);

        @SuppressWarnings("unchecked")
        List<ReportService.TransactionRow> forA = (List<ReportService.TransactionRow>) Objects.requireNonNull(
                Objects.requireNonNull(
                                mockMvc.perform(get("/reports")
                                                .param("range", "month")
                                                .param("month", "5")
                                                .param("propertyId", a.getId().toString()))
                                        .andExpect(status().isOk())
                                        .andReturn()
                                        .getModelAndView())
                        .getModel()
                        .get("recentExpenses"));
        assertThat(forA).hasSize(1);
        assertThat(forA.getFirst().propertyTitle()).isEqualTo("Prop A Table");
    }

    @Test
    @WithMockUser(username = "reports-custom-table@test.local", roles = {"ADMIN"})
    void getReports_customRangeWithoutDates_excludesExpenseOutsideLast30WhileExplicitBoundsIncludeIt() throws Exception {
        User user = userRepository.save(new User("reports-custom-table@test.local", passwordEncoder.encode("x"), "ADMIN", true));
        Property property = propertyRepository.save(new Property(
                null, "Custom Window Apt", "Athens", "Residential",
                "80 sqm", "Vacant", new BigDecimal("100"), "A", 2, 1, 2, "property-card__image--one", user));
        LocalDate oldDay = LocalDate.now().minusDays(40);
        expenseRepository.save(new Expense("Cleaning", new BigDecimal("15"), oldDay, "ledger note", property));

        @SuppressWarnings("unchecked")
        List<ReportService.TransactionRow> withBounds = (List<ReportService.TransactionRow>) Objects.requireNonNull(
                Objects.requireNonNull(
                                mockMvc.perform(get("/reports")
                                                .param("range", "custom")
                                                .param("fromDate", oldDay.toString())
                                                .param("toDate", oldDay.toString()))
                                        .andExpect(status().isOk())
                                        .andReturn()
                                        .getModelAndView())
                        .getModel()
                        .get("recentExpenses"));
        assertThat(withBounds).hasSize(1);

        @SuppressWarnings("unchecked")
        List<ReportService.TransactionRow> missingBounds = (List<ReportService.TransactionRow>) Objects.requireNonNull(
                Objects.requireNonNull(
                                mockMvc.perform(get("/reports")
                                                .param("range", "custom")
                                                .param("txQuery", "ledger"))
                                        .andExpect(status().isOk())
                                        .andReturn()
                                        .getModelAndView())
                        .getModel()
                        .get("recentExpenses"));
        assertThat(missingBounds).isEmpty();

        @SuppressWarnings("unchecked")
        List<ReportService.TransactionRow> searchWithBounds = (List<ReportService.TransactionRow>) Objects.requireNonNull(
                Objects.requireNonNull(
                                mockMvc.perform(get("/reports")
                                                .param("range", "custom")
                                                .param("fromDate", oldDay.toString())
                                                .param("toDate", oldDay.toString())
                                                .param("txQuery", "ledger"))
                                        .andExpect(status().isOk())
                                        .andReturn()
                                        .getModelAndView())
                        .getModel()
                        .get("recentExpenses"));
        assertThat(searchWithBounds).hasSize(1);
    }

    @Test
    @WithMockUser(username = "reports-paged@test.local", roles = {"ADMIN"})
    void getReports_page2_slicesElevenExpensesToOneRow() throws Exception {
        User user = userRepository.save(new User("reports-paged@test.local", passwordEncoder.encode("x"), "ADMIN", true));
        Property property = propertyRepository.save(new Property(
                null, "Paging Villa", "Athens", "Residential",
                "80 sqm", "Vacant", new BigDecimal("100"), "A", 2, 1, 2, "property-card__image--one", user));
        YearMonth ym = YearMonth.now();
        int len = ym.lengthOfMonth();
        for (int i = 0; i < 11; i++) {
            int day = Math.min(Math.max(1, 1 + i), len);
            expenseRepository.save(new Expense("Cleaning", BigDecimal.ONE, ym.atDay(day), "paged-" + i, property));
        }
        int mv = ym.getMonthValue();
        var mvResult = mockMvc.perform(get("/reports")
                        .param("range", "month")
                        .param("month", String.valueOf(mv))
                        .param("page", "2"))
                .andExpect(status().isOk())
                .andExpect(view().name("reports"))
                .andExpect(model().attribute("reportsExpensePage", 2))
                .andExpect(model().attribute("reportsExpenseTotalFiltered", 11L))
                .andExpect(model().attribute("reportsExpenseShowPagination", true))
                .andReturn()
                .getModelAndView();
        @SuppressWarnings("unchecked")
        List<ReportService.TransactionRow> page2Rows = (List<ReportService.TransactionRow>) Objects.requireNonNull(
                Objects.requireNonNull(mvResult).getModel().get("recentExpenses"));
        assertThat(page2Rows).hasSize(1);
    }

    @Test
    @WithMockUser(username = "reports-dash-parity@test.local", roles = {"ADMIN"})
    void getReports_defaultMonth_threeExpensesMatchDashboard_deleteOneLeavesTwoInTableModel() throws Exception {
        User user = userRepository.save(new User("reports-dash-parity@test.local", passwordEncoder.encode("x"), "ADMIN", true));
        Property property = propertyRepository.save(new Property(
                null, "Dashboard Parity Villa", "Athens", "Residential",
                "80 sqm", "Vacant", new BigDecimal("100"), "A", 2, 1, 2, "property-card__image--one", user));
        YearMonth ym = YearMonth.now();
        int len = ym.lengthOfMonth();
        Expense keep1 = expenseRepository.save(new Expense(
                "Cleaning", new BigDecimal("11"), ym.atDay(Math.min(5, len)), "parity-one", property));
        Expense removable = expenseRepository.save(new Expense(
                "Water", new BigDecimal("22"), ym.atDay(Math.min(15, len)), "parity-two", property));
        Expense keep3 = expenseRepository.save(new Expense(
                "Other", new BigDecimal("33"), ym.atDay(len), "parity-three", property));

        int monthValue = ym.getMonthValue();
        assertThat(reportService.buildDashboardSnapshot("month", monthValue, user.getId()).reportExpenseTransactions())
                .hasSize(3);

        @SuppressWarnings("unchecked")
        List<ReportService.TransactionRow> rowsBefore = (List<ReportService.TransactionRow>) Objects.requireNonNull(
                Objects.requireNonNull(
                                mockMvc.perform(get("/reports"))
                                        .andExpect(status().isOk())
                                        .andExpect(view().name("reports"))
                                        .andReturn()
                                        .getModelAndView())
                        .getModel()
                        .get("recentExpenses"));
        assertThat(rowsBefore).hasSize(3);

        mockMvc.perform(post("/reports/transactions/{id}/delete", removable.getId())
                        .with(csrf())
                        .param("returnRange", "month")
                        .param("returnMonth", String.valueOf(monthValue)))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/reports?range=month&month=" + monthValue));

        @SuppressWarnings("unchecked")
        List<ReportService.TransactionRow> rowsAfter = (List<ReportService.TransactionRow>) Objects.requireNonNull(
                Objects.requireNonNull(
                                mockMvc.perform(get("/reports").param("range", "month").param("month", String.valueOf(monthValue)))
                                        .andExpect(status().isOk())
                                        .andReturn()
                                        .getModelAndView())
                        .getModel()
                        .get("recentExpenses"));
        assertThat(rowsAfter).hasSize(2);
        assertThat(expenseRepository.findAllById(List.of(keep1.getId(), keep3.getId()))).hasSize(2);

        ReportService.ReportSnapshot dashAfter =
                reportService.buildDashboardSnapshot("month", monthValue, user.getId());
        assertThat(dashAfter.reportExpenseTransactions()).hasSize(2);
        assertThat(dashAfter.totalExpenses()).isEqualByComparingTo(new BigDecimal("44.00"));
    }

    @Test
    @WithMockUser(username = "admin@greenhelios.com", roles = {"ADMIN"})
    void deleteReportExpense_removesExpenseForOwner() throws Exception {
        User user = userRepository.save(new User("admin@greenhelios.com", passwordEncoder.encode("x"), "ADMIN", true));
        Property property = new Property(
                null, "Delete Expense Apt", "Athens", "Residential",
                "80 sqm", "Occupied", new BigDecimal("1000"), "A", 2, 1, 2, "property-card__image--one", user
        );
        property = propertyRepository.save(property);
        Expense expense = expenseRepository.save(
                new Expense("Cleaning", new BigDecimal("40.50"), LocalDate.of(2026, 5, 1), "supply", property));

        mockMvc.perform(post("/reports/transactions/{id}/delete", expense.getId())
                        .with(csrf())
                        .param("returnRange", "last30"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/reports?range=last30"))
                .andExpect(flash().attributeExists("reportsTransactionSuccess"));

        assertThat(expenseRepository.findAll()).isEmpty();
    }

    @Test
    @WithMockUser(username = "admin@greenhelios.com", roles = {"ADMIN"})
    void deleteReportExpense_unknownExpenseRedirectsWithFlashError() throws Exception {
        userRepository.save(new User("admin@greenhelios.com", passwordEncoder.encode("x"), "ADMIN", true));

        mockMvc.perform(post("/reports/transactions/{id}/delete", 999999999L)
                        .with(csrf())
                        .param("returnRange", "last30"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/reports?range=last30"))
                .andExpect(flash().attributeExists("reportsTransactionError"));
    }

    @Test
    @WithMockUser(username = "admin@greenhelios.com", roles = {"ADMIN"})
    void postReportsTransactionRejectsInvalidType() throws Exception {
        User user = userRepository.save(new User("admin@greenhelios.com", passwordEncoder.encode("x"), "ADMIN", true));
        Property property = propertyRepository.save(new Property(
                null, "Invalid Type Property", "Athens", "Residential",
                "90 sqm", "Occupied", new BigDecimal("1000"), "A", 2, 1, 2, "property-card__image--one", user
        ));

        mockMvc.perform(post("/reports/transactions")
                        .with(csrf())
                        .param("type", "HACK")
                        .param("propertyId", property.getId().toString())
                        .param("category", "Booking")
                        .param("date", "2026-04-23")
                        .param("amount", "250.00")
                        .param("description", "Invalid type"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/reports?range=month&month=" + LocalDate.now().getMonthValue()));

        assertThat(incomeRepository.findAll()).isEmpty();
        assertThat(expenseRepository.findAll()).isEmpty();
    }

    @Test
    @WithMockUser(username = "admin@greenhelios.com", roles = {"ADMIN"})
    void dashboardRendersWithExpectedModelData() throws Exception {
        userRepository.save(new User("admin@greenhelios.com", passwordEncoder.encode("x"), "ADMIN", true));
        mockMvc.perform(get("/dashboard"))
                .andExpect(status().isOk())
                .andExpect(view().name("dashboard"))
                .andExpect(model().attributeExists("dashboardTotalIncome"))
                .andExpect(model().attributeExists("dashboardTotalExpenses"))
                .andExpect(model().attributeExists("dashboardNetBalance"))
                .andExpect(model().attributeExists("dashboardTransactionCount"))
                .andExpect(model().attributeExists("dashboardRecentTransactions"))
                .andExpect(model().attributeExists("dashboardExpenseChartData"))
                .andExpect(model().attributeExists("dashboardDailyChartData"));
    }

    @Test
    @WithMockUser(username = "bell-smoke@test.local", roles = {"ADMIN"})
    void dashboardIncludesNotificationBellInTopBar() throws Exception {
        userRepository.save(new User("bell-smoke@test.local", passwordEncoder.encode("x"), "ADMIN", true));
        mockMvc.perform(get("/dashboard"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("notificationBell")));
    }

    @Test
    @WithMockUser(username = "markread@test.local", roles = {"ADMIN"})
    void notificationMarkReadEndpointMarksRowsSeen() throws Exception {
        User u = userRepository.save(new User("markread@test.local", passwordEncoder.encode("x"), "ADMIN", true));
        notificationRepository.save(new Notification(
                u,
                "Hello",
                "Body text",
                "notification-item__icon--green",
                "✓",
                LocalDateTime.now()));

        assertThat(notificationRepository.countByUserIdAndSeenIsFalse(u.getId())).isEqualTo(1L);

        mockMvc.perform(post("/notifications/mark-read")
                        .with(csrf()))
                .andExpect(status().isNoContent());

        assertThat(notificationRepository.countByUserIdAndSeenIsFalse(u.getId())).isZero();
        assertThat(notificationRepository.findTop50ByUserIdOrderByCreatedAtDescIdDesc(u.getId()).getFirst().isSeen())
                .isTrue();
    }

    @Test
    @WithMockUser(username = "admin@greenhelios.com", roles = {"ADMIN"})
    void propertiesFlowSmokeCoverage() throws Exception {
        User user = userRepository.save(new User("admin@greenhelios.com", passwordEncoder.encode("x"), "ADMIN", true));
        mockMvc.perform(get("/properties"))
                .andExpect(status().isOk())
                .andExpect(view().name("properties"))
                .andExpect(model().attributeExists("properties"));

        mockMvc.perform(post("/properties/add")
                        .with(csrf())
                        .param("title", "Smoke Property")
                        .param("location", "Thessaloniki")
                        .param("category", "Residential")
                        .param("area", "70 sqm")
                        .param("status", "Occupied")
                        .param("revenue", "900")
                        .param("energyClass", "A")
                        .param("bedrooms", "2")
                        .param("bathrooms", "1")
                        .param("occupants", "2"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/properties"));

        List<Property> all = propertyRepository.findAll();
        assertThat(all).hasSize(1);
        assertThat(notificationRepository.findTop50ByUserIdOrderByCreatedAtDescIdDesc(user.getId()))
                .anyMatch(notification -> "Property Created".equals(notification.getTitle()));
    }

    @Test
    @WithMockUser(username = "portfolio-rev@test.local", roles = {"ADMIN"})
    void propertiesPagePortfolioRevenueSumsBookingTotalsAcrossListings() throws Exception {
        User user = userRepository.save(new User("portfolio-rev@test.local", passwordEncoder.encode("x"), "ADMIN", true));
        Property a = new Property(
                null, "A", "Loc", "Residential", "80 sqm", "Occupied",
                new BigDecimal("70"), "A", 2, 1, 2, "property-card__image--one", user);
        a.setDateFrom(LocalDate.of(2026, 5, 12));
        a.setDateTo(LocalDate.of(2026, 5, 16));
        propertyRepository.save(a);

        Property b = new Property(
                null, "B", "Loc", "Residential", "80 sqm", "Occupied",
                new BigDecimal("50"), "A", 2, 1, 2, "property-card__image--one", user);
        b.setDateFrom(LocalDate.of(2026, 6, 1));
        b.setDateTo(LocalDate.of(2026, 6, 3));
        propertyRepository.save(b);

        mockMvc.perform(get("/properties"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("€380.00")));
    }

    @Test
    @WithMockUser(username = "maint-excl-portfolio@test.local", roles = {"ADMIN"})
    void propertiesPagePortfolioBookingTotalIgnoresMaintenanceListings() throws Exception {
        User user = userRepository.save(new User("maint-excl-portfolio@test.local", passwordEncoder.encode("x"), "ADMIN", true));
        Property a = new Property(
                null, "Booking A", "Loc", "Residential", "80 sqm", "Occupied",
                new BigDecimal("70"), "A", 2, 1, 2, "property-card__image--one", user);
        a.setDateFrom(LocalDate.of(2026, 5, 12));
        a.setDateTo(LocalDate.of(2026, 5, 16));
        propertyRepository.save(a);

        Property maint = new Property(
                null, "Under Maint", "Loc", "Residential", "90 sqm", "Maintenance",
                new BigDecimal("500"), "A", 2, 1, 8, "property-card__image--one", user);
        maint.setDateFrom(LocalDate.of(2026, 1, 1));
        maint.setDateTo(LocalDate.of(2026, 1, 20));
        propertyRepository.save(maint);

        mockMvc.perform(get("/properties"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("€280.00")))
                .andExpect(content().string(not(containsString("€9980"))));
    }

    @Test
    @WithMockUser(username = "vacant-excl-portfolio@test.local", roles = {"ADMIN"})
    void propertiesPagePortfolioBookingTotalIgnoresVacantListingsEvenWithDates() throws Exception {
        User user = userRepository.save(new User("vacant-excl-portfolio@test.local", passwordEncoder.encode("x"), "ADMIN", true));
        Property occ = new Property(
                null, "Let Unit", "Loc", "Residential", "80 sqm", "Occupied",
                new BigDecimal("70"), "A", 2, 1, 2, "property-card__image--one", user);
        occ.setDateFrom(LocalDate.of(2026, 5, 12));
        occ.setDateTo(LocalDate.of(2026, 5, 16));
        propertyRepository.save(occ);

        Property vac = new Property(
                null, "Empty Unit", "Loc", "Residential", "90 sqm", "Vacant",
                new BigDecimal("500"), "A", 2, 1, 0, "property-card__image--one", user);
        vac.setDateFrom(LocalDate.of(2026, 1, 1));
        vac.setDateTo(LocalDate.of(2026, 1, 20));
        propertyRepository.save(vac);

        mockMvc.perform(get("/properties"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("€280.00")))
                .andExpect(content().string(not(containsString("€9,500"))));
    }

    @Test
    @WithMockUser(username = "del-prop-json@test.local", roles = {"ADMIN"})
    void propertiesDeleteWithJsonAcceptReturnsSuccessFlag() throws Exception {
        User user = userRepository.save(new User("del-prop-json@test.local", passwordEncoder.encode("x"), "ADMIN", true));
        Property property = propertyRepository.save(new Property(
                null, "Marked For Delete", "Athens", "Residential",
                "80 sqm", "Occupied", new BigDecimal("70"), "A", 2, 1, 2,
                "property-card__image--one", user
        ));

        mockMvc.perform(post("/properties/delete/" + property.getId())
                        .with(csrf())
                        .header("Accept", MediaType.APPLICATION_JSON_VALUE)
                        .param("page", "0"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.portfolioRevenueFormatted").value("€0.00"));

        assertThat(propertyRepository.findById(property.getId())).isEmpty();
    }

    @Test
    void propertyDetailsFragmentRequiresAuthentication() throws Exception {
        mockMvc.perform(get("/properties/details/1"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("**/login"));
    }

    @Test
    @WithMockUser(username = "detail-owner@test.local", roles = {"ADMIN"})
    void propertyDetailsFragmentReturnsReadOnlySummaryForOwner() throws Exception {
        User user = userRepository.save(new User("detail-owner@test.local", passwordEncoder.encode("x"), "ADMIN", true));
        Property property = propertyRepository.save(new Property(
                null, "Detail Test Villa", "Athens St 1", "Residential",
                "80 sqm", "Vacant", new BigDecimal("70"), "A", 2, 1, 2, "property-card__image--one", user
        ));

        mockMvc.perform(get("/properties/details/" + property.getId()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Detail Test Villa")))
                .andExpect(content().string(containsString("property-detail-sheet")))
                .andExpect(content().string(containsString("This property is available.")))
                .andExpect(content().string(not(containsString("Booking total"))));
    }

    @Test
    @WithMockUser(username = "detail-maint@test.local", roles = {"ADMIN"})
    void propertyDetailsMaintenanceSkipsBookingAndOccupants() throws Exception {
        User user = userRepository.save(new User("detail-maint@test.local", passwordEncoder.encode("x"), "ADMIN", true));
        Property p = propertyRepository.save(new Property(
                null, "Maint Tower", "Athens", "Residential",
                "80 sqm", "Maintenance", new BigDecimal("100"), "A", 2, 1, 6, "property-card__image--one", user));
        p.setDateFrom(LocalDate.of(2026, 2, 1));
        p.setDateTo(LocalDate.of(2026, 2, 10));
        propertyRepository.save(p);

        mockMvc.perform(get("/properties/details/" + p.getId()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("This property is under maintenance.")))
                .andExpect(content().string(not(containsString("Booking total"))))
                .andExpect(content().string(not(containsString("Occupants"))));
    }

    @Test
    @WithMockUser(username = "detail-other@test.local", roles = {"ADMIN"})
    void propertyDetailsFragmentNotFoundWhenPropertyBelongsToAnotherUser() throws Exception {
        User owner = userRepository.save(new User("detail-real@test.local", passwordEncoder.encode("x"), "ADMIN", true));
        userRepository.save(new User("detail-other@test.local", passwordEncoder.encode("x"), "ADMIN", true));
        Property property = propertyRepository.save(new Property(
                null, "Secret Villa", "Patras", "Residential",
                "80 sqm", "Occupied", new BigDecimal("100"), "B", 2, 1, 2, "property-card__image--one", owner
        ));

        mockMvc.perform(get("/properties/details/" + property.getId()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("property-detail-sheet--empty")));
    }

    @Test
    @WithMockUser(username = "owner-a@test.local", roles = {"ADMIN"})
    void propertiesPageShowsOnlyAuthenticatedUsersProperties() throws Exception {
        User ownerA = userRepository.save(new User("owner-a@test.local", passwordEncoder.encode("x"), "ADMIN", true));
        User ownerB = userRepository.save(new User("owner-b@test.local", passwordEncoder.encode("x"), "ADMIN", true));

        propertyRepository.save(new Property(
                null, "Owner A Property", "Athens", "Residential",
                "80 sqm", "Occupied", new BigDecimal("1000"), "A", 2, 1, 2, "property-card__image--one", ownerA
        ));
        propertyRepository.save(new Property(
                null, "Owner B Property", "Patras", "Residential",
                "90 sqm", "Vacant", new BigDecimal("1200"), "B", 2, 1, 0, "property-card__image--one", ownerB
        ));

        mockMvc.perform(get("/properties"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("totalProperties", 1L));
    }

    @Test
    @WithMockUser(username = "owner-a@test.local", roles = {"ADMIN"})
    void reportsTransactionRejectsPropertyOwnedByDifferentUser() throws Exception {
        User ownerA = userRepository.save(new User("owner-a@test.local", passwordEncoder.encode("x"), "ADMIN", true));
        User ownerB = userRepository.save(new User("owner-b@test.local", passwordEncoder.encode("x"), "ADMIN", true));
        Property otherUsersProperty = propertyRepository.save(new Property(
                null, "Owner B Property", "Patras", "Residential",
                "90 sqm", "Occupied", new BigDecimal("1200"), "B", 2, 1, 2, "property-card__image--one", ownerB
        ));

        mockMvc.perform(post("/reports/transactions")
                        .with(csrf())
                        .param("type", "INCOME")
                        .param("propertyId", otherUsersProperty.getId().toString())
                        .param("category", "Booking")
                        .param("date", "2026-04-23")
                        .param("amount", "250.00")
                        .param("description", "Cross-owner income"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/reports?range=month&month=" + LocalDate.now().getMonthValue()));

        assertThat(incomeRepository.findAll()).isEmpty();
        assertThat(ownerA.getEmail()).isEqualTo("owner-a@test.local");
    }

    @Test
    @WithMockUser(username = "profile@test.local", roles = {"ADMIN"})
    void profilePageLoadsPersistedUserData() throws Exception {
        User user = new User("profile@test.local", passwordEncoder.encode("x"), "ADMIN", true);
        user.setFirstName("Maria");
        user.setLastName("Papadaki");
        user.setCurrency("EUR (€) - Euro");
        user.setLanguage("English (US)");
        user.setTimezone("UTC (Coordinated Universal Time)");
        user.setDateFormat("DD/MM/YYYY");
        userRepository.save(user);

        mockMvc.perform(get("/profile"))
                .andExpect(status().isOk())
                .andExpect(view().name("profile"))
                .andExpect(model().attributeExists("profileForm"))
                .andExpect(model().attribute("profileEmail", "profile@test.local"))
                .andExpect(model().attribute("profilePhotoMaxSidePx", ProfilePhotoService.MAX_SIDE_PX));
    }

    @Test
    @WithMockUser(username = "profile-update@test.local", roles = {"ADMIN"})
    void profileUpdatePersistsAndRedirects() throws Exception {
        User user = userRepository.save(new User("profile-update@test.local", passwordEncoder.encode("x"), "ADMIN", true));

        mockMvc.perform(post("/profile")
                        .with(csrf())
                        .param("firstName", "Elena")
                        .param("lastName", "Nikolaou")
                        .param("currency", "USD ($) - US Dollar")
                        .param("language", "English (US)")
                        .param("timezone", "Europe/Athens")
                        .param("dateFormat", "YYYY-MM-DD"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/profile"));

        User persisted = userRepository.findById(user.getId()).orElseThrow();
        assertThat(persisted.getFirstName()).isEqualTo("Elena");
        assertThat(persisted.getLastName()).isEqualTo("Nikolaou");
        assertThat(persisted.getCurrency()).isEqualTo("USD ($) - US Dollar");
        assertThat(persisted.getTimezone()).isEqualTo("Europe/Athens");
    }

    @Test
    @WithMockUser(username = "settings@test.local", roles = {"ADMIN"})
    void settingsPageLoadsPersistedValues() throws Exception {
        User user = new User("settings@test.local", passwordEncoder.encode("x"), "ADMIN", true);
        user.setLanguage("Greek (GR)");
        user.setEmailProductUpdates(true);
        user.setEmailSecurityAlerts(false);
        user.setEmailBillingReports(true);
        user.setEmailTaskReminders(false);
        user.setPushDirectMessages(true);
        user.setPushMentions(true);
        userRepository.save(user);

        mockMvc.perform(get("/settings"))
                .andExpect(status().isOk())
                .andExpect(view().name("settings"))
                .andExpect(model().attributeExists("settingsForm"));
    }

    @Test
    @WithMockUser(username = "settings-update@test.local", roles = {"ADMIN"})
    void settingsUpdatePersistsAndRedirects() throws Exception {
        User user = userRepository.save(new User("settings-update@test.local", passwordEncoder.encode("x"), "ADMIN", true));

        mockMvc.perform(post("/settings")
                        .with(csrf())
                        .param("language", "Greek (GR)")
                        .param("emailProductUpdates", "true")
                        .param("emailSecurityAlerts", "true")
                        .param("emailBillingReports", "false")
                        .param("emailTaskReminders", "true")
                        .param("pushDirectMessages", "false")
                        .param("pushMentions", "true"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/settings"));

        User persisted = userRepository.findById(user.getId()).orElseThrow();
        assertThat(persisted.getLanguage()).isEqualTo("Greek (GR)");
        assertThat(persisted.isEmailProductUpdates()).isTrue();
        assertThat(persisted.isEmailSecurityAlerts()).isTrue();
        assertThat(persisted.isEmailBillingReports()).isFalse();
        assertThat(persisted.isEmailTaskReminders()).isTrue();
        assertThat(persisted.isPushDirectMessages()).isFalse();
        assertThat(persisted.isPushMentions()).isTrue();
    }

    @Test
    @WithMockUser(username = "settings-invalid@test.local", roles = {"ADMIN"})
    void settingsUpdateValidationErrorRerendersSafely() throws Exception {
        userRepository.save(new User("settings-invalid@test.local", passwordEncoder.encode("x"), "ADMIN", true));

        mockMvc.perform(post("/settings")
                        .with(csrf())
                        .param("language", ""))
                .andExpect(status().isOk())
                .andExpect(view().name("settings"))
                .andExpect(model().attributeHasFieldErrors("settingsForm", "language"));
    }

    @Test
    @WithMockUser(username = "notifications@test.local", roles = {"ADMIN"})
    void notificationsPageLoadsPersistedUserScopedNotifications() throws Exception {
        User currentUser = userRepository.save(new User("notifications@test.local", passwordEncoder.encode("x"), "ADMIN", true));
        User otherUser = userRepository.save(new User("other-notifications@test.local", passwordEncoder.encode("x"), "ADMIN", true));

        notificationRepository.save(new Notification(
                currentUser,
                "Settings Updated",
                "Your account settings were saved successfully.",
                "notification-item__icon--green",
                "⚙",
                LocalDateTime.now()
        ));
        notificationRepository.save(new Notification(
                otherUser,
                "Other User Notification",
                "This should not be visible for current user.",
                "notification-item__icon--blue",
                "ℹ",
                LocalDateTime.now()
        ));

        mockMvc.perform(get("/notifications"))
                .andExpect(status().isOk())
                .andExpect(view().name("notifications"))
                .andExpect(model().attributeExists("notifications"))
                .andExpect(model().attribute("hasNotifications", true))
                .andExpect(model().attribute("notificationCount", 1));
    }

    @Test
    @WithMockUser(username = "notifications-empty@test.local", roles = {"ADMIN"})
    void notificationsPageHandlesEmptyState() throws Exception {
        User user = new User("notifications-empty@test.local", passwordEncoder.encode("x"), "ADMIN", true);
        user.setEmailProductUpdates(false);
        user.setEmailSecurityAlerts(false);
        user.setEmailBillingReports(false);
        user.setEmailTaskReminders(false);
        user.setPushDirectMessages(false);
        user.setPushMentions(false);
        userRepository.save(user);

        mockMvc.perform(get("/notifications"))
                .andExpect(status().isOk())
                .andExpect(view().name("notifications"))
                .andExpect(model().attribute("hasNotifications", false));
    }

    @Test
    @WithMockUser(username = "help@test.local", roles = {"ADMIN"})
    void helpCenterRendersWithDefaultKnowledgeTopics() throws Exception {
        mockMvc.perform(get("/help-center"))
                .andExpect(status().isOk())
                .andExpect(view().name("help-center"))
                .andExpect(model().attributeExists("helpArticles"))
                .andExpect(model().attribute("helpHasResults", true));
    }

    @Test
    @WithMockUser(username = "help-search@test.local", roles = {"ADMIN"})
    void helpCenterSearchNoResultsRendersSafeEmptyState() throws Exception {
        mockMvc.perform(get("/help-center").param("q", "zzzz-no-topic"))
                .andExpect(status().isOk())
                .andExpect(view().name("help-center"))
                .andExpect(model().attribute("helpHasResults", false))
                .andExpect(model().attribute("helpResultCount", 0));
    }

    @Test
    void registerPageLoadsForAnonymous() throws Exception {
        mockMvc.perform(get("/register"))
                .andExpect(status().isOk())
                .andExpect(view().name("register"));
    }

    @Test
    @WithMockUser
    void authenticatedUserRedirectedAwayFromRegisterPage() throws Exception {
        mockMvc.perform(get("/register"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/dashboard"));
    }

    @Test
    void registerCreatesUserWhoCanLogin() throws Exception {
        mockMvc.perform(post("/register")
                        .with(csrf())
                        .param("email", "newuser@test.local")
                        .param("password", "password12")
                        .param("confirmPassword", "password12"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"));

        assertThat(userRepository.findByEmailIgnoreCase("newuser@test.local")).isPresent();

        mockMvc.perform(formLogin("/login")
                        .user("username", "newuser@test.local")
                        .password("password", "password12"))
                .andExpect(authenticated().withUsername("newuser@test.local"));
    }

    @Test
    void registerDuplicateEmailFailsValidation() throws Exception {
        userRepository.save(new User("dup-reg@test.local", passwordEncoder.encode("x"), "USER", true));

        mockMvc.perform(post("/register")
                        .with(csrf())
                        .param("email", "dup-reg@test.local")
                        .param("password", "password12")
                        .param("confirmPassword", "password12"))
                .andExpect(status().isOk())
                .andExpect(view().name("register"));
    }

    @Test
    void registerPasswordMismatchFailsValidation() throws Exception {
        mockMvc.perform(post("/register")
                        .with(csrf())
                        .param("email", "mismatch@test.local")
                        .param("password", "password12")
                        .param("confirmPassword", "password99"))
                .andExpect(status().isOk())
                .andExpect(view().name("register"));
    }

    private static byte[] integrationPngBytes(int w, int h) throws IOException {
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        ImageIO.write(img, "png", baos);
        return baos.toByteArray();
    }

    @Test
    @WithMockUser(username = "profile-photo-dim@test.local", roles = {"ADMIN"})
    void profilePhotoRejectsDimensionsAboveMaximum() throws Exception {
        User u = userRepository.save(new User("profile-photo-dim@test.local", passwordEncoder.encode("x"), "ADMIN", true));
        byte[] tooBig = integrationPngBytes(401, 200);

        mockMvc.perform(multipart("/profile/photo")
                        .file(new MockMultipartFile("profilePhoto", "big.png", "image/png", tooBig))
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/profile"))
                .andExpect(flash().attributeExists("profileErrorMessage"));

        assertThat(userProfilePhotoRepository.findById(u.getId())).isEmpty();
    }

    @Test
    @WithMockUser(username = "profile-photo-ok@test.local", roles = {"ADMIN"})
    void profilePhotoAcceptsMaxDimensions() throws Exception {
        User user = userRepository.save(new User("profile-photo-ok@test.local", passwordEncoder.encode("x"), "ADMIN", true));
        byte[] ok = integrationPngBytes(400, 400);

        mockMvc.perform(multipart("/profile/photo")
                        .file(new MockMultipartFile("profilePhoto", "ok.png", "image/png", ok))
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/profile"))
                .andExpect(flash().attributeExists("profileSuccessMessage"));

        assertThat(userProfilePhotoRepository.findById(user.getId()))
                .isPresent()
                .hasValueSatisfying(row -> {
                    assertThat(row.getContentType()).isEqualTo("image/png");
                    assertThat(row.getData()).isEqualTo(ok);
                    assertThat(row.getFileName()).isEqualTo("ok.png");
                });

        mockMvc.perform(get("/profile/photo"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("image/png"))
                .andExpect(content().bytes(ok));

        mockMvc.perform(get("/users/{id}/profile-photo", user.getId()))
                .andExpect(status().isOk())
                .andExpect(content().contentType("image/png"))
                .andExpect(content().bytes(ok));
    }

    @Test
    @WithMockUser(username = "profile-photo-badbytes@test.local", roles = {"ADMIN"})
    void profilePhotoRejectsUnreadablePayload() throws Exception {
        User u = userRepository.save(new User("profile-photo-badbytes@test.local", passwordEncoder.encode("x"), "ADMIN", true));

        mockMvc.perform(multipart("/profile/photo")
                        .file(new MockMultipartFile("profilePhoto", "broken.jpg", "image/jpeg",
                                new byte[]{9, 9, 9, 9, 9, 9}))
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/profile"))
                .andExpect(flash().attributeExists("profileErrorMessage"));

        assertThat(userProfilePhotoRepository.findById(u.getId())).isEmpty();
    }

    @Test
    @WithMockUser(username = "profile-photo-cross@test.local", roles = {"ADMIN"})
    void profilePhotoServingForbiddenForOtherUserId() throws Exception {
        User self = userRepository.save(new User("profile-photo-cross@test.local", passwordEncoder.encode("x"), "ADMIN", true));
        User other = userRepository.save(new User("profile-photo-other@test.local", passwordEncoder.encode("x"), "ADMIN", true));
        assertThat(self.getId()).isNotEqualTo(other.getId());

        mockMvc.perform(get("/users/{id}/profile-photo", other.getId()))
                .andExpect(status().isForbidden());
    }
}
