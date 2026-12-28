package srv3;

import common.FeedbackType;
import common.Helpers;
import common.Passenger;
import common.RideMode;
import common.RideRequest;
import common.RideStatus;
import common.RideType;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Thread-safe append-only flat-file store for Server 3 ({@code srv3_db/}):
 * <ul>
 *   <li>{@code clients_auth.txt} — passenger accounts and feedback events</li>
 *   <li>{@code rides.txt} — ride records, status transitions, and feedback events</li>
 *   <li>{@code clients_rides.txt} — exact 7-field {@code Client N:} blocks from the project spec</li>
 * </ul>
 */
public class RideStore {
    private static final String DELIMITER = "|";

    private final File clientsAuthFile;
    private final File ridesFile;
    private final File clientsRidesFile;

    public RideStore(String dbDirectory) {
        File dir = new File(dbDirectory);
        if (!dir.exists() && !dir.mkdirs()) {
            throw new IllegalStateException("Could not create Server 3 DB directory: " + dir.getAbsolutePath());
        }
        this.clientsAuthFile = new File(dir, "clients_auth.txt");
        this.ridesFile = new File(dir, "rides.txt");
        this.clientsRidesFile = new File(dir, "clients_rides.txt");
        ensureFile(clientsAuthFile,
                "# PASSENGER|id|firstName|familyName|phone|email|passwordHash|wilaya\n"
                        + "# FEEDBACK|passengerId|rideId|sourceRole|feedback|timestamp");
        ensureFile(ridesFile,
                "# RIDE|rideId|passengerId|passengerName|passengerPhone|passengerEmail|driverId|driverName|driverVehicleType|rideType|rideMode|status|passengerCount|estimatedPrice|estimatedTravelTimeMinutes|distanceKm|pickupLocation|scheduledPickupTime|createdAt|passengerFeedback|driverFeedback\n"
                        + "# STATUS|rideId|newStatus|timestamp\n"
                        + "# P_FEEDBACK|rideId|feedback|timestamp\n"
                        + "# D_FEEDBACK|rideId|feedback|timestamp");
        ensureFile(clientsRidesFile,
                "# Append-only Client N: blocks matching project spec (new block appended on booking and on feedback).");
    }

    private synchronized void ensureFile(File file, String header) {
        if (file.exists()) {
            return;
        }
        try (BufferedWriter w = new BufferedWriter(new FileWriter(file, true))) {
            w.write(header);
            w.newLine();
        } catch (IOException e) {
            throw new IllegalStateException("Failed to initialize " + file.getPath(), e);
        }
    }

    private synchronized Map<String, Passenger> loadPassengersMap() throws IOException {
        Map<String, Passenger> passengers = new LinkedHashMap<>();
        try (BufferedReader r = new BufferedReader(new FileReader(clientsAuthFile))) {
            String line;
            while ((line = r.readLine()) != null) {
                String trimmed = line.trim();
                if (trimmed.isEmpty() || trimmed.startsWith("#")) {
                    continue;
                }
                String[] parts = trimmed.split("\\|", -1);
                switch (parts[0].trim()) {
                    case "PASSENGER" -> {
                        if (parts.length >= 8) {
                            Passenger p = new Passenger();
                            p.setId(parts[1].trim());
                            p.setFirstName(parts[2].trim());
                            p.setFamilyName(parts[3].trim());
                            p.setPhoneNumber(parts[4].trim());
                            p.setEmail(parts[5].trim());
                            p.setPassword(parts[6].trim());
                            p.setWilaya(parts[7].trim());
                            passengers.put(p.getId(), p);
                        }
                    }
                    case "FEEDBACK" -> {
                        Passenger p = parts.length >= 6 ? passengers.get(parts[1].trim()) : null;
                        if (p != null) {
                            p.addFeedbackEntry("[" + parts[5].trim() + "] Ride " + parts[2].trim()
                                    + " (" + parts[3].trim() + "): " + parts[4].trim());
                        }
                    }
                    default -> {
                        // Ignore unknown record types
                    }
                }
            }
        }
        return passengers;
    }

