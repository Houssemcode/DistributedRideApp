package common;

import java.rmi.Remote;
import java.rmi.RemoteException;
import java.util.List;

/**
 * Remote interface for Server 1 (Ride Option Server).
 * Registry port: 1099 | Exported object port: 1109.
 */
public interface RideOptionService extends Remote {
    String SERVICE_NAME = "RideOptionService";
    int DEFAULT_PORT = 1099;

    List<RideOption> getRideOptions(int passengerCount) throws RemoteException;

    RideOption getRideOptionByType(RideType rideType, int passengerCount) throws RemoteException;
}
