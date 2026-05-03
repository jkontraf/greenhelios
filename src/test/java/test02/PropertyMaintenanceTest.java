package test02;

import org.junit.jupiter.api.Test;
import test02.model.Property;
import test02.model.User;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

class PropertyMaintenanceTest {

    @Test
    void maintenanceProperty_reportsZeroBookingTotal() {
        User owner = new User();
        Property p = new Property(
                null,
                "Test",
                "Loc",
                "Residential",
                "80 sqm",
                "Maintenance",
                new BigDecimal("999"),
                "A",
                2,
                1,
                4,
                "property-card__image--one",
                owner);
        p.setDateFrom(LocalDate.of(2026, 1, 1));
        p.setDateTo(LocalDate.of(2026, 1, 31));

        assertThat(p.isUnderMaintenance()).isTrue();
        assertThat(p.getBookingTotal()).isEqualByComparingTo(new BigDecimal("0.00"));
    }

    @Test
    void vacantProperty_reportsZeroBookingTotalEvenWithStoredDates() {
        User owner = new User();
        Property p = new Property(
                null,
                "Open",
                "Loc",
                "Residential",
                "80 sqm",
                "Vacant",
                new BigDecimal("70"),
                "A",
                2,
                1,
                0,
                "property-card__image--one",
                owner);
        p.setDateFrom(LocalDate.of(2026, 5, 12));
        p.setDateTo(LocalDate.of(2026, 5, 19));

        assertThat(p.isVacant()).isTrue();
        assertThat(p.getBookingTotal()).isEqualByComparingTo(new BigDecimal("0.00"));
    }

    @Test
    void occupiedProperty_bookingTotalIsDailyRateTimesDays() {
        User owner = new User();
        Property p = new Property(
                null,
                "Let",
                "Loc",
                "Residential",
                "80 sqm",
                "Occupied",
                new BigDecimal("70"),
                "A",
                2,
                1,
                2,
                "property-card__image--one",
                owner);
        p.setDateFrom(LocalDate.of(2026, 5, 12));
        p.setDateTo(LocalDate.of(2026, 5, 19));

        assertThat(p.isOccupied()).isTrue();
        assertThat(p.getBookingTotal()).isEqualByComparingTo(new BigDecimal("490.00"));
    }
}
