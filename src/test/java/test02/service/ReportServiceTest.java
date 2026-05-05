package test02.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import test02.model.Expense;
import test02.model.Income;
import test02.model.Property;
import test02.model.User;
import test02.repository.ExpenseRepository;
import test02.repository.IncomeRepository;
import test02.repository.PropertyRepository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ReportServiceTest {

    @Mock
    IncomeRepository incomeRepository;

    @Mock
    ExpenseRepository expenseRepository;

    @Mock
    PropertyRepository propertyRepository;

    @InjectMocks
    ReportService reportService;

    @Test
    void buildSnapshot_noProperties_returnsZeros() {
        when(propertyRepository.findByUserId(1L)).thenReturn(List.of());
        when(incomeRepository.findByPropertyUserIdAndDateBetweenOrderByDateAscIdAsc(eq(1L), any(), any())).thenReturn(List.of());
        when(expenseRepository.findByPropertyUserIdAndDateBetweenOrderByDateAscIdAsc(eq(1L), any(), any())).thenReturn(List.of());

        ReportService.ReportSnapshot snapshot = reportService.buildSnapshot(30, 1L);

        assertThat(snapshot.totalRevenue()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(snapshot.totalExpenses()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(snapshot.netProfit()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(snapshot.occupancyRate()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(snapshot.propertyOptions()).isEmpty();
    }

    @Test
    void buildSnapshot_calculatesNetProfitCorrectly() {
        Property property = property(10L, "Villa", "Occupied");
        when(propertyRepository.findByUserId(1L)).thenReturn(List.of(property));
        when(incomeRepository.findByPropertyUserIdAndDateBetweenOrderByDateAscIdAsc(eq(1L), any(), any()))
                .thenReturn(List.of(
                        new Income(new BigDecimal("100.00"), LocalDate.now(), "Booking", property),
                        new Income(new BigDecimal("50.00"), LocalDate.now(), "Booking", property)
                ));
        when(expenseRepository.findByPropertyUserIdAndDateBetweenOrderByDateAscIdAsc(eq(1L), any(), any()))
                .thenReturn(List.of(new Expense("Cleaning", new BigDecimal("30.00"), LocalDate.now(), "Clean", property)));

        ReportService.ReportSnapshot snapshot = reportService.buildSnapshot(30, 1L);

        assertThat(snapshot.totalRevenue()).isEqualByComparingTo("150.00");
        assertThat(snapshot.totalExpenses()).isEqualByComparingTo("30.00");
        assertThat(snapshot.netProfit()).isEqualByComparingTo("120.00");
    }

    @Test
    void buildSnapshot_occupancyRate_calculatedCorrectly() {
        when(propertyRepository.findByUserId(1L)).thenReturn(List.of(
                property(1L, "A", "Occupied"),
                property(2L, "B", "Occupied"),
                property(3L, "C", "Vacant"),
                property(4L, "D", "Maintenance")
        ));
        when(incomeRepository.findByPropertyUserIdAndDateBetweenOrderByDateAscIdAsc(eq(1L), any(), any())).thenReturn(List.of());
        when(expenseRepository.findByPropertyUserIdAndDateBetweenOrderByDateAscIdAsc(eq(1L), any(), any())).thenReturn(List.of());

        ReportService.ReportSnapshot snapshot = reportService.buildSnapshot(30, 1L);

        assertThat(snapshot.occupancyRate()).isEqualByComparingTo("50.0");
    }

    @Test
    void createTransaction_wrongUser_returnsFailure() {
        when(propertyRepository.findByIdAndUserId(99L, 1L)).thenReturn(Optional.empty());

        ReportService.TransactionCreationResult result = reportService.createTransaction(
                new ReportService.TransactionForm("INCOME", 99L, "", LocalDate.now(), BigDecimal.TEN, "Booking"),
                1L
        );

        assertThat(result.success()).isFalse();
        assertThat(result.message()).isEqualTo("Property not found for current user");
    }

    @Test
    void createTransaction_income_savesAndReturnsSuccess() {
        Property property = property(10L, "Villa", "Occupied");
        when(propertyRepository.findByIdAndUserId(10L, 1L)).thenReturn(Optional.of(property));

        ReportService.TransactionCreationResult result = reportService.createTransaction(
                new ReportService.TransactionForm("income", 10L, "Booking", LocalDate.now(), BigDecimal.TEN, "note"),
                1L
        );

        assertThat(result.success()).isTrue();
        assertThat(result.message()).isEqualTo("Income transaction saved");
        ArgumentCaptor<Income> incomeCaptor = ArgumentCaptor.forClass(Income.class);
        verify(incomeRepository).save(incomeCaptor.capture());
        assertThat(incomeCaptor.getValue().getCategory()).isEqualTo("Other");
    }

    @Test
    void buildSnapshot_excludesBookingCategoryIncomeFromManualTotal() {
        Property property = property(10L, "Villa", "Occupied");
        when(propertyRepository.findByUserId(1L)).thenReturn(List.of(property));
        when(incomeRepository.findByPropertyUserIdAndDateBetweenOrderByDateAscIdAsc(eq(1L), any(), any()))
                .thenReturn(List.of(
                        new Income(new BigDecimal("999.99"), LocalDate.now(), "Booking", "legacy row", property)
                ));
        when(expenseRepository.findByPropertyUserIdAndDateBetweenOrderByDateAscIdAsc(eq(1L), any(), any()))
                .thenReturn(List.of());

        ReportService.ReportSnapshot snapshot = reportService.buildSnapshot(30, 1L);

        assertThat(snapshot.totalRevenue()).isEqualByComparingTo(BigDecimal.ZERO);
    }

    @Test
    void createTransaction_mapsUnknownIncomeCategoryToOther() {
        Property property = property(10L, "Villa", "Occupied");
        when(propertyRepository.findByIdAndUserId(10L, 1L)).thenReturn(Optional.of(property));
        ArgumentCaptor<Income> captor = ArgumentCaptor.forClass(Income.class);

        reportService.createTransaction(
                new ReportService.TransactionForm("INCOME", 10L, "Cash", LocalDate.now(), BigDecimal.TEN, ""),
                1L
        );

        verify(incomeRepository).save(captor.capture());
        assertThat(captor.getValue().getCategory()).isEqualTo("Other");
    }

    @Test
    void createTransaction_expense_defaultCategory() {
        Property property = property(10L, "Villa", "Occupied");
        when(propertyRepository.findByIdAndUserId(10L, 1L)).thenReturn(Optional.of(property));
        ArgumentCaptor<Expense> expenseCaptor = ArgumentCaptor.forClass(Expense.class);

        ReportService.TransactionCreationResult result = reportService.createTransaction(
                new ReportService.TransactionForm("EXPENSE", 10L, "", LocalDate.now(), BigDecimal.TEN, "Repair"),
                1L
        );

        assertThat(result.success()).isTrue();
        verify(expenseRepository).save(expenseCaptor.capture());
        assertThat(expenseCaptor.getValue().getCategory()).isEqualTo("Other");
    }

    @Test
    void resolveSelectedProperty_nullId_returnsEmpty() {
        Optional<Property> selected = reportService.resolveSelectedProperty(
                List.of(property(10L, "Villa", "Occupied")),
                null
        );

        assertThat(selected).isEmpty();
    }

    @Test
    void buildSnapshot_addsOccupiedBookingIncomeForDateOverlap() {
        LocalDate reportDay = LocalDate.of(2026, 5, 10);
        Property occupied = occupiedProperty(10L, "Villa", new BigDecimal("70.00"),
                LocalDate.of(2026, 5, 8), LocalDate.of(2026, 5, 15));
        when(propertyRepository.findByUserId(1L)).thenReturn(List.of(occupied));
        when(incomeRepository.findByPropertyUserIdAndDateBetweenOrderByDateAscIdAsc(eq(1L), any(), any()))
                .thenReturn(List.of(new Income(new BigDecimal("50.00"), reportDay, "Other", "", occupied)));
        when(expenseRepository.findByPropertyUserIdAndDateBetweenOrderByDateAscIdAsc(eq(1L), any(), any()))
                .thenReturn(List.of());

        ReportService.ReportSnapshot snapshot = reportService.buildDateRangeSnapshot(
                LocalDate.of(2026, 5, 1),
                LocalDate.of(2026, 5, 31),
                1L
        );

        assertThat(snapshot.totalRevenue()).isEqualByComparingTo("540.00");
    }

    @Test
    void buildSnapshot_propertyFilterLimitsBookingToSelectedListing() {
        LocalDate from = LocalDate.of(2026, 5, 1);
        LocalDate to = LocalDate.of(2026, 5, 31);
        Property a = occupiedProperty(1L, "A", new BigDecimal("10.00"),
                LocalDate.of(2026, 5, 1), LocalDate.of(2026, 5, 3));
        Property b = occupiedProperty(2L, "B", new BigDecimal("100.00"),
                LocalDate.of(2026, 5, 1), LocalDate.of(2026, 5, 4));
        when(propertyRepository.findByUserId(1L)).thenReturn(List.of(a, b));
        when(incomeRepository.findByPropertyUserIdAndDateBetweenOrderByDateAscIdAsc(1L, from, to)).thenReturn(List.of());
        when(expenseRepository.findByPropertyUserIdAndDateBetweenOrderByDateAscIdAsc(1L, from, to)).thenReturn(List.of());

        ReportService.ReportSnapshot filtered = reportService.buildDateRangeSnapshot(from, to, 1L, 1L);

        assertThat(filtered.totalRevenue()).isEqualByComparingTo("20.00");

        ReportService.ReportSnapshot all = reportService.buildDateRangeSnapshot(from, to, 1L, null);

        assertThat(all.totalRevenue()).isEqualByComparingTo("320.00");
    }

    @Test
    void buildDailyFinancial_producesEntryPerDay() {
        LocalDate from = LocalDate.of(2026, 4, 1);
        LocalDate to = LocalDate.of(2026, 4, 3);
        when(propertyRepository.findByUserId(1L)).thenReturn(List.of());
        when(incomeRepository.findByPropertyUserIdAndDateBetweenOrderByDateAscIdAsc(1L, from, to)).thenReturn(List.of());
        when(expenseRepository.findByPropertyUserIdAndDateBetweenOrderByDateAscIdAsc(1L, from, to)).thenReturn(List.of());

        ReportService.ReportSnapshot snapshot = reportService.buildDateRangeSnapshot(from, to, 1L);

        assertThat(snapshot.dailyFinancial()).hasSize(3);
    }

    @Test
    void buildDateRangeSnapshot_nullNull_matchesInclusiveLast30Window() {
        when(propertyRepository.findByUserId(1L)).thenReturn(List.of());
        when(incomeRepository.findByPropertyUserIdAndDateBetweenOrderByDateAscIdAsc(eq(1L), any(), any())).thenReturn(List.of());
        when(expenseRepository.findByPropertyUserIdAndDateBetweenOrderByDateAscIdAsc(eq(1L), any(), any())).thenReturn(List.of());

        ReportService.ReportSnapshot snapshot = reportService.buildDateRangeSnapshot(null, null, 1L);

        assertThat(snapshot.toDate()).isEqualTo(LocalDate.now());
        assertThat(snapshot.fromDate()).isEqualTo(LocalDate.now().minusDays(29));
    }

    @Test
    void buildSnapshot_expenseNegativeAmountUsesAbsoluteValueInTotals() {
        Property property = property(10L, "Villa", "Vacant");
        when(propertyRepository.findByUserId(1L)).thenReturn(List.of(property));
        when(incomeRepository.findByPropertyUserIdAndDateBetweenOrderByDateAscIdAsc(eq(1L), any(), any())).thenReturn(List.of());
        when(expenseRepository.findByPropertyUserIdAndDateBetweenOrderByDateAscIdAsc(eq(1L), any(), any()))
                .thenReturn(List.of(new Expense("Cleaning", new BigDecimal("-40.00"), LocalDate.now(), "refund style", property)));

        ReportService.ReportSnapshot snapshot = reportService.buildSnapshot(30, 1L);

        assertThat(snapshot.totalExpenses()).isEqualByComparingTo("40.00");
    }

    private Property occupiedProperty(Long id, String title, BigDecimal dailyRate, LocalDate dateFrom, LocalDate dateTo) {
        Property p = property(id, title, "Occupied");
        p.setRevenue(dailyRate);
        p.setDateFrom(dateFrom);
        p.setDateTo(dateTo);
        return p;
    }

    private Property property(Long id, String title, String status) {
        User user = new User("owner@example.com");
        user.setId(1L);
        Property property = new Property();
        property.setId(id);
        property.setTitle(title);
        property.setStatus(status);
        property.setUser(user);
        return property;
    }
}