    private synchronized Map<String, RideRequest> loadRidesMap() throws IOException {
        Map<String, RideRequest> rides = new LinkedHashMap<>();
        try (BufferedReader r = new BufferedReader(new FileReader(ridesFile))) {
            String line;
            while ((line = r.readLine()) != null) {
                String trimmed = line.trim();
                if (trimmed.isEmpty() || trimmed.startsWith("#")) {
                    continue;
                }
                String[] parts = trimmed.split("\\|", -1);
                switch (parts[0].trim()) {
                    case "RIDE" -> {
                        if (parts.length >= 21) {
                            RideRequest req = new RideRequest();
                            req.setRideId(parts[1].trim());
                            req.setPassengerId(parts[2].trim());
                            req.setPassengerName(parts[3].trim());
                            req.setPassengerPhone(parts[4].trim());
                            req.setPassengerEmail(parts[5].trim());
                            req.setDriverId(parts[6].trim());
                            req.setDriverName(parts[7].trim());
                            req.setDriverVehicleType(parts[8].trim());
                            req.setRideType(Helpers.parseEnum(RideType.class, parts[9]));
                            req.setRideMode(Helpers.parseEnum(RideMode.class, parts[10]));
                            req.setStatus(Helpers.parseEnum(RideStatus.class, parts[11]));
                            req.setPassengerCount(Integer.parseInt(parts[12].trim()));
                            req.setEstimatedPrice(Double.parseDouble(parts[13].trim()));
                            req.setEstimatedTravelTimeMinutes(Integer.parseInt(parts[14].trim()));
                            req.setDistanceKm(Double.parseDouble(parts[15].trim()));
                            req.setPickupLocation(parts[16].trim());
                            req.setScheduledPickupTime(parts[17].trim());
                            req.setCreatedAt(parts[18].trim());
                            req.setPassengerFeedback(Helpers.parseOptionalEnum(FeedbackType.class, parts[19]));
                            req.setDriverFeedback(Helpers.parseOptionalEnum(FeedbackType.class, parts[20]));
                            rides.put(req.getRideId(), req);
                        }
                    }
                    case "STATUS" -> {
                        RideRequest req = parts.length >= 3 ? rides.get(parts[1].trim()) : null;
                        if (req != null) {
                            req.setStatus(Helpers.parseEnum(RideStatus.class, parts[2]));
                        }
                    }
                    case "P_FEEDBACK" -> {
                        RideRequest req = parts.length >= 3 ? rides.get(parts[1].trim()) : null;
                        if (req != null) {
                            req.setPassengerFeedback(Helpers.parseEnum(FeedbackType.class, parts[2]));
                        }
                    }
                    case "D_FEEDBACK" -> {
                        RideRequest req = parts.length >= 3 ? rides.get(parts[1].trim()) : null;
                        if (req != null) {
                            req.setDriverFeedback(Helpers.parseEnum(FeedbackType.class, parts[2]));
                        }
                    }
                    default -> {
                        // Ignore unknown record types
                    }
                }
            }
        }
        return rides;
    }

    public synchronized Passenger registerPassenger(Passenger input) throws IOException {
        Map<String, Passenger> existing = loadPassengersMap();
        String firstName = Helpers.requireText(input.getFirstName(), "First name");
        String familyName = Helpers.requireText(input.getFamilyName(), "Family name");
        String phone = Helpers.requireText(input.getPhoneNumber(), "Phone number");
        String email = Helpers.requireText(input.getEmail(), "Email");
        String password = Helpers.requireText(input.getPassword(), "Password");
        String wilaya = Helpers.requireText(input.getWilaya(), "Wilaya");

        for (Passenger p : existing.values()) {
            if (phone.equals(p.getPhoneNumber())) {
                throw new IllegalArgumentException("A passenger with this phone number is already registered.");
            }
            if (email.equalsIgnoreCase(p.getEmail())) {
                throw new IllegalArgumentException("A passenger with this email is already registered.");
            }
        }

        String id = Helpers.nextId(existing.keySet(), "P-");
        appendLine(clientsAuthFile, String.join(DELIMITER,
                "PASSENGER", id, Helpers.sanitize(firstName), Helpers.sanitize(familyName),
                Helpers.sanitize(phone), Helpers.sanitize(email), Helpers.sha256(password),
                Helpers.sanitize(wilaya)
        ));

        Passenger saved = new Passenger();
        saved.setId(id);
        saved.setFirstName(firstName);
        saved.setFamilyName(familyName);
        saved.setPhoneNumber(phone);
        saved.setEmail(email);
        saved.setWilaya(wilaya);
        return saved;
    }

