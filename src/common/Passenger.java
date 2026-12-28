package common;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * Serializable DTO for a passenger account stored on Server 3.
 */
public class Passenger implements Serializable {
    private static final long serialVersionUID = 1L;

    private String id;
    private String firstName;
    private String familyName;
    private String phoneNumber;
    private String email;
    private String password;
    private String wilaya;
    private ArrayList<String> feedbackHistory = new ArrayList<>();

    public Passenger() {
    }

    public Passenger withoutPassword() {
        Passenger copy = new Passenger();
        copy.setId(id);
        copy.setFirstName(firstName);
        copy.setFamilyName(familyName);
        copy.setPhoneNumber(phoneNumber);
        copy.setEmail(email);
        copy.setPassword(null);
        copy.setWilaya(wilaya);
        copy.setFeedbackHistory(feedbackHistory);
        return copy;
    }

    public String getFullName() {
        return (Helpers.nullSafe(firstName) + " " + Helpers.nullSafe(familyName)).trim();
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getFirstName() {
        return firstName;
    }

    public void setFirstName(String firstName) {
        this.firstName = firstName;
    }

    public String getFamilyName() {
        return familyName;
    }

    public void setFamilyName(String familyName) {
        this.familyName = familyName;
    }

    public String getPhoneNumber() {
        return phoneNumber;
    }

    public void setPhoneNumber(String phoneNumber) {
        this.phoneNumber = phoneNumber;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }

    public String getWilaya() {
        return wilaya;
    }

    public void setWilaya(String wilaya) {
        this.wilaya = wilaya;
    }

    public List<String> getFeedbackHistory() {
        return new ArrayList<>(feedbackHistory);
    }

    public void setFeedbackHistory(List<String> feedbackHistory) {
        this.feedbackHistory = feedbackHistory == null ? new ArrayList<>() : new ArrayList<>(feedbackHistory);
    }

    public void addFeedbackEntry(String entry) {
        if (entry != null && !entry.isBlank()) {
            feedbackHistory.add(entry.trim());
        }
    }
}
