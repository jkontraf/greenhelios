package test02;

import jakarta.validation.Valid;
import org.springframework.context.MessageSource;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import test02.dto.NotificationType;
import test02.model.Property;
import test02.model.User;
import test02.service.CurrentUserService;
import test02.service.NotificationService;
import test02.service.PropertyService;

import java.math.BigDecimal;
import java.security.Principal;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

@Controller
public class PropertiesController {

    private static final int PAGE_SIZE = 3;

    private final PropertyService propertyService;
    private final CurrentUserService currentUserService;
    private final NotificationService notificationService;
    private final MessageSource messageSource;
    private final MoneyFormatting moneyFormatting;

    public PropertiesController(PropertyService propertyService,
                                CurrentUserService currentUserService,
                                NotificationService notificationService,
                                MessageSource messageSource,
                                MoneyFormatting moneyFormatting) {
        this.propertyService = propertyService;
        this.currentUserService = currentUserService;
        this.notificationService = notificationService;
        this.messageSource = messageSource;
        this.moneyFormatting = moneyFormatting;
    }

    @GetMapping("/properties")
    public String propertiesPage(@RequestParam(defaultValue = "0") int page,
                                 @RequestParam(required = false) String q,
                                 @RequestParam(required = false) String status,
                                 @RequestParam(required = false) String category,
                                 Model model,
                                 Principal principal) {
        User user = currentUserService.resolveAuthenticatedUser(principal);
        populateModel(model, page, user, q, status, category);

        if (!model.containsAttribute("newProperty")) {
            model.addAttribute("newProperty", new Property());
        }

        return "properties";
    }

    @GetMapping("/properties/edit/{id}")
    public String editPropertyForm(@PathVariable Long id,
                                   @RequestParam(defaultValue = "0") int page,
                                   Model model,
                                   Principal principal) {
        User user = currentUserService.resolveAuthenticatedUser(principal);
        populateModel(model, page, user, null, null, null);

        propertyService.findById(id, user.getId()).ifPresentOrElse(
                property -> {
                    model.addAttribute("newProperty", property);
                    model.addAttribute("editMode", true);
                    model.addAttribute("openModal", true);
                },
                () -> model.addAttribute("newProperty", new Property())
        );

        return "properties";
    }

    @GetMapping("/properties/details/{id}")
    public String propertyDetailPanel(@PathVariable Long id,
                                      @RequestParam(defaultValue = "0") int page,
                                      Model model,
                                      Principal principal) {
        User user = currentUserService.resolveAuthenticatedUser(principal);
        Property detailProperty = propertyService.findById(id, user.getId()).orElse(null);
        model.addAttribute("detailProperty", detailProperty);
        model.addAttribute("detailPage", page);
        return "fragments/property-detail-content :: panel";
    }

    @PostMapping("/properties/add")
    public String addProperty(
            @Valid @ModelAttribute("newProperty") Property property,
            BindingResult bindingResult,
            Model model,
            Principal principal) {
        User user = currentUserService.resolveAuthenticatedUser(principal);

        if (bindingResult.hasErrors()) {
            populateModel(model, 0, user, null, null, null);
            model.addAttribute("openModal", true);
            return "properties";
        }

        propertyService.addProperty(property, user);
        notificationService.createNotification(
                user,
                "Property Created",
                "Your property \"" + property.getTitle() + "\" was added successfully.",
                NotificationType.PROPERTY_CREATED
        );
        return "redirect:/properties";
    }

    @PostMapping("/properties/update")
    public String updateProperty(
            @Valid @ModelAttribute("newProperty") Property property,
            BindingResult bindingResult,
            Model model,
            @RequestParam(defaultValue = "0") int page,
            Principal principal) {
        User user = currentUserService.resolveAuthenticatedUser(principal);

        if (bindingResult.hasErrors()) {
            populateModel(model, page, user, null, null, null);
            model.addAttribute("editMode", true);
            model.addAttribute("openModal", true);
            return "properties";
        }

        propertyService.updateProperty(property, user.getId());
        return "redirect:/properties?page=" + page;
    }

    @PostMapping("/properties/delete/{id}")
    public Object deleteProperty(@PathVariable Long id,
                                 @RequestParam(defaultValue = "0") int page,
                                 Principal principal,
                                 @RequestHeader(value = HttpHeaders.ACCEPT, required = false) String accept) {
        User user = currentUserService.resolveAuthenticatedUser(principal);
        boolean deleted = propertyService.deleteProperty(id, user.getId());

        BigDecimal portfolioBookingTotal = portfolioBookingTotal(user.getId());

        boolean wantsJson = accept != null && accept.contains(MediaType.APPLICATION_JSON_VALUE);
        if (wantsJson) {
            Map<String, Object> body = new HashMap<>();
            body.put("success", deleted);
            body.put("portfolioRevenueFormatted", moneyFormatting.formatEur(portfolioBookingTotal));
            return ResponseEntity.ok(body);
        }

        return "redirect:/properties?page=" + page;
    }

    private BigDecimal portfolioBookingTotal(long userId) {
        return MoneyFormatting.scaled(
                propertyService.findAllByUser(userId).stream()
                        .map(Property::getBookingTotal)
                        .reduce(BigDecimal.ZERO, BigDecimal::add));
    }

    private void populateModel(Model model, int page, User user, String query, String status, String category) {
        Page<Property> propertyPage = propertyService.getFilteredPropertiesPage(user.getId(), page, PAGE_SIZE, query, status, category);
        var allProperties = propertyService.findAllByUser(user.getId());

        long total = propertyService.countAllProperties(user.getId());
        long occupied = allProperties.stream()
                .filter(p -> "Occupied".equals(p.getStatus()))
                .count();
        long maintenance = allProperties.stream()
                .filter(p -> "Maintenance".equals(p.getStatus()))
                .count();

        int occupancyRate = total > 0
                ? (int) Math.round((occupied * 100.0) / total)
                : 0;

        model.addAttribute("properties", propertyPage.getContent());
        model.addAttribute("totalProperties", total);
        model.addAttribute("maintenanceCount", maintenance);
        model.addAttribute("occupancyRate", occupancyRate);
        model.addAttribute("propertiesPortfolioBookingTotal", portfolioBookingTotal(user.getId()));
        model.addAttribute("filterQuery", defaultValue(query));
        model.addAttribute("selectedStatus", defaultValue(status));
        model.addAttribute("selectedCategory", defaultValue(category));
        model.addAttribute("filtersOpen", hasFilters(query, status, category));
        model.addAttribute("filteredPropertiesCount", propertyPage.getTotalElements());

        model.addAttribute("currentPage", page);
        model.addAttribute("totalPages", propertyPage.getTotalPages());
        model.addAttribute("hasPrevious", propertyPage.hasPrevious());
        model.addAttribute("hasNext", propertyPage.hasNext());

        Locale locale = LocaleContextHolder.getLocale();
        int totalPg = Math.max(propertyPage.getTotalPages(), 1);
        model.addAttribute("propertiesPaginationText",
                messageSource.getMessage(
                        "properties.pagination",
                        new Object[]{propertyPage.getNumberOfElements(), page + 1, totalPg},
                        locale
                ));
    }

    private boolean hasFilters(String query, String status, String category) {
        return !defaultValue(query).isBlank()
                || !defaultValue(status).isBlank()
                || !defaultValue(category).isBlank();
    }

    private String defaultValue(String value) {
        return value == null ? "" : value;
    }
}