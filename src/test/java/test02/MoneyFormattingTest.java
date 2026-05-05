package test02;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MoneyFormattingTest {

    @Test
    void parseUserAmount_plainDots() {
        assertThat(MoneyFormatting.parseUserAmount("120.50")).isEqualByComparingTo(new BigDecimal("120.50"));
        assertThat(MoneyFormatting.parseUserAmount("0.01")).isEqualByComparingTo(new BigDecimal("0.01"));
    }

    @Test
    void parseUserAmount_stripsEuroAndSpaces() {
        assertThat(MoneyFormatting.parseUserAmount("€120.50")).isEqualByComparingTo(new BigDecimal("120.50"));
        assertThat(MoneyFormatting.parseUserAmount(" 120,50 EUR ")).isEqualByComparingTo(new BigDecimal("120.50"));
    }

    @Test
    void parseUserAmount_usThousands() {
        assertThat(MoneyFormatting.parseUserAmount("1,234.56")).isEqualByComparingTo(new BigDecimal("1234.56"));
    }

    @Test
    void parseUserAmount_euThousands() {
        assertThat(MoneyFormatting.parseUserAmount("1.234,56")).isEqualByComparingTo(new BigDecimal("1234.56"));
    }

    @Test
    void parseUserAmount_rejectsNonPositive() {
        assertThatThrownBy(() -> MoneyFormatting.parseUserAmount("0"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> MoneyFormatting.parseUserAmount("-10"))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
