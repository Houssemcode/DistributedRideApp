package srv3;

import common.Driver;
import common.DriverService;
import common.EnvConfig;
import common.FeedbackType;
import common.Passenger;
import common.RideManagementService;
import common.RideMode;
import common.RideRequest;
import common.RideStatus;
import common.UserSession;

import java.io.IOException;
import java.rmi.NotBoundException;
import java.rmi.RemoteException;
import java.rmi.registry.LocateRegistry;
import java.rmi.registry.Registry;
import java.rmi.server.UnicastRemoteObject;
import java.util.List;

/**
 * Server 3 (Ride Management Server): RMI endpoint + entry point.
 * Calls Server 2 lazily so servers can start in any order.
 * Usage: {@code java -cp out srv3.RideManagementServer [registryPort] [driverHost] [driverPort] [dbDir]}
 */
public class RideManagementServer extends UnicastRemoteObject implements RideManagementService {
    private static final long serialVersionUID = 1L;

    private final transient RideStore store;
    private final String driverHost;
    private final int driverPort;

    public RideManagementServer(RideStore store, String driverHost, int driverPort, int objectPort)
            throws RemoteException {
        super(objectPort);
        this.store = store;
        this.driverHost = driverHost;
        this.driverPort = driverPort;
    }

    private DriverService lookupDriverService() throws RemoteException {
        try {
            Registry registry = LocateRegistry.getRegistry(driverHost, driverPort);
            return (DriverService) registry.lookup(DriverService.SERVICE_NAME);
        } catch (NotBoundException | RemoteException e) {
            throw new RemoteException("Unable to reach Server 2 (DriverService) at "
                    + driverHost + ":" + driverPort + " — " + e.getMessage(), e);
        }
    }

    @Override
    public UserSession login(String identifier, String password) throws RemoteException {
        if (identifier == null || identifier.isBlank() || password == null || password.isEmpty()) {
            return null;
        }
        try {
            Passenger passenger = store.authenticatePassenger(identifier, password);
            if (passenger != null) {
                System.out.println("[Server 3] login(" + identifier + ") -> Passenger " + passenger.getId());
                return UserSession.forPassenger(passenger);
            }
        } catch (IOException | RuntimeException e) {
            throw new RemoteException("Failed to authenticate passenger: " + e.getMessage(), e);
        }

        System.out.println("[Server 3] login(" + identifier + ") -> checking Server 2");
        Driver driver = lookupDriverService().authenticateDriver(identifier, password);
        if (driver != null) {
            System.out.println("[Server 3] login(" + identifier + ") -> Driver " + driver.getId());
            return UserSession.forDriver(driver);
        }
        System.out.println("[Server 3] login(" + identifier + ") -> invalid credentials");
        return null;
    }

    @Override
    public Passenger registerPassenger(Passenger passenger) throws RemoteException {
        if (passenger == null) {
            throw new RemoteException("Passenger data is required.");
        }
        try {
            Passenger saved = store.registerPassenger(passenger);
            System.out.println("[Server 3] registerPassenger(" + saved.getId() + ", " + saved.getFullName() + ")");
            return saved;
        } catch (IOException | RuntimeException e) {
            throw new RemoteException("Failed to register passenger: " + e.getMessage(), e);
        }
    }

    @Override
    public Passenger getPassengerById(String passengerId) throws RemoteException {
        try {
            return store.getPassengerById(passengerId);
        } catch (IOException | RuntimeException e) {
            throw new RemoteException("Failed to load passenger: " + e.getMessage(), e);
        }
    }

    @Override
    public RideMode determineRideMode(String driverId) throws RemoteException {
        if (driverId == null || driverId.isBlank()) {
            throw new RemoteException("Driver ID is required.");
        }
        Driver driver = lookupDriverService().getDriverById(driverId.trim());
        if (driver == null) {
            throw new RemoteException("Driver not found: " + driverId);
        }
        RideMode mode = driver.isAvailable() ? RideMode.INSTANT : RideMode.SCHEDULED;
        System.out.println("[Server 3] determineRideMode(" + driverId + ") -> " + mode + " (via Server 2)");
        return mode;
    }

