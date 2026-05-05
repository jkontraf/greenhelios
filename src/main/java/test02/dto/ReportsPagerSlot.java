package test02.dto;

/** One cell in Reports expense pager: either a clickable page index or ellipsis. */
public record ReportsPagerSlot(boolean ellipsis, int page) {

    public static ReportsPagerSlot number(int page) {
        return new ReportsPagerSlot(false, page);
    }

    public static ReportsPagerSlot dots() {
        return new ReportsPagerSlot(true, 0);
    }
}
