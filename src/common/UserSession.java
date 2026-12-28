package common;

import java.io.Serializable;

/**
 * Authenticated user returned by Server 3 login (passwords stripped).
 */
public class UserSession implements Serializable {
    private static final long serialVersionUID = 1L;

    private UserRole role;
    private Passenger passenger;
    private Driver driver;

    public UserSession() {
    }

    public static UserSession forPassenger(Passenger passenger) {
        UserSession session = new UserSession();
        session.setRole(UserRole.PASSENGER);
        session.setPassenger(passenger);
        return session;
    }

    public static UserSession forDriver(Driver driver) {
        UserSession session = new UserSession();
        session.setRole(UserRole.DRIVER);
        session.setDriver(driver);
        return session;
    }

    public UserRole getRole() {
        return role;
    }

    public void setRole(UserRole role) {
        this.role = role;
    }

    public Passenger getPassenger() {
        return passenger;
    }

    public void setPassenger(Passenger passenger) {
        this.passenger = passenger == null ? null : passenger.withoutPassword();
    }

    public Driver getDriver() {
        return driver;
    }

    public void setDriver(Driver driver) {
        this.driver = driver == null ? null : driver.withoutPassword();
    }

    public String getUserId() {
        if (role == UserRole.PASSENGER && passenger != null) {
            return passenger.getId();
        }
        if (role == UserRole.DRIVER && driver != null) {
            return driver.getId();
        }
        return null;
    }

    public String getFullName() {
        if (role == UserRole.PASSENGER && passenger != null) {
            return passenger.getFullName();
        }
        if (role == UserRole.DRIVER && driver != null) {
            return driver.getFullName();
        }
        return "";
    }

    public String getPhoneNumber() {
        if (role == UserRole.PASSENGER && passenger != null) {
            return passenger.getPhoneNumber();
        }
        if (role == UserRole.DRIVER && driver != null) {
            return driver.getPhoneNumber();
        }
        return "";
    }
}
