package srv1;

import common.EnvConfig;
import common.RideOption;
import common.RideOptionService;
import common.RideType;

import java.io.IOException;
import java.rmi.RemoteException;
import java.rmi.registry.LocateRegistry;
import java.rmi.registry.Registry;
import java.rmi.server.UnicastRemoteObject;
import java.util.List;

/**
 * Server 1 (Ride Option Server): RMI endpoint + entry point.
 * Usage: {@code java -cp out srv1.RideOptionServer [registryPort] [dbDir]}
 */
public class RideOptionServer extends UnicastRemoteObject implements RideOptionService {
    private static final long serialVersionUID = 1L;
    private final transient RideOptionStore store;

    public RideOptionServer(RideOptionStore store, int objectPort) throws RemoteException {
        super(objectPort);
        this.store = store;
    }

    @Override
    public List<RideOption> getRideOptions(int passengerCount) throws RemoteException {
        if (passengerCount < 1) {
            throw new RemoteException("Passenger count must be at least 1.");
        }
        try {
            List<RideOption> options = store.getRideOptions(passengerCount);
            System.out.println("[Server 1] getRideOptions(pax=" + passengerCount + ") -> " + options.size() + " options");
            return options;
        } catch (IOException | RuntimeException e) {
            throw new RemoteException("Failed to load ride options: " + e.getMessage(), e);
        }
    }

    @Override
    public RideOption getRideOptionByType(RideType rideType, int passengerCount) throws RemoteException {
        if (rideType == null) {
            throw new RemoteException("Ride type is required.");
        }
        if (passengerCount < 1) {
            throw new RemoteException("Passenger count must be at least 1.");
        }
        try {
            RideOption option = store.getRideOptionByType(rideType, passengerCount);
            System.out.println("[Server 1] getRideOptionByType(" + rideType + ", pax=" + passengerCount
                    + ") -> " + (option == null ? "none" : option.getEstimatedPrice() + " DZD"));
            return option;
        } catch (IOException | RuntimeException e) {
            throw new RemoteException("Failed to load ride option " + rideType + ": " + e.getMessage(), e);
        }
    }

    public static void main(String[] args) {
        EnvConfig.applyRmiHostnameIfConfigured("SRV1_HOST");
        int port = args.length >= 1
                ? Integer.parseInt(args[0])
                : EnvConfig.getInt("SRV1_PORT", RideOptionService.DEFAULT_PORT);
        int objectPort = port + 10;
        String dbDir = args.length >= 2 ? args[1] : "srv1_db";

        try {
            RideOptionServer server = new RideOptionServer(new RideOptionStore(dbDir), objectPort);
            Registry registry = LocateRegistry.createRegistry(port);
            registry.rebind(SERVICE_NAME, server);

            String host = System.getProperty("java.rmi.server.hostname", "localhost");
            System.out.println("[Server 1] RideOptionService ready on " + host
                    + " (registry:" + port + ", object:" + objectPort + ", db:" + dbDir + ")");
        } catch (Exception e) {
            System.err.println("[Server 1] Failed to start: " + e.getMessage());
            e.printStackTrace();
            System.exit(1);
        }
    }
}
