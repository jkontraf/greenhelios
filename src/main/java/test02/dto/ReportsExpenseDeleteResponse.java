package test02.dto;

import java.math.BigDecimal;
import java.util.List;

/**
 * AJAX payload after deleting an expense row from Reports; drives KPI/chart/table refresh client-side.
 */
public record ReportsExpenseDeleteResponse(
        boolean ok,
        String message,
        String totalRevenueFormatted,
        String totalExpensesFormatted,
        String occupancyRateLabel,
        String paginationText,
        List<String> expenseChartLabels,
        List<BigDecimal> expenseChartValues,
        List<String> dailyChartLabels,
        List<BigDecimal> dailyChartValues,
        List<ExpenseLegendRow> expenseLegendRows,
        boolean expenseLegendEmpty
) {
    public record ExpenseLegendRow(String categoryLabel, String amountFormatted) {
    }

    public static ReportsExpenseDeleteResponse failure(String message) {
        return new ReportsExpenseDeleteResponse(
                false,
                message,
                null,
                null,
                null,
                null,
                List.of(),
                List.of(),
                List.of(),
                List.of(),
                List.of(),
                true
        );
    }
}
