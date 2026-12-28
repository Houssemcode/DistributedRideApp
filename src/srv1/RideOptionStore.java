package srv1;

import common.RideOption;
import common.RideType;
import common.Helpers;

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
 * Thread-safe flat-file store for Server 1 ({@code srv1_db/ride_options.txt}).
 * Format: {@code rideType|basePrice|baseTravelTimeMinutes|distanceKm|maxPassengers|perExtraPassengerFee|description}
 */
public class RideOptionStore {
    private final File optionsFile;

    public RideOptionStore(String dbDirectory) {
        File dir = new File(dbDirectory);
        if (!dir.exists() && !dir.mkdirs()) {
            throw new IllegalStateException("Could not create Server 1 DB directory: " + dir.getAbsolutePath());
        }
        this.optionsFile = new File(dir, "ride_options.txt");
        ensureFileExists();
    }

    private synchronized void ensureFileExists() {
        if (optionsFile.exists()) {
            return;
        }
        try (BufferedWriter w = new BufferedWriter(new FileWriter(optionsFile, true))) {
            w.write("# rideType|basePrice|baseTravelTimeMinutes|distanceKm|maxPassengers|perExtraPassengerFee|description");
            w.newLine();
            w.write("STANDARD|350.0|18|8.5|6|40.0|Comfortable everyday ride at an affordable fare");
            w.newLine();
            w.write("PREMIUM|650.0|15|8.5|6|75.0|Higher-tier vehicle with priority pickup and extra comfort");
            w.newLine();
        } catch (IOException e) {
            throw new IllegalStateException("Failed to initialize " + optionsFile.getPath(), e);
        }
    }

    private synchronized Map<RideType, RideOption> loadForPassengers(int passengerCount) throws IOException {
        int safeCount = Math.max(1, passengerCount);
        Map<RideType, RideOption> options = new LinkedHashMap<>();
        try (BufferedReader r = new BufferedReader(new FileReader(optionsFile))) {
            String line;
            while ((line = r.readLine()) != null) {
                String trimmed = line.trim();
                if (trimmed.isEmpty() || trimmed.startsWith("#")) {
                    continue;
                }
                String[] parts = trimmed.split("\\|", -1);
                if (parts.length < 7) {
                    continue;
                }
                RideType type = Helpers.parseEnum(RideType.class, parts[0]);
                double basePrice = Double.parseDouble(parts[1].trim());
                int travelTime = Integer.parseInt(parts[2].trim());
                double distanceKm = Double.parseDouble(parts[3].trim());
                int maxPassengers = Integer.parseInt(parts[4].trim());
                double extraFee = Double.parseDouble(parts[5].trim());
                String description = parts[6].trim();

                double price = Math.round((basePrice + (safeCount - 1) * extraFee) * 100.0) / 100.0;
                options.put(type, new RideOption(type, price, travelTime, distanceKm, safeCount, maxPassengers, description));
            }
        }
        return options;
    }

    public synchronized List<RideOption> getRideOptions(int passengerCount) throws IOException {
        int safeCount = Math.max(1, passengerCount);
        List<RideOption> result = new ArrayList<>();
        for (RideOption opt : loadForPassengers(safeCount).values()) {
            if (opt.getMaxPassengers() >= safeCount) {
                result.add(opt);
            }
        }
        return result;
    }

    public synchronized RideOption getRideOptionByType(RideType rideType, int passengerCount) throws IOException {
        if (rideType == null) {
            return null;
        }
        int safeCount = Math.max(1, passengerCount);
        RideOption opt = loadForPassengers(safeCount).get(rideType);
        return (opt != null && opt.getMaxPassengers() >= safeCount) ? opt : null;
    }
}
