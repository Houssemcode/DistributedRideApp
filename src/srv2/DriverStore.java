package srv2;

import common.Driver;
import common.FeedbackType;
import common.Helpers;
import common.RideOption;
import common.RideType;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Thread-safe append-only flat-file store for Server 2 ({@code srv2_db/drivers.txt} + {@code images/}).
 */
public class DriverStore {
    private static final String DELIMITER = "|";
    private static final int MIN_DRIVERS = 4;
    private static final int MAX_IMAGE_BYTES = 5 * 1024 * 1024;

    private final File driversFile;
    private final Path imagesRoot;

    public DriverStore(String dbDirectory) {
        File dir = new File(dbDirectory);
        if (!dir.exists() && !dir.mkdirs()) {
            throw new IllegalStateException("Could not create Server 2 DB directory: " + dir.getAbsolutePath());
        }
        File imagesDir = new File(dir, "images");
        if (!imagesDir.exists() && !imagesDir.mkdirs()) {
            throw new IllegalStateException("Could not create Server 2 images directory: " + imagesDir.getAbsolutePath());
        }
        this.imagesRoot = imagesDir.toPath().toAbsolutePath().normalize();
        this.driversFile = new File(dir, "drivers.txt");
        ensureFileExists();
    }

    private synchronized void ensureFileExists() {
        if (driversFile.exists()) {
            return;
        }
        try (BufferedWriter w = new BufferedWriter(new FileWriter(driversFile, true))) {
            w.write("# DRIVER|id|firstName|familyName|phone|email|passwordHash|wilaya|vehicleType|rideType|maxPassengers|etaMinutes|available|imageName");
            w.newLine();
            w.write("# AVAILABILITY|driverId|available|timestamp");
            w.newLine();
            w.write("# RIDE|driverId|rideSummary|timestamp");
            w.newLine();
            w.write("# FEEDBACK|driverId|rideId|sourceRole|feedback|timestamp");
            w.newLine();
        } catch (IOException e) {
            throw new IllegalStateException("Failed to initialize " + driversFile.getPath(), e);
        }
    }

    private synchronized Map<String, Driver> loadDriversMap() throws IOException {
        Map<String, Driver> drivers = new LinkedHashMap<>();
        try (BufferedReader r = new BufferedReader(new FileReader(driversFile))) {
            String line;
            while ((line = r.readLine()) != null) {
                String trimmed = line.trim();
                if (trimmed.isEmpty() || trimmed.startsWith("#")) {
                    continue;
                }
                String[] parts = trimmed.split("\\|", -1);
                switch (parts[0].trim()) {
                    case "DRIVER" -> {
                        if (parts.length >= 14) {
                            Driver d = new Driver();
                            d.setId(parts[1].trim());
                            d.setFirstName(parts[2].trim());
                            d.setFamilyName(parts[3].trim());
                            d.setPhoneNumber(parts[4].trim());
                            d.setEmail(parts[5].trim());
                            d.setPassword(parts[6].trim());
                            d.setWilaya(parts[7].trim());
                            d.setVehicleType(parts[8].trim());
                            d.setRideType(Helpers.parseEnum(RideType.class, parts[9]));
                            d.setMaxPassengers(Integer.parseInt(parts[10].trim()));
                            d.setEstimatedArrivalMinutes(Integer.parseInt(parts[11].trim()));
                            d.setAvailable(Boolean.parseBoolean(parts[12].trim()));
                            d.setProfilePictureName(parts[13].trim());
                            drivers.put(d.getId(), d);
                        }
                    }
                    case "AVAILABILITY" -> {
                        Driver d = parts.length >= 3 ? drivers.get(parts[1].trim()) : null;
                        if (d != null) {
                            d.setAvailable(Boolean.parseBoolean(parts[2].trim()));
                        }
                    }
                    case "RIDE" -> {
                        Driver d = parts.length >= 4 ? drivers.get(parts[1].trim()) : null;
                        if (d != null) {
                            d.addRideHistoryEntry("[" + parts[3].trim() + "] " + parts[2].trim());
                        }
                    }
                    case "FEEDBACK" -> {
                        Driver d = parts.length >= 6 ? drivers.get(parts[1].trim()) : null;
                        if (d != null) {
                            d.addFeedbackEntry("[" + parts[5].trim() + "] Ride " + parts[2].trim()
                                    + " (" + parts[3].trim() + "): " + parts[4].trim());
                        }
                    }
                    default -> {
                        // Ignore unknown record types
                    }
                }
            }
        }
        return drivers;
    }

