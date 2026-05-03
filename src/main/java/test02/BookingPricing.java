package test02;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/**
 * Booking span and total for property listings: {@code dailyRate × bookedDays}.
 */
public final class BookingPricing {

    private BookingPricing() {
    }

    /**
     * Calendar days between start (inclusive) and end (exclusive), matching night-style stays:
     * e.g. 12/05→17/05 = 5 days. Returns 0 if dates are missing or reversed.
     */
    public static long bookingDays(LocalDate dateFrom, LocalDate dateTo) {
        if (dateFrom == null || dateTo == null) {
            return 0;
        }
        long span = ChronoUnit.DAYS.between(dateFrom, dateTo);
        return Math.max(0, span);
    }

    /**
     * {@code dailyRate * bookedDays}, rounded half-up to 2 decimals.
     * Returns scaled zero when {@code dailyRate} is null/non-positive or days ≤ 0.
     */
    public static BigDecimal calculateBookingTotal(BigDecimal dailyRate, LocalDate startDate, LocalDate endDate) {
        if (dailyRate == null || dailyRate.signum() <= 0) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        long days = bookingDays(startDate, endDate);
        if (days <= 0) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        return dailyRate.multiply(BigDecimal.valueOf(days)).setScale(2, RoundingMode.HALF_UP);
    }
}