    @Override
    public RideRequest bookRide(RideRequest request) throws RemoteException {
        if (request == null || request.getPickupLocation() == null || request.getPickupLocation().isBlank()) {
            throw new RemoteException("Ride request and pickup location are required.");
        }
        try {
            Passenger passenger = store.getPassengerById(request.getPassengerId());
            if (passenger == null) {
                throw new RemoteException("Passenger not found: " + request.getPassengerId());
            }

            DriverService s2 = lookupDriverService();
            Driver driver = s2.getDriverById(request.getDriverId());
            if (driver == null) {
                throw new RemoteException("Driver not found: " + request.getDriverId());
            }

            RideMode mode = driver.isAvailable() ? RideMode.INSTANT : RideMode.SCHEDULED;
            if (mode == RideMode.SCHEDULED
                    && (request.getScheduledPickupTime() == null || request.getScheduledPickupTime().isBlank())) {
                throw new RemoteException("Desired pickup time is required for a scheduled ride.");
            }

            RideRequest canonical = new RideRequest();
            canonical.setPassengerId(passenger.getId());
            canonical.setPassengerName(passenger.getFullName());
            canonical.setPassengerPhone(passenger.getPhoneNumber());
            canonical.setPassengerEmail(passenger.getEmail());
            canonical.setDriverId(driver.getId());
            canonical.setDriverName(driver.getFullName());
            canonical.setDriverVehicleType(driver.getVehicleType());
            canonical.setRideType(request.getRideType());
            canonical.setRideMode(mode);
            canonical.setPassengerCount(request.getPassengerCount());
            canonical.setEstimatedPrice(request.getEstimatedPrice());
            canonical.setEstimatedTravelTimeMinutes(request.getEstimatedTravelTimeMinutes());
            canonical.setDistanceKm(request.getDistanceKm());
            canonical.setPickupLocation(request.getPickupLocation().trim());
            canonical.setScheduledPickupTime(mode == RideMode.SCHEDULED ? request.getScheduledPickupTime().trim() : "");

            RideRequest saved = store.createRide(canonical);
            System.out.println("[Server 3] bookRide(" + saved.getRideId() + ", "
                    + passenger.getId() + " -> " + driver.getId() + ", " + mode + ")");

            String summary = "Ride " + saved.getRideId() + " | Passenger: " + saved.getPassengerName()
                    + " | " + mode.getDisplayName() + " | Pickup: " + saved.getPickupLocation() + " | Status: Pending";
            try {
                s2.recordRideForDriver(driver.getId(), summary);
            } catch (RemoteException e) {
                System.err.println("[Server 3] Warning: failed to log ride on Server 2: " + e.getMessage());
            }
            return saved;
        } catch (RemoteException e) {
            throw e;
        } catch (IOException | RuntimeException e) {
            throw new RemoteException("Failed to book ride: " + e.getMessage(), e);
        }
    }

    @Override
    public List<RideRequest> getPassengerRideHistory(String passengerId) throws RemoteException {
        try {
            return store.getPassengerRideHistory(passengerId);
        } catch (IOException | RuntimeException e) {
            throw new RemoteException("Failed to load passenger ride history: " + e.getMessage(), e);
        }
    }

    @Override
    public RideRequest getLastRide(String passengerId) throws RemoteException {
        try {
            return store.getLastRide(passengerId);
        } catch (IOException | RuntimeException e) {
            throw new RemoteException("Failed to load last ride: " + e.getMessage(), e);
        }
    }

    @Override
    public List<RideRequest> getDriverRideRequests(String driverId) throws RemoteException {
        try {
            return store.getDriverRideRequests(driverId);
        } catch (IOException | RuntimeException e) {
            throw new RemoteException("Failed to load driver ride requests: " + e.getMessage(), e);
        }
    }

    @Override
    public List<RideRequest> getDriverRideHistory(String driverId) throws RemoteException {
        try {
            return store.getDriverRideHistory(driverId);
        } catch (IOException | RuntimeException e) {
            throw new RemoteException("Failed to load driver ride history: " + e.getMessage(), e);
        }
    }

    @Override
    public RideRequest updateRideStatus(String rideId, RideStatus newStatus) throws RemoteException {
        if (rideId == null || rideId.isBlank() || newStatus == null) {
            throw new RemoteException("Ride ID and target status are required.");
        }
        try {
            RideRequest current = store.getRideById(rideId);
            if (current == null) {
                throw new RemoteException("Ride not found: " + rideId);
            }
            validateTransition(current.getStatus(), newStatus);
            RideRequest updated = store.appendStatusChange(rideId, newStatus);
            System.out.println("[Server 3] updateRideStatus(" + rideId + ", "
                    + current.getStatus() + " -> " + newStatus + ")");

            String summary = "Ride " + updated.getRideId() + " | Passenger: " + updated.getPassengerName()
                    + " | Status updated to: " + newStatus.getDisplayName();
            try {
                lookupDriverService().recordRideForDriver(updated.getDriverId(), summary);
            } catch (RemoteException e) {
                System.err.println("[Server 3] Warning: failed to notify Server 2: " + e.getMessage());
            }
            return updated;
        } catch (RemoteException e) {
            throw e;
        } catch (IOException | RuntimeException e) {
            throw new RemoteException("Failed to update ride status: " + e.getMessage(), e);
        }
    }

