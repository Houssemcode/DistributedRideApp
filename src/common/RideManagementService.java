package common;

import java.rmi.Remote;
import java.rmi.RemoteException;
import java.util.List;

/**
 * Remote interface for Server 3 (Ride Management Server).
 * Recommended binding: {@code rmi://<ip>:1101/RideManagementService}.
 * <p>
 * Manages authentication, passenger registration, ride mode determination,
 * ride booking/status transitions, and synchronized feedback persistence.
 */
public interface RideManagementService extends Remote {
    String SERVICE_NAME = "RideManagementService";
    int DEFAULT_PORT = 1101;

    /**
     * Authenticates a passenger (via Server 3 storage) or driver (via Server 2)
     * using phone number or email and password. Returns {@code null} if credentials are invalid.
     */
    UserSession login(String identifier, String password) throws RemoteException;

    /**
     * Registers a new passenger and appends the record to Server 3's client text file.
     * Returns the saved passenger without password.
     */
    Passenger registerPassenger(Passenger passenger) throws RemoteException;

    /**
     * Returns personal information for a passenger (without password), or {@code null} if not found.
     */
    Passenger getPassengerById(String passengerId) throws RemoteException;

    /**
     * Determines whether a ride with the selected driver should be {@link RideMode#INSTANT}
     * or {@link RideMode#SCHEDULED} based on current driver availability.
     */
    RideMode determineRideMode(String driverId) throws RemoteException;

    /**
     * Persists a confirmed ride booking (Instant or Scheduled) and returns the saved {@link RideRequest}
     * with generated ID, timestamp, ride mode, and initial status.
     */
    RideRequest bookRide(RideRequest request) throws RemoteException;

    /**
     * Returns all previous and current rides for the specified passenger.
     */
    List<RideRequest> getPassengerRideHistory(String passengerId) throws RemoteException;

    /**
     * Returns the most recent ride for the specified passenger, or {@code null} if none exist.
     */
    RideRequest getLastRide(String passengerId) throws RemoteException;

    /**
     * Returns pending ride requests assigned to the specified driver.
     */
    List<RideRequest> getDriverRideRequests(String driverId) throws RemoteException;

    /**
     * Returns all rides associated with the specified driver.
     */
    List<RideRequest> getDriverRideHistory(String driverId) throws RemoteException;

    /**
     * Updates the status of a ride (e.g., Accepted, Rejected, Completed, or Cancelled).
     */
    RideRequest updateRideStatus(String rideId, RideStatus newStatus) throws RemoteException;

    /**
     * Saves passenger feedback for a completed ride in both client (Server 3) and driver (Server 2) files.
     */
    boolean submitPassengerFeedback(String rideId, FeedbackType feedback) throws RemoteException;

    /**
     * Saves driver feedback for a completed ride in both client (Server 3) and driver (Server 2) files.
     */
    boolean submitDriverFeedback(String rideId, FeedbackType feedback) throws RemoteException;
}
