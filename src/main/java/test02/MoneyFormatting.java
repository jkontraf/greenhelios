package test02;

import org.springframework.stereotype.Component;

import java.beans.PropertyEditorSupport;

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

    /**
     * Parses free-form monetary input (€, commas, grouping) into a {@link BigDecimal} at canonical scale,
     * for form binding and sanitization before persistence.
     *
     * @throws IllegalArgumentException if the string contains no usable number or is out of numeric range.
     */
    public static BigDecimal parseUserAmount(String raw) throws IllegalArgumentException {
        if (raw == null) {
            throw new IllegalArgumentException("Amount is missing");
        }
        String trimmed = raw.trim();
        if (trimmed.isEmpty()) {
            throw new IllegalArgumentException("Amount is empty");
        }

        trimmed = trimmed.replace("\u00A0", "").replace("\u202F", "");
        trimmed = trimmed.replaceAll("(?i)[€￥£¤]|EUR|USD", "").trim();
        trimmed = trimmed.replace(" ", "");

        if (trimmed.isEmpty()) {
            throw new IllegalArgumentException("Amount is empty after removing currency markers");
        }

        int idxComma = trimmed.lastIndexOf(',');
        int idxDot = trimmed.lastIndexOf('.');
        if (idxComma >= 0 && idxDot >= 0) {
            if (idxComma > idxDot) {
                // Typical EU: 1.234,56 → remove thousands dots, comma as decimal.
                trimmed = trimmed.replace(".", "").replace(",", ".");
            } else {
                // US: 1,234.56
                trimmed = trimmed.replace(",", "");
            }
        } else if (idxComma >= 0) {
            String afterComma = trimmed.substring(idxComma + 1);
            if (afterComma.matches("\\d{1,2}") && afterComma.length() <= 2) {
                trimmed = trimmed.replace(",", ".");
            } else {
                trimmed = trimmed.replace(",", "");
            }
        }

        try {
            BigDecimal value = new BigDecimal(trimmed);
            if (value.compareTo(BigDecimal.ZERO) <= 0) {
                throw new IllegalArgumentException("Amount must be greater than zero");
            }
            return value.setScale(SCALE, ROUNDING);
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException("Could not parse amount: " + raw, ex);
        }
    }

    /**
     * MVC property editor binding {@code transactionForm.amount}; blank → {@code null} for {@code @NotNull} validation.
     */
    public static PropertyEditorSupport newAmountPropertyEditor() {
        return new PropertyEditorSupport() {
            @Override
            public void setAsText(String text) {
                if (text == null || text.isBlank()) {
                    setValue(null);
                    return;
                }
                setValue(parseUserAmount(text));
            }
        };
    }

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