    @Override
    public boolean submitPassengerFeedback(String rideId, FeedbackType feedback) throws RemoteException {
        return submitFeedback(rideId, feedback, true);
    }

    @Override
    public boolean submitDriverFeedback(String rideId, FeedbackType feedback) throws RemoteException {
        return submitFeedback(rideId, feedback, false);
    }

    private boolean submitFeedback(String rideId, FeedbackType feedback, boolean fromPassenger)
            throws RemoteException {
        if (rideId == null || rideId.isBlank() || feedback == null) {
            throw new RemoteException("Ride ID and feedback value are required.");
        }
        try {
            RideRequest current = store.getRideById(rideId);
            if (current == null) {
                throw new RemoteException("Ride not found: " + rideId);
            }
            if (current.getStatus() != RideStatus.COMPLETED) {
                throw new RemoteException("Feedback can only be submitted after ride completion.");
            }
            if (fromPassenger && current.getPassengerFeedback() != null) {
                throw new RemoteException("Passenger feedback has already been submitted for ride " + rideId + ".");
            }
            if (!fromPassenger && current.getDriverFeedback() != null) {
                throw new RemoteException("Driver feedback has already been submitted for ride " + rideId + ".");
            }

            // Check Server 2 is reachable before writing so dual-file sync stays consistent.
            DriverService s2 = lookupDriverService();
            RideRequest updated = store.appendFeedback(rideId, feedback, fromPassenger);
            String role = fromPassenger ? "Passenger" : "Driver";
            boolean synced = s2.addDriverFeedback(updated.getDriverId(), updated.getRideId(), feedback, role);
            System.out.println("[Server 3] submitFeedback(" + rideId + ", " + role + ", "
                    + feedback + ") -> S3 OK, S2=" + synced);
            if (!synced) {
                throw new RemoteException("Feedback saved on Server 3, but Server 2 could not record it.");
            }
            return true;
        } catch (RemoteException e) {
            throw e;
        } catch (IOException | RuntimeException e) {
            throw new RemoteException("Failed to submit feedback: " + e.getMessage(), e);
        }
    }

    private static void validateTransition(RideStatus current, RideStatus next) throws RemoteException {
        boolean allowed = switch (current) {
            case PENDING -> next == RideStatus.ACCEPTED || next == RideStatus.REJECTED;
            case ACCEPTED -> next == RideStatus.COMPLETED;
            case REJECTED, COMPLETED -> false;
        };
        if (!allowed) {
            throw new RemoteException("Invalid status transition from " + current + " to " + next + ".");
        }
    }

    public static void main(String[] args) {
        EnvConfig.applyRmiHostnameIfConfigured("SRV3_HOST");
        int port = args.length >= 1
                ? Integer.parseInt(args[0])
                : EnvConfig.getInt("SRV3_PORT", RideManagementService.DEFAULT_PORT);
        String driverHost = args.length >= 2 ? args[1] : EnvConfig.get("SRV2_HOST", "localhost");
        int driverPort = args.length >= 3
                ? Integer.parseInt(args[2])
                : EnvConfig.getInt("SRV2_PORT", DriverService.DEFAULT_PORT);
        int objectPort = port + 10;
        String dbDir = args.length >= 4 ? args[3] : "srv3_db";

        try {
            RideManagementServer server = new RideManagementServer(new RideStore(dbDir), driverHost, driverPort, objectPort);
            Registry registry = LocateRegistry.createRegistry(port);
            registry.rebind(SERVICE_NAME, server);

            String host = System.getProperty("java.rmi.server.hostname", "localhost");
            System.out.println("[Server 3] RideManagementService ready on " + host
                    + " (registry:" + port + ", object:" + objectPort
                    + ", db:" + dbDir + ", s2:" + driverHost + ":" + driverPort + ")");
        } catch (Exception e) {
            System.err.println("[Server 3] Failed to start: " + e.getMessage());
            e.printStackTrace();
            System.exit(1);
        }
    }
}
