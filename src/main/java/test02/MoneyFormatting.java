package test02;

import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;

@Component("moneyFormatting")
public class MoneyFormatting {

    private static final int SCALE = 2;
    private static final RoundingMode ROUNDING = RoundingMode.HALF_UP;
    private static final DecimalFormatSymbols US_SYMBOLS = DecimalFormatSymbols.getInstance(Locale.US);

    /** Canonical scale for persisted / displayed currency amounts. */
    public static BigDecimal scaled(BigDecimal value) {
        if (value == null) {
            return BigDecimal.ZERO.setScale(SCALE, ROUNDING);
        }
        return value.setScale(SCALE, ROUNDING);
    }

    private static DecimalFormat newTwoDecimalMoneyFormat() {
        DecimalFormat df = new DecimalFormat("#,##0.00", US_SYMBOLS);
        df.setRoundingMode(ROUNDING);
        return df;
    }

    /** e.g. €1,234.56 */
    public String formatEur(BigDecimal amount) {
        return "€" + newTwoDecimalMoneyFormat().format(scaled(amount));
    }

    /** +€1,234.56 / -€1,234.56 (amount magnitude; sign encoded by income flag). */
    public String formatSignedEur(boolean income, BigDecimal amount) {
        return (income ? "+" : "-") + "€" + newTwoDecimalMoneyFormat().format(scaled(amount));
    }

    /**
     * Euro amount string for entity display (no MVC dependency).
     */
    public static String formatPropertyRevenueEur(BigDecimal amount) {
        return "€" + newTwoDecimalMoneyFormat().format(scaled(amount));
    }
}
