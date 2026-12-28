package common;

public enum RideMode {
    INSTANT("Instant"),
    SCHEDULED("Scheduled");

    private final String displayName;

    RideMode(String displayName) {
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