    public synchronized Driver registerDriver(Driver input) throws IOException {
        Map<String, Driver> existing = loadDriversMap();
        String firstName = Helpers.requireText(input.getFirstName(), "First name");
        String familyName = Helpers.requireText(input.getFamilyName(), "Family name");
        String phone = Helpers.requireText(input.getPhoneNumber(), "Phone number");
        String email = Helpers.requireText(input.getEmail(), "Email");
        String password = Helpers.requireText(input.getPassword(), "Password");
        String wilaya = Helpers.requireText(input.getWilaya(), "Wilaya");
        String vehicle = Helpers.requireText(input.getVehicleType(), "Vehicle type");

        for (Driver d : existing.values()) {
            if (phone.equals(d.getPhoneNumber())) {
                throw new IllegalArgumentException("A driver with this phone number is already registered.");
            }
            if (email.equalsIgnoreCase(d.getEmail())) {
                throw new IllegalArgumentException("A driver with this email is already registered.");
            }
        }

        String id = Helpers.nextId(existing.keySet(), "D-");
        RideType rideType = input.getRideType() == null ? RideType.STANDARD : input.getRideType();
        int maxPax = input.getMaxPassengers() > 0 ? input.getMaxPassengers() : 4;
        int eta = Math.max(1, input.getEstimatedArrivalMinutes());
        boolean available = input.isAvailable();

        String savedImage = "";
        byte[] picture = input.getProfilePicture();
        if (picture != null && picture.length > 0) {
            if (picture.length > MAX_IMAGE_BYTES) {
                throw new IllegalArgumentException("Profile picture exceeds maximum size of 5 MB.");
            }
            savedImage = buildImageFilename(input.getProfilePictureName(), id);
            Files.write(resolveImagePath(savedImage), picture);
        }

        appendLine(String.join(DELIMITER,
                "DRIVER", id, Helpers.sanitize(firstName), Helpers.sanitize(familyName),
                Helpers.sanitize(phone), Helpers.sanitize(email), Helpers.sha256(password),
                Helpers.sanitize(wilaya), Helpers.sanitize(vehicle), rideType.name(),
                String.valueOf(maxPax), String.valueOf(eta), String.valueOf(available), savedImage
        ));

        Driver saved = new Driver();
        saved.setId(id);
        saved.setFirstName(firstName);
        saved.setFamilyName(familyName);
        saved.setPhoneNumber(phone);
        saved.setEmail(email);
        saved.setWilaya(wilaya);
        saved.setVehicleType(vehicle);
        saved.setRideType(rideType);
        saved.setMaxPassengers(maxPax);
        saved.setEstimatedArrivalMinutes(eta);
        saved.setAvailable(available);
        saved.setProfilePictureName(savedImage);
        saved.setProfilePicture(picture);
        return saved;
    }

    public synchronized Driver authenticateDriver(String identifier, String password) throws IOException {
        if (identifier == null || identifier.isBlank() || password == null || password.isEmpty()) {
            return null;
        }
        String needle = identifier.trim();
        for (Driver d : loadDriversMap().values()) {
            if (needle.equals(d.getPhoneNumber()) || needle.equalsIgnoreCase(d.getEmail())) {
                return Helpers.matchesHash(password, d.getPassword()) ? withImage(d) : null;
            }
        }
        return null;
    }

    public synchronized List<Driver> getAvailableDrivers(RideOption selectedOption) throws IOException {
        Comparator<Driver> order = Comparator
                .comparing(Driver::isAvailable).reversed()
                .thenComparingInt(Driver::getEstimatedArrivalMinutes)
                .thenComparing(Driver::getId);

        RideType preferred = selectedOption == null ? null : selectedOption.getRideType();
        int desiredPax = (selectedOption == null || selectedOption.getPassengerCount() < 1)
                ? 1 : selectedOption.getPassengerCount();

        List<Driver> exact = new ArrayList<>();
        List<Driver> sameCap = new ArrayList<>();
        List<Driver> others = new ArrayList<>();
        for (Driver d : loadDriversMap().values()) {
            boolean typeOk = preferred == null || d.getRideType() == preferred;
            boolean capOk = d.getMaxPassengers() >= desiredPax;
            if (typeOk && capOk) {
                exact.add(d);
            } else if (capOk) {
                sameCap.add(d);
            } else {
                others.add(d);
            }
        }

        exact.sort(order);
        sameCap.sort(order);
        others.sort(order);

        List<Driver> picked = new ArrayList<>(exact);
        fillUpToMin(picked, sameCap);
        fillUpToMin(picked, others);

        List<Driver> result = new ArrayList<>(picked.size());
        for (Driver d : picked) {
            result.add(withImage(d));
        }
        return result;
    }

