package test02;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

class BookingPricingTest {

    @Test
    void fourDaysAtSeventyEuroDaily() {
        BigDecimal daily = new BigDecimal("70");
        LocalDate from = LocalDate.of(2026, 5, 3);
        LocalDate to = LocalDate.of(2026, 5, 7);
        assertThat(BookingPricing.bookingDays(from, to)).isEqualTo(4);
        assertThat(BookingPricing.calculateBookingTotal(daily, from, to))
                .isEqualByComparingTo(new BigDecimal("280.00"));
    }

    @Test
    void fiveDaySpan_stillCountsDaysNotMonths() {
        BigDecimal daily = new BigDecimal("10");
        LocalDate from = LocalDate.of(2026, 5, 12);
        LocalDate to = LocalDate.of(2026, 5, 17);
        assertThat(BookingPricing.bookingDays(from, to)).isEqualTo(5);
        assertThat(BookingPricing.calculateBookingTotal(daily, from, to))
                .isEqualByComparingTo(new BigDecimal("50.00"));
    }

    @Test
    void missingDates_yieldsZeroDaysAndAmount() {
        assertThat(BookingPricing.bookingDays(null, LocalDate.now())).isEqualTo(0);
        assertThat(BookingPricing.calculateBookingTotal(new BigDecimal("100"), null, LocalDate.now()))
                .isEqualByComparingTo(BigDecimal.ZERO.setScale(2));
    }

    @Test
    void nonPositiveDaily_yieldsZeroTotal() {
        LocalDate from = LocalDate.of(2026, 1, 1);
        LocalDate to = LocalDate.of(2026, 1, 11);
        assertThat(BookingPricing.calculateBookingTotal(BigDecimal.ZERO, from, to))
                .isEqualByComparingTo(BigDecimal.ZERO.setScale(2));
    }
}
