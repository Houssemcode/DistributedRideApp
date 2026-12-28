package common;

import java.io.Serializable;

/**
 * Serializable DTO for a ride option estimate returned by Server 1.
 */
public class RideOption implements Serializable {
    private static final long serialVersionUID = 1L;

    private RideType rideType = RideType.STANDARD;
    private double estimatedPrice;
    private int estimatedTravelTimeMinutes;
    private double distanceKm;
    private int passengerCount = 1;
    private int maxPassengers = 4;
    private String description;

    public RideOption() {
    }

    public RideOption(RideType rideType, double estimatedPrice, int estimatedTravelTimeMinutes,
                      double distanceKm, int passengerCount, int maxPassengers, String description) {
        this.rideType = rideType == null ? RideType.STANDARD : rideType;
        this.estimatedPrice = estimatedPrice;
        this.estimatedTravelTimeMinutes = estimatedTravelTimeMinutes;
        this.distanceKm = distanceKm;
        this.passengerCount = passengerCount;
        this.maxPassengers = maxPassengers;
        this.description = description;
    }

    public RideType getRideType() {
        return rideType;
    }

    public void setRideType(RideType rideType) {
        this.rideType = rideType == null ? RideType.STANDARD : rideType;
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

    public int getPassengerCount() {
        return passengerCount;
    }

    public void setPassengerCount(int passengerCount) {
        this.passengerCount = passengerCount;
    }

    public int getMaxPassengers() {
        return maxPassengers;
    }

    public void setMaxPassengers(int maxPassengers) {
        this.maxPassengers = maxPassengers;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }
}
