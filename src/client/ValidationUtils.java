package client;

import java.util.regex.Pattern;

/**
 * Client-side input validation helpers and Algerian Wilaya list (58 wilayas).
 * Enforces all format checks before any RMI call is issued.
 */
public final class ValidationUtils {
    public static final Pattern EMAIL_PATTERN =
            Pattern.compile("^[\\w.-]+@[\\w.-]+\\.\\w+$");
    public static final Pattern ALGERIAN_PHONE_PATTERN =
            Pattern.compile("^(05|06|07)\\d{8}$");

    public static final String[] WILAYAS = {
            "01 - Adrar", "02 - Chlef", "03 - Laghouat", "04 - Oum El Bouaghi",
            "05 - Batna", "06 - Bejaia", "07 - Biskra", "08 - Bechar",
            "09 - Blida", "10 - Bouira", "11 - Tamanrasset", "12 - Tebessa",
            "13 - Tlemcen", "14 - Tiaret", "15 - Tizi Ouzou", "16 - Algiers",
            "17 - Djelfa", "18 - Jijel", "19 - Setif", "20 - Saida",
            "21 - Skikda", "22 - Sidi Bel Abbes", "23 - Annaba", "24 - Guelma",
            "25 - Constantine", "26 - Medea", "27 - Mostaganem", "28 - M'Sila",
            "29 - Mascara", "30 - Ouargla", "31 - Oran", "32 - El Bayadh",
            "33 - Illizi", "34 - Bordj Bou Arreridj", "35 - Boumerdes", "36 - El Tarf",
            "37 - Tindouf", "38 - Tissemsilt", "39 - El Oued", "40 - Khenchela",
            "41 - Souk Ahras", "42 - Tipaza", "43 - Mila", "44 - Ain Defla",
            "45 - Naama", "46 - Ain Temouchent", "47 - Ghardaia", "48 - Relizane",
            "49 - Timimoun", "50 - Bordj Badji Mokhtar", "51 - Ouled Djellal", "52 - Beni Abbes",
            "53 - In Salah", "54 - In Guezzam", "55 - Touggourt", "56 - Djanet",
            "57 - El M'Ghair", "58 - El Meniaa"
    };

    private ValidationUtils() {
    }

    public static String requireNonEmpty(String value, String fieldLabel) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(fieldLabel + " is required.");
        }
        return value.trim();
    }

    public static boolean isValidEmail(String email) {
        return email != null && EMAIL_PATTERN.matcher(email.trim()).matches();
    }

    public static String requireValidEmail(String email) {
        String trimmed = requireNonEmpty(email, "Email");
        if (!isValidEmail(trimmed)) {
            throw new IllegalArgumentException("Please enter a valid email address (e.g., user@example.com).");
        }
        return trimmed;
    }

    public static boolean isValidAlgerianPhone(String phone) {
        return phone != null && ALGERIAN_PHONE_PATTERN.matcher(phone.trim()).matches();
    }

    public static String requireValidAlgerianPhone(String phone) {
        String trimmed = requireNonEmpty(phone, "Phone number");
        if (!isValidAlgerianPhone(trimmed)) {
            throw new IllegalArgumentException(
                    "Phone number must be 10 digits starting with 05, 06, or 07 (e.g., 0551234567).");
        }
        return trimmed;
    }

    public static String requireValidLoginIdentifier(String identifier) {
        String trimmed = requireNonEmpty(identifier, "Phone number or Email");
        if (!isValidEmail(trimmed) && !isValidAlgerianPhone(trimmed)) {
            throw new IllegalArgumentException(
                    "Enter a valid Algerian phone number (05/06/07xxxxxxxx) or email address.");
        }
        return trimmed;
    }

    public static String requireMatchingPasswords(char[] passwordChars, char[] confirmChars) {
        String password = passwordChars == null ? "" : new String(passwordChars);
        String confirm = confirmChars == null ? "" : new String(confirmChars);
        if (password.isBlank()) {
            throw new IllegalArgumentException("Password is required.");
        }
        if (!password.equals(confirm)) {
            throw new IllegalArgumentException("Password and Confirm Password do not match.");
        }
        return password;
    }

    public static int parsePositiveInt(String text, String fieldLabel) {
        String trimmed = requireNonEmpty(text, fieldLabel);
        try {
            int value = Integer.parseInt(trimmed);
            if (value <= 0) {
                throw new IllegalArgumentException(fieldLabel + " must be a positive whole number.");
            }
            return value;
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(fieldLabel + " must be a positive whole number.");
        }
    }
}