    public synchronized Passenger authenticatePassenger(String identifier, String password) throws IOException {
        if (identifier == null || identifier.isBlank() || password == null || password.isEmpty()) {
            return null;
        }
        String needle = identifier.trim();
        for (Passenger p : loadPassengersMap().values()) {
            if (needle.equals(p.getPhoneNumber()) || needle.equalsIgnoreCase(p.getEmail())) {
                return Helpers.matchesHash(password, p.getPassword()) ? p.withoutPassword() : null;
            }
        }
        return null;
    }

    public synchronized Passenger getPassengerById(String passengerId) throws IOException {
        if (passengerId == null || passengerId.isBlank()) {
            return null;
        }
        Passenger p = loadPassengersMap().get(passengerId.trim());
        return p == null ? null : p.withoutPassword();
    }

    public synchronized RideRequest createRide(RideRequest request) throws IOException {
        String rideId = Helpers.nextId(loadRidesMap().keySet(), "R-");
        request.setRideId(rideId);
        request.setStatus(RideStatus.PENDING);
        request.setPassengerCount(Math.max(1, request.getPassengerCount()));
        request.setScheduledPickupTime(Helpers.nullSafe(request.getScheduledPickupTime()));
        request.setCreatedAt(Helpers.now());
        request.setPassengerFeedback(null);
        request.setDriverFeedback(null);

        appendLine(ridesFile, String.join(DELIMITER,
                "RIDE", rideId, Helpers.sanitize(request.getPassengerId()),
                Helpers.sanitize(request.getPassengerName()), Helpers.sanitize(request.getPassengerPhone()),
                Helpers.sanitize(request.getPassengerEmail()), Helpers.sanitize(request.getDriverId()),
                Helpers.sanitize(request.getDriverName()), Helpers.sanitize(request.getDriverVehicleType()),
                request.getRideType().name(), request.getRideMode().name(), request.getStatus().name(),
                String.valueOf(request.getPassengerCount()), String.valueOf(request.getEstimatedPrice()),
                String.valueOf(request.getEstimatedTravelTimeMinutes()), String.valueOf(request.getDistanceKm()),
                Helpers.sanitize(request.getPickupLocation()), Helpers.sanitize(request.getScheduledPickupTime()),
                request.getCreatedAt(), "", ""
        ));

        appendClientRideBlock(request, "Pending");
        return request;
    }

    public synchronized RideRequest getRideById(String rideId) throws IOException {
        return (rideId == null || rideId.isBlank()) ? null : loadRidesMap().get(rideId.trim());
    }

    public synchronized List<RideRequest> getPassengerRideHistory(String passengerId) throws IOException {
        List<RideRequest> result = new ArrayList<>();
        if (passengerId == null || passengerId.isBlank()) {
            return result;
        }
        String target = passengerId.trim();
        for (RideRequest r : loadRidesMap().values()) {
            if (target.equals(r.getPassengerId())) {
                result.add(r);
            }
        }
        return result;
    }

    public synchronized RideRequest getLastRide(String passengerId) throws IOException {
        List<RideRequest> history = getPassengerRideHistory(passengerId);
        return history.isEmpty() ? null : history.get(history.size() - 1);
    }

