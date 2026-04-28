package test02.dto;

public enum NotificationType {
    PROPERTY_CREATED("notification-item__icon--blue", "🏠"),
    TRANSACTION_ADDED("notification-item__icon--blue", "💳"),
    PROFILE_UPDATED("notification-item__icon--blue", "👤"),
    SETTINGS_UPDATED("notification-item__icon--green", "⚙"),
    PROPERTY_DELETED("notification-item__icon--red", "🗑");

    public final String iconClass;
    public final String iconSymbol;

    NotificationType(String iconClass, String iconSymbol) {
        this.iconClass = iconClass;
        this.iconSymbol = iconSymbol;
    }
}
