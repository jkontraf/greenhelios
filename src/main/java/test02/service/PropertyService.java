package test02.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import test02.model.Property;
import test02.model.User;
import test02.repository.PropertyRepository;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

@Service
public class PropertyService {

    private static final List<String> DEFAULT_IMAGE_CLASSES = List.of(
            "img-villa",
            "img-loft",
            "img-modern",
            "img-cabin",
            "img-apartment"
    );

    private final PropertyRepository propertyRepository;

    public PropertyService(PropertyRepository propertyRepository) {
        this.propertyRepository = propertyRepository;
    }

    public Page<Property> getPropertiesPage(Long userId, int page, int size) {
        int safePage = Math.max(0, page);
        int safeSize = Math.max(1, size);
        return propertyRepository.findByUserId(
                userId,
                PageRequest.of(safePage, safeSize, Sort.by(Sort.Direction.ASC, "id"))
        );
    }

    public Page<Property> getFilteredPropertiesPage(Long userId, int page, int size, String query, String status, String category) {
        int safePage = Math.max(0, page);
        int safeSize = Math.max(1, size);
        PageRequest pageRequest = PageRequest.of(safePage, safeSize, Sort.by(Sort.Direction.ASC, "id"));

        List<Property> filteredProperties = propertyRepository.findByUserId(userId).stream()
                .filter(property -> matchesQuery(property, query))
                .filter(property -> matchesValue(property.getStatus(), status))
                .filter(property -> matchesValue(property.getCategory(), category))
                .sorted(Comparator.comparing(Property::getId, Comparator.nullsLast(Long::compareTo)))
                .toList();

        int start = Math.min((int) pageRequest.getOffset(), filteredProperties.size());
        int end = Math.min(start + pageRequest.getPageSize(), filteredProperties.size());

        return new PageImpl<>(filteredProperties.subList(start, end), pageRequest, filteredProperties.size());
    }

    public long countAllProperties(Long userId) {
        return propertyRepository.countByUserId(userId);
    }

    public void addProperty(Property property, User owner) {
        property.setUser(owner);
        if (property.getImageClass() == null || property.getImageClass().isBlank()) {
            property.setImageClass(nextDefaultImageClass(owner.getId()));
        }
        propertyRepository.save(property);
    }

    public java.util.List<Property> findAllByUser(Long userId) {
        return propertyRepository.findByUserId(userId);
    }

    public Optional<Property> findById(Long id, Long userId) {
        return propertyRepository.findByIdAndUserId(id, userId);
    }

    public boolean updateProperty(Property updated, Long userId) {
        return propertyRepository.findByIdAndUserId(updated.getId(), userId).map(existing -> {
            if (updated.getUser() == null) {
                updated.setUser(existing.getUser());
            }
            if (updated.getImageClass() == null || updated.getImageClass().isBlank()) {
                updated.setImageClass(existing.getImageClass());
            }
            propertyRepository.save(updated);
            return true;
        }).orElse(false);
    }

    public boolean deleteProperty(Long id, Long userId) {
        return propertyRepository.findByIdAndUserId(id, userId).map(property -> {
            propertyRepository.delete(property);
            return true;
        }).orElse(false);
    }

    private boolean matchesQuery(Property property, String query) {
        if (query == null || query.isBlank()) {
            return true;
        }

        String normalizedQuery = query.trim().toLowerCase(Locale.ROOT);
        return contains(property.getTitle(), normalizedQuery)
                || contains(property.getLocation(), normalizedQuery)
                || contains(property.getCategory(), normalizedQuery)
                || contains(property.getStatus(), normalizedQuery)
                || contains(property.getArea(), normalizedQuery)
                || contains(property.getEnergyClass(), normalizedQuery)
                || contains(property.getFormattedRevenue(), normalizedQuery)
                || contains(String.valueOf(property.getDateFrom()), normalizedQuery)
                || contains(String.valueOf(property.getDateTo()), normalizedQuery)
                || contains(String.valueOf(property.getBedrooms()), normalizedQuery)
                || contains(String.valueOf(property.getBathrooms()), normalizedQuery)
                || contains(String.valueOf(property.getOccupants()), normalizedQuery);
    }

    private boolean matchesValue(String actualValue, String selectedValue) {
        if (selectedValue == null || selectedValue.isBlank()) {
            return true;
        }
        return actualValue != null && actualValue.equalsIgnoreCase(selectedValue.trim());
    }

    private boolean contains(String value, String query) {
        return value != null && value.toLowerCase(Locale.ROOT).contains(query);
    }

    private String nextDefaultImageClass(Long userId) {
        long propertyCount = userId == null ? 0 : propertyRepository.countByUserId(userId);
        return DEFAULT_IMAGE_CLASSES.get((int) (propertyCount % DEFAULT_IMAGE_CLASSES.size()));
    }
}