    public synchronized List<RideRequest> getDriverRideRequests(String driverId) throws IOException {
        List<RideRequest> result = new ArrayList<>();
        if (driverId == null || driverId.isBlank()) {
            return result;
        }
        String target = driverId.trim();
        for (RideRequest r : loadRidesMap().values()) {
            if (target.equals(r.getDriverId()) && r.getStatus() == RideStatus.PENDING) {
                result.add(r);
            }
        }
        return result;
    }

    public synchronized List<RideRequest> getDriverRideHistory(String driverId) throws IOException {
        List<RideRequest> result = new ArrayList<>();
        if (driverId == null || driverId.isBlank()) {
            return result;
        }
        String target = driverId.trim();
        for (RideRequest r : loadRidesMap().values()) {
            if (target.equals(r.getDriverId())) {
                result.add(r);
            }
        }
        return result;
    }

    public synchronized RideRequest appendStatusChange(String rideId, RideStatus newStatus) throws IOException {
        RideRequest ride = loadRidesMap().get(rideId.trim());
        if (ride == null) {
            return null;
        }
        appendLine(ridesFile, String.join(DELIMITER, "STATUS", ride.getRideId(), newStatus.name(), Helpers.now()));
        ride.setStatus(newStatus);
        return ride;
    }

    public synchronized RideRequest appendFeedback(String rideId, FeedbackType feedback, boolean fromPassenger)
            throws IOException {
        RideRequest ride = loadRidesMap().get(rideId.trim());
        if (ride == null) {
            return null;
        }
        String tag = fromPassenger ? "P_FEEDBACK" : "D_FEEDBACK";
        String role = fromPassenger ? "Passenger" : "Driver";
        String ts = Helpers.now();

        appendLine(ridesFile, String.join(DELIMITER, tag, ride.getRideId(), feedback.name(), ts));
        appendLine(clientsAuthFile, String.join(DELIMITER,
                "FEEDBACK", ride.getPassengerId(), ride.getRideId(), role, feedback.getDisplayName(), ts));
        appendClientRideBlock(ride, feedback.getDisplayName());

        if (fromPassenger) {
            ride.setPassengerFeedback(feedback);
        } else {
            ride.setDriverFeedback(feedback);
        }
        return ride;
    }

    /**
     * Appends an exact 7-field {@code Client N:} block matching {@code final Project 2026.pdf}.
     */
    private synchronized void appendClientRideBlock(RideRequest ride, String feedbackValue) throws IOException {
        int nextNum = getLastClientBlockNumber() + 1;
        try (BufferedWriter w = new BufferedWriter(new FileWriter(clientsRidesFile, true))) {
            w.write("Client " + nextNum + ":\n"
                    + "Full Name: " + Helpers.nullSafe(ride.getPassengerName()) + "\n"
                    + "Phone Number: " + Helpers.nullSafe(ride.getPassengerPhone()) + "\n"
                    + "Email: " + Helpers.nullSafe(ride.getPassengerEmail()) + "\n"
                    + "Selected Driver: " + Helpers.nullSafe(ride.getDriverName()) + "\n"
                    + "Ride Type: " + ride.getRideType().getDisplayName() + "\n"
                    + "Ride Mode: " + ride.getRideMode().getDisplayName() + "\n"
                    + "Feedback: " + Helpers.nullSafe(feedbackValue) + "\n\n");
        }
    }

    private synchronized int getLastClientBlockNumber() throws IOException {
        int max = 0;
        try (BufferedReader r = new BufferedReader(new FileReader(clientsRidesFile))) {
            String line;
            while ((line = r.readLine()) != null) {
                String trimmed = line.trim();
                if (trimmed.startsWith("Client ") && trimmed.endsWith(":")) {
                    try {
                        max = Math.max(max, Integer.parseInt(trimmed.substring(7, trimmed.length() - 1).trim()));
                    } catch (NumberFormatException ignored) {
                        // Ignore non-numeric headers
                    }
                }
            }
        }
        return max;
    }

    private static void appendLine(File file, String line) throws IOException {
        try (BufferedWriter w = new BufferedWriter(new FileWriter(file, true))) {
            w.write(line);
            w.newLine();
        }
    }
}
