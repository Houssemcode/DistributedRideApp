package common;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * Shared utility methods reused across Servers 1–3 and the Swing client.
 */
public final class Helpers {
    private static final DateTimeFormatter TS_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private Helpers() {
    }

    public static String now() {
        return LocalDateTime.now().format(TS_FMT);
    }

    public static String requireText(String value, String label) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(label + " is required.");
        }
        return value.trim();
    }

    public static String sanitize(String value) {
        if (value == null) {
            return "";
        }
        return value.replace("|", "/").replace('\n', ' ').replace('\r', ' ').trim();
    }

    public static String nullSafe(String value) {
        return value == null ? "" : value.trim();
    }

    public static String nextId(Iterable<String> existingIds, String prefix) {
        int max = 0;
        for (String id : existingIds) {
            if (id != null && id.startsWith(prefix)) {
                try {
                    max = Math.max(max, Integer.parseInt(id.substring(prefix.length())));
                } catch (NumberFormatException ignored) {
                    // Ignore non-numeric custom IDs
                }
            }
        }
        return String.format("%s%03d", prefix, max + 1);
    }

    /**
     * Parses an enum constant matching either {@code name()} or {@code toString()} (case-insensitive).
     */
    public static <E extends Enum<E>> E parseEnum(Class<E> type, String value) {
        String normalized = requireText(value, type.getSimpleName());
        for (E constant : type.getEnumConstants()) {
            if (constant.name().equalsIgnoreCase(normalized)
                    || constant.toString().equalsIgnoreCase(normalized)) {
                return constant;
            }
        }
        throw new IllegalArgumentException("Unknown " + type.getSimpleName() + ": " + value);
    }

    public static <E extends Enum<E>> E parseOptionalEnum(Class<E> type, String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return parseEnum(type, value);
    }

    public static String sha256(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(input.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder(digest.length * 2);
            for (byte b : digest) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 algorithm unavailable.", e);
        }
    }

    public static boolean matchesHash(String plainPassword, String storedHash) {
        byte[] candidate = sha256(plainPassword).getBytes(StandardCharsets.UTF_8);
        byte[] stored = (storedHash == null ? "" : storedHash).getBytes(StandardCharsets.UTF_8);
        return MessageDigest.isEqual(candidate, stored);
    }

    /**
     * Extracts the most useful message from nested RMI exceptions.
     */
    public static String friendlyError(Throwable error) {
        Throwable curr = error;
        Throwable best = error;
        while (curr != null) {
            if (curr.getMessage() != null && !curr.getMessage().isBlank()) {
                best = curr;
            }
            if (curr.getCause() == null || curr.getCause() == curr) {
                break;
            }
            curr = curr.getCause();
        }
        String msg = best == null ? null : best.getMessage();
        if (msg == null || msg.isBlank()) {
            return "Operation failed.";
        }
        int rmiIdx = msg.lastIndexOf("RemoteException:");
        return rmiIdx >= 0 ? msg.substring(rmiIdx + "RemoteException:".length()).trim() : msg;
    }
}
