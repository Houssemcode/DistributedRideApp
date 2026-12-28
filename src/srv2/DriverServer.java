package srv2;

import common.Driver;
import common.DriverService;
import common.EnvConfig;
import common.FeedbackType;
import common.RideOption;

import java.io.IOException;
import java.rmi.RemoteException;
import java.rmi.registry.LocateRegistry;
import java.rmi.registry.Registry;
import java.rmi.server.UnicastRemoteObject;
import java.util.List;

/**
 * Server 2 (Driver Information Server): RMI endpoint + entry point.
 * Usage: {@code java -cp out srv2.DriverServer [registryPort] [dbDir]}
 */
public class DriverServer extends UnicastRemoteObject implements DriverService {
    private static final long serialVersionUID = 1L;
    private final transient DriverStore store;

    public DriverServer(DriverStore store, int objectPort) throws RemoteException {
        super(objectPort);
        this.store = store;
    }

    @Override
    public Driver registerDriver(Driver driver) throws RemoteException {
        if (driver == null) {
            throw new RemoteException("Driver data is required.");
        }
        try {
            Driver saved = store.registerDriver(driver);
            System.out.println("[Server 2] registerDriver(" + saved.getId() + ", " + saved.getFullName() + ")");
            return saved;
        } catch (IOException | RuntimeException e) {
            throw new RemoteException("Failed to register driver: " + e.getMessage(), e);
        }
    }

    @Override
    public Driver authenticateDriver(String identifier, String password) throws RemoteException {
        try {
            Driver d = store.authenticateDriver(identifier, password);
            System.out.println("[Server 2] authenticateDriver(" + identifier + ") -> "
                    + (d == null ? "invalid" : d.getId()));
            return d;
        } catch (IOException | RuntimeException e) {
            throw new RemoteException("Failed to authenticate driver: " + e.getMessage(), e);
        }
    }

    @Override
    public List<Driver> getAvailableDrivers(RideOption selectedOption) throws RemoteException {
        try {
            List<Driver> drivers = store.getAvailableDrivers(selectedOption);
            String tier = selectedOption == null ? "ANY" : selectedOption.getRideType().name();
            int pax = selectedOption == null ? 1 : selectedOption.getPassengerCount();
            System.out.println("[Server 2] getAvailableDrivers(" + tier + ", pax=" + pax
                    + ") -> " + drivers.size() + " drivers");
            return drivers;
        } catch (IOException | RuntimeException e) {
            throw new RemoteException("Failed to retrieve available drivers: " + e.getMessage(), e);
        }
    }

    @Override
    public Driver getDriverById(String driverId) throws RemoteException {
        try {
            Driver d = store.getDriverById(driverId);
            System.out.println("[Server 2] getDriverById(" + driverId + ") -> "
                    + (d == null ? "not found" : d.getAvailabilityStatus()));
            return d;
        } catch (IOException | RuntimeException e) {
            throw new RemoteException("Failed to retrieve driver: " + e.getMessage(), e);
        }
    }

    @Override
    public boolean updateDriverAvailability(String driverId, boolean available) throws RemoteException {
        try {
            boolean ok = store.updateDriverAvailability(driverId, available);
            System.out.println("[Server 2] updateDriverAvailability(" + driverId + ", " + available + ") -> " + ok);
            return ok;
        } catch (IOException | RuntimeException e) {
            throw new RemoteException("Failed to update driver availability: " + e.getMessage(), e);
        }
    }

    @Override
    public boolean recordRideForDriver(String driverId, String rideSummary) throws RemoteException {
        try {
            boolean ok = store.recordRideForDriver(driverId, rideSummary);
            System.out.println("[Server 2] recordRideForDriver(" + driverId + ") -> " + ok);
            return ok;
        } catch (IOException | RuntimeException e) {
            throw new RemoteException("Failed to record ride for driver: " + e.getMessage(), e);
        }
    }

    @Override
    public boolean addDriverFeedback(String driverId, String rideId, FeedbackType feedback, String sourceRole)
            throws RemoteException {
        try {
            boolean ok = store.addDriverFeedback(driverId, rideId, feedback, sourceRole);
            System.out.println("[Server 2] addDriverFeedback(" + driverId + ", " + rideId
                    + ", " + sourceRole + ", " + feedback + ") -> " + ok);
            return ok;
        } catch (IOException | RuntimeException e) {
            throw new RemoteException("Failed to save driver feedback: " + e.getMessage(), e);
        }
    }

    public static void main(String[] args) {
        EnvConfig.applyRmiHostnameIfConfigured("SRV2_HOST");
        int port = args.length >= 1
                ? Integer.parseInt(args[0])
                : EnvConfig.getInt("SRV2_PORT", DriverService.DEFAULT_PORT);
        int objectPort = port + 10;
        String dbDir = args.length >= 2 ? args[1] : "srv2_db";

        try {
            DriverServer server = new DriverServer(new DriverStore(dbDir), objectPort);
            Registry registry = LocateRegistry.createRegistry(port);
            registry.rebind(SERVICE_NAME, server);

            String host = System.getProperty("java.rmi.server.hostname", "localhost");
            System.out.println("[Server 2] DriverService ready on " + host
                    + " (registry:" + port + ", object:" + objectPort + ", db:" + dbDir + ")");
        } catch (Exception e) {
            System.err.println("[Server 2] Failed to start: " + e.getMessage());
            e.printStackTrace();
            System.exit(1);
        }
    }
}
