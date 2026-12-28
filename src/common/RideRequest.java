package common;

import java.io.Serializable;

/**
 * Serializable DTO representing a ride booking, its status, and feedback.
 */
public class RideRequest implements Serializable {
    private static final long serialVersionUID = 1L;

    private String rideId;
    private String passengerId;
    private String passengerName;
    private String passengerPhone;
    private String passengerEmail;
    private String driverId;
    private String driverName;
    private String driverVehicleType;
    private RideType rideType = RideType.STANDARD;
    private RideMode rideMode = RideMode.INSTANT;
    private RideStatus status = RideStatus.PENDING;
    private int passengerCount = 1;
    private double estimatedPrice;
    private int estimatedTravelTimeMinutes;
    private double distanceKm;
    private String pickupLocation;
    private String scheduledPickupTime;
    private String createdAt;
    private FeedbackType passengerFeedback;
    private FeedbackType driverFeedback;

    public RideRequest() {
    }

    public String getRideId() {
        return rideId;
    }

    public void setRideId(String rideId) {
        this.rideId = rideId;
    }

    public String getPassengerId() {
        return passengerId;
    }

    public void setPassengerId(String passengerId) {
        this.passengerId = passengerId;
    }

    public String getPassengerName() {
        return passengerName;
    }

    public void setPassengerName(String passengerName) {
        this.passengerName = passengerName;
    }

    public String getPassengerPhone() {
        return passengerPhone;
    }

    public void setPassengerPhone(String passengerPhone) {
        this.passengerPhone = passengerPhone;
    }

    public String getPassengerEmail() {
        return passengerEmail;
    }

    public void setPassengerEmail(String passengerEmail) {
        this.passengerEmail = passengerEmail;
    }

    public String getDriverId() {
        return driverId;
    }

    public void setDriverId(String driverId) {
        this.driverId = driverId;
    }

    public String getDriverName() {
        return driverName;
    }

    public void setDriverName(String driverName) {
        this.driverName = driverName;
    }

    public String getDriverVehicleType() {
        return driverVehicleType;
    }

    public void setDriverVehicleType(String driverVehicleType) {
        this.driverVehicleType = driverVehicleType;
    }

    public RideType getRideType() {
        return rideType;
    }

    public void setRideType(RideType rideType) {
        this.rideType = rideType == null ? RideType.STANDARD : rideType;
    }

    public RideMode getRideMode() {
        return rideMode;
    }

    public void setRideMode(RideMode rideMode) {
        this.rideMode = rideMode == null ? RideMode.INSTANT : rideMode;
    }

    public RideStatus getStatus() {
        return status;
    }

    public void setStatus(RideStatus status) {
        this.status = status == null ? RideStatus.PENDING : status;
    }

    public int getPassengerCount() {
        return passengerCount;
    }

    public void setPassengerCount(int passengerCount) {
        this.passengerCount = passengerCount;
    }

    public double getEstimatedPrice() {
        return estimatedPrice;
    }

    public void setEstimatedPrice(double estimatedPrice) {
        this.estimatedPrice = estimatedPrice;
    }

    public int getEstimatedTravelTimeMinutes() {
        return estimatedTravelTimeMinutes;
    }

    public void setEstimatedTravelTimeMinutes(int estimatedTravelTimeMinutes) {
        this.estimatedTravelTimeMinutes = estimatedTravelTimeMinutes;
    }

    public double getDistanceKm() {
        return distanceKm;
    }

    public void setDistanceKm(double distanceKm) {
        this.distanceKm = distanceKm;
    }

    public String getPickupLocation() {
        return pickupLocation;
    }

    public void setPickupLocation(String pickupLocation) {
        this.pickupLocation = pickupLocation;
    }

    public String getScheduledPickupTime() {
        return scheduledPickupTime;
    }

    public void setScheduledPickupTime(String scheduledPickupTime) {
        this.scheduledPickupTime = scheduledPickupTime;
    }

    public String getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(String createdAt) {
        this.createdAt = createdAt;
    }

    public FeedbackType getPassengerFeedback() {
        return passengerFeedback;
    }

    public void setPassengerFeedback(FeedbackType passengerFeedback) {
        this.passengerFeedback = passengerFeedback;
    }

    public FeedbackType getDriverFeedback() {
        return driverFeedback;
    }

    public void setDriverFeedback(FeedbackType driverFeedback) {
        this.driverFeedback = driverFeedback;
    }
}
