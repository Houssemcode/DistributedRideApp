package common;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * Serializable DTO for a driver profile stored on Server 2.
 * Profile pictures travel in-memory as {@code byte[]}; zero files are saved on clients.
 */
public class Driver implements Serializable {
    private static final long serialVersionUID = 1L;

    private String id;
    private String firstName;
    private String familyName;
    private String phoneNumber;
    private String email;
    private String password;
    private String wilaya;
    private String vehicleType;
    private RideType rideType = RideType.STANDARD;
    private int maxPassengers = 4;
    private int estimatedArrivalMinutes = 10;
    private boolean available;
    private String profilePictureName;
    private byte[] profilePicture;
    private ArrayList<String> rideHistory = new ArrayList<>();
    private ArrayList<String> feedbackHistory = new ArrayList<>();

    public Driver() {
    }

    public Driver withoutPassword() {
        Driver copy = new Driver();
        copy.setId(id);
        copy.setFirstName(firstName);
        copy.setFamilyName(familyName);
        copy.setPhoneNumber(phoneNumber);
        copy.setEmail(email);
        copy.setPassword(null);
        copy.setWilaya(wilaya);
        copy.setVehicleType(vehicleType);
        copy.setRideType(rideType);
        copy.setMaxPassengers(maxPassengers);
        copy.setEstimatedArrivalMinutes(estimatedArrivalMinutes);
        copy.setAvailable(available);
        copy.setProfilePictureName(profilePictureName);
        copy.setProfilePicture(profilePicture);
        copy.setRideHistory(rideHistory);
        copy.setFeedbackHistory(feedbackHistory);
        return copy;
    }

    public String getFullName() {
        return (Helpers.nullSafe(firstName) + " " + Helpers.nullSafe(familyName)).trim();
    }

    public String getAvailabilityStatus() {
        return available ? "Available" : "Scheduled Only";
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

    public String getVehicleType() {
        return vehicleType;
    }

    public void setVehicleType(String vehicleType) {
        this.vehicleType = vehicleType;
    }

    public RideType getRideType() {
        return rideType;
    }

    public void setRideType(RideType rideType) {
        this.rideType = rideType == null ? RideType.STANDARD : rideType;
    }

    public int getMaxPassengers() {
        return maxPassengers;
    }

    public void setMaxPassengers(int maxPassengers) {
        this.maxPassengers = maxPassengers;
    }

    public int getEstimatedArrivalMinutes() {
        return estimatedArrivalMinutes;
    }

    public void setEstimatedArrivalMinutes(int estimatedArrivalMinutes) {
        this.estimatedArrivalMinutes = estimatedArrivalMinutes;
    }

    public boolean isAvailable() {
        return available;
    }

    public void setAvailable(boolean available) {
        this.available = available;
    }

    public String getProfilePictureName() {
        return profilePictureName;
    }

    public void setProfilePictureName(String profilePictureName) {
        this.profilePictureName = profilePictureName;
    }

    public byte[] getProfilePicture() {
        return profilePicture == null ? null : profilePicture.clone();
    }

    public void setProfilePicture(byte[] profilePicture) {
        this.profilePicture = profilePicture == null ? null : profilePicture.clone();
    }

    public List<String> getRideHistory() {
        return new ArrayList<>(rideHistory);
    }

    public void setRideHistory(List<String> rideHistory) {
        this.rideHistory = rideHistory == null ? new ArrayList<>() : new ArrayList<>(rideHistory);
    }

    public void addRideHistoryEntry(String entry) {
        if (entry != null && !entry.isBlank()) {
            rideHistory.add(entry.trim());
        }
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
