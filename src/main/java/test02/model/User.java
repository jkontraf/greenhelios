package test02.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "users")
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String email;

    @Column(name = "first_name")
    private String firstName;

    @Column(name = "last_name")
    private String lastName;

    private String currency;

    private String language;

    private String timezone;

    @Column(name = "date_format")
    private String dateFormat;

    @Column(name = "email_product_updates", nullable = false)
    private boolean emailProductUpdates = true;

    @Column(name = "email_security_alerts", nullable = false)
    private boolean emailSecurityAlerts = false;

    @Column(name = "email_billing_reports", nullable = false)
    private boolean emailBillingReports = true;

    @Column(name = "email_task_reminders", nullable = false)
    private boolean emailTaskReminders = false;

    @Column(name = "push_direct_messages", nullable = false)
    private boolean pushDirectMessages = true;

    @Column(name = "push_mentions", nullable = false)
    private boolean pushMentions = true;

    @Column(name = "password_hash")
    private String passwordHash;

    @Column(nullable = false)
    private String role = "USER";

    @Column(nullable = false)
    private boolean enabled = true;

    public User() {}

    public User(String email) {
        this.email = email;
        this.role = "USER";
        this.enabled = true;
    }

    public User(String email, String passwordHash, String role, boolean enabled) {
        this.email = email;
        this.passwordHash = passwordHash;
        this.role = role;
        this.enabled = enabled;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getFirstName() {
        return firstName;
    }

    public void setFirstName(String firstName) {
        this.firstName = firstName;
    }

    public String getLastName() {
        return lastName;
    }

    public void setLastName(String lastName) {
        this.lastName = lastName;
    }

    public String getCurrency() {
        return currency;
    }

    public void setCurrency(String currency) {
        this.currency = currency;
    }

    public String getLanguage() {
        return language;
    }

    public void setLanguage(String language) {
        this.language = language;
    }

    public String getTimezone() {
        return timezone;
    }

    public void setTimezone(String timezone) {
        this.timezone = timezone;
    }

    public String getDateFormat() {
        return dateFormat;
    }

    public void setDateFormat(String dateFormat) {
        this.dateFormat = dateFormat;
    }

    public boolean isEmailProductUpdates() {
        return emailProductUpdates;
    }

    public void setEmailProductUpdates(boolean emailProductUpdates) {
        this.emailProductUpdates = emailProductUpdates;
    }

    public boolean isEmailSecurityAlerts() {
        return emailSecurityAlerts;
    }

    public void setEmailSecurityAlerts(boolean emailSecurityAlerts) {
        this.emailSecurityAlerts = emailSecurityAlerts;
    }

    public boolean isEmailBillingReports() {
        return emailBillingReports;
    }

    public void setEmailBillingReports(boolean emailBillingReports) {
        this.emailBillingReports = emailBillingReports;
    }

    public boolean isEmailTaskReminders() {
        return emailTaskReminders;
    }

    public void setEmailTaskReminders(boolean emailTaskReminders) {
        this.emailTaskReminders = emailTaskReminders;
    }

    public boolean isPushDirectMessages() {
        return pushDirectMessages;
    }

    public void setPushDirectMessages(boolean pushDirectMessages) {
        this.pushDirectMessages = pushDirectMessages;
    }

    public boolean isPushMentions() {
        return pushMentions;
    }

    public void setPushMentions(boolean pushMentions) {
        this.pushMentions = pushMentions;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public void setPasswordHash(String passwordHash) {
        this.passwordHash = passwordHash;
    }

    public String getRole() {
        return role;
    }

    public void setRole(String role) {
        this.role = role;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }
}
