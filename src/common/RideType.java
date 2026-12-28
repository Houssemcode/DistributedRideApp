package common;

public enum RideType {
    STANDARD("Standard"),
    PREMIUM("Premium");

    private final String displayName;

    RideType(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }

    @Override
    public String toString() {
        return displayName;
    }
}