    private static void fillUpToMin(List<Driver> target, List<Driver> source) {
        for (Driver d : source) {
            if (target.size() >= MIN_DRIVERS) {
                break;
            }
            target.add(d);
        }
    }

    public synchronized Driver getDriverById(String driverId) throws IOException {
        if (driverId == null || driverId.isBlank()) {
            return null;
        }
        Driver d = loadDriversMap().get(driverId.trim());
        return d == null ? null : withImage(d);
    }

    public synchronized boolean updateDriverAvailability(String driverId, boolean available) throws IOException {
        if (driverId == null || driverId.isBlank() || !loadDriversMap().containsKey(driverId.trim())) {
            return false;
        }
        appendLine(String.join(DELIMITER, "AVAILABILITY", Helpers.sanitize(driverId), String.valueOf(available), Helpers.now()));
        return true;
    }

    public synchronized boolean recordRideForDriver(String driverId, String rideSummary) throws IOException {
        if (driverId == null || driverId.isBlank() || rideSummary == null || rideSummary.isBlank()
                || !loadDriversMap().containsKey(driverId.trim())) {
            return false;
        }
        appendLine(String.join(DELIMITER, "RIDE", Helpers.sanitize(driverId), Helpers.sanitize(rideSummary), Helpers.now()));
        return true;
    }

    public synchronized boolean addDriverFeedback(String driverId, String rideId, FeedbackType feedback, String sourceRole)
            throws IOException {
        if (driverId == null || driverId.isBlank() || feedback == null
                || !loadDriversMap().containsKey(driverId.trim())) {
            return false;
        }
        String safeRide = (rideId == null || rideId.isBlank()) ? "N/A" : Helpers.sanitize(rideId);
        String safeRole = (sourceRole == null || sourceRole.isBlank()) ? "Unknown" : Helpers.sanitize(sourceRole);
        appendLine(String.join(DELIMITER,
                "FEEDBACK", Helpers.sanitize(driverId), safeRide, safeRole, feedback.getDisplayName(), Helpers.now()));
        return true;
    }

    private void appendLine(String line) throws IOException {
        try (BufferedWriter w = new BufferedWriter(new FileWriter(driversFile, true))) {
            w.write(line);
            w.newLine();
        }
    }

    private Driver withImage(Driver d) {
        Driver copy = d.withoutPassword();
        String name = d.getProfilePictureName();
        if (name == null || name.isBlank()) {
            return copy;
        }
        try {
            Path target = resolveImagePath(name);
            if (Files.isRegularFile(target)) {
                copy.setProfilePicture(Files.readAllBytes(target));
            } else {
                System.err.println("[Server 2] Warning: missing image " + target);
            }
        } catch (IOException | IllegalArgumentException e) {
            System.err.println("[Server 2] Warning: cannot read image '" + name + "': " + e.getMessage());
        }
        return copy;
    }

    private Path resolveImagePath(String imageName) {
        String baseName = Path.of(imageName).getFileName().toString();
        Path resolved = imagesRoot.resolve(baseName).normalize();
        if (!resolved.startsWith(imagesRoot)) {
            throw new IllegalArgumentException("Invalid profile picture filename.");
        }
        return resolved;
    }

    private static String buildImageFilename(String originalName, String driverId) {
        String ext = ".png";
        if (originalName != null && !originalName.isBlank()) {
            String lower = Path.of(originalName).getFileName().toString().toLowerCase(Locale.ROOT);
            if (lower.endsWith(".jpeg")) {
                ext = ".jpeg";
            } else if (lower.endsWith(".jpg")) {
                ext = ".jpg";
            }
        }
        return driverId.toLowerCase(Locale.ROOT).replace('-', '_') + ext;
    }
}
