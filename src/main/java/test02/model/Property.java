package test02.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.format.annotation.NumberFormat;
import test02.BookingPricing;
import test02.MoneyFormatting;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;

@Entity
@Table(name = "properties")
public class Property {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank(message = "Property name is required")
    @Column(nullable = false)
    private String title;

    @NotBlank(message = "Location is required")
    @Column(nullable = false)
    private String location;

    @NotBlank(message = "Category is required")
    private String category;

    @NotBlank(message = "Area is required")
    private String area;

    @NotBlank(message = "Status is required")
    private String status;

    @NotNull(message = "Revenue is required")
    @DecimalMin(value = "0.00", message = "Revenue must be 0 or more")
    @NumberFormat(pattern = "#,##0.00")
    private BigDecimal revenue = BigDecimal.ZERO;

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    @Column(name = "date_from")
    private LocalDate dateFrom;

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    @Column(name = "date_to")
    private LocalDate dateTo;

    @NotBlank(message = "Energy class is required")
    private String energyClass;

    @NotNull(message = "Bedrooms is required")
    @Min(value = 0, message = "Bedrooms must be 0 or more")
    private Integer bedrooms;

    @NotNull(message = "Bathrooms is required")
    @Min(value = 0, message = "Bathrooms must be 0 or more")
    private Integer bathrooms;

    @NotNull(message = "Occupants is required")
    @Min(value = 0, message = "Occupants must be 0 or more")
    private Integer occupants;

    private String imageClass;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    public Property() {}

    public Property(Long id, String title, String location, String category,
                    String area, String status, BigDecimal revenue,
                    String energyClass, Integer bedrooms, Integer bathrooms,
                    Integer occupants, String imageClass, User user) {
        this.id = id;
        this.title = title;
        this.location = location;
        this.category = category;
        this.area = area;
        this.status = status;
        this.revenue = defaultRevenue(revenue);
        this.energyClass = energyClass;
        this.bedrooms = bedrooms;
        this.bathrooms = bathrooms;
        this.occupants = occupants;
        this.imageClass = imageClass;
        this.user = user;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getLocation() { return location; }
    public void setLocation(String location) { this.location = location; }

    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }

    public String getArea() { return area; }
    public void setArea(String area) { this.area = area; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public BigDecimal getRevenue() { return defaultRevenue(revenue); }
    public void setRevenue(BigDecimal revenue) { this.revenue = defaultRevenue(revenue); }

    public String getFormattedRevenue() {
        return MoneyFormatting.formatPropertyRevenueEur(getRevenue());
    }

    public boolean isBookingDateRangeComplete() {
        return dateFrom != null && dateTo != null;
    }

    public long getBookingDayCount() {
        return BookingPricing.bookingDays(dateFrom, dateTo);
    }

    public boolean isDailyRatePositive() {
        return revenue != null && revenue.signum() > 0;
    }

    public boolean isUnderMaintenance() {
        return "Maintenance".equals(status);
    }

    public boolean isOccupied() {
        return "Occupied".equals(status);
    }

    public boolean isVacant() {
        return "Vacant".equals(status);
    }

    /**
     * Booking total: daily rate × booked days — only defined for occupied listings.
     * Vacant and maintenance properties do not contribute to portfolio totals.
     */
    public BigDecimal getBookingTotal() {
        if (!isOccupied()) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        return BookingPricing.calculateBookingTotal(revenue, dateFrom, dateTo);
    }

    public LocalDate getDateFrom() { return dateFrom; }
    public void setDateFrom(LocalDate dateFrom) { this.dateFrom = dateFrom; }

    public LocalDate getDateTo() { return dateTo; }
    public void setDateTo(LocalDate dateTo) { this.dateTo = dateTo; }

    private BigDecimal defaultRevenue(BigDecimal revenue) {
        return revenue == null ? BigDecimal.ZERO : revenue;
    }

    public String getEnergyClass() { return energyClass; }
    public void setEnergyClass(String energyClass) { this.energyClass = energyClass; }

    public Integer getBedrooms() { return bedrooms; }
    public void setBedrooms(Integer bedrooms) { this.bedrooms = bedrooms; }

    public Integer getBathrooms() { return bathrooms; }
    public void setBathrooms(Integer bathrooms) { this.bathrooms = bathrooms; }

    public Integer getOccupants() { return occupants; }
    public void setOccupants(Integer occupants) { this.occupants = occupants; }

    public String getImageClass() { return imageClass; }
    public void setImageClass(String imageClass) { this.imageClass = imageClass; }

    public User getUser() { return user; }
    public void setUser(User user) { this.user = user; }

    public String getStatusBadgeClass() {
        if (status == null) return "blue";
        return switch (status) {
            case "Occupied" -> "green";
            case "Vacant" -> "blue";
            case "Maintenance" -> "orange";
            default -> "blue";
        };
    }
}