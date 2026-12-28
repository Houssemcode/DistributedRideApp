package common;

import java.rmi.Remote;
import java.rmi.RemoteException;
import java.util.List;

/**
 * Remote interface for Server 2 (Driver Information Server).
 * Registry port: 1100 | Exported object port: 1110.
 */
public interface DriverService extends Remote {
    String SERVICE_NAME = "DriverService";
    int DEFAULT_PORT = 1100;

    Driver registerDriver(Driver driver) throws RemoteException;

    Driver authenticateDriver(String identifier, String password) throws RemoteException;

    List<Driver> getAvailableDrivers(RideOption selectedOption) throws RemoteException;

    Driver getDriverById(String driverId) throws RemoteException;

    boolean updateDriverAvailability(String driverId, boolean available) throws RemoteException;

    boolean recordRideForDriver(String driverId, String rideSummary) throws RemoteException;

    boolean addDriverFeedback(String driverId, String rideId, FeedbackType feedback, String sourceRole)
            throws RemoteException;
}
