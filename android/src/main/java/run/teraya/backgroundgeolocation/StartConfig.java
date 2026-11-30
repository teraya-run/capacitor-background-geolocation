package run.teraya.backgroundgeolocation;

/** Validated options of start(). Defaults and ranges are those documented in src/definitions.ts. */
final class StartConfig {

    static final long DEFAULT_MIN_INTERVAL_MS = 1000;
    static final double DEFAULT_MIN_DISTANCE_METERS = 5;
    static final long DEFAULT_GAP_THRESHOLD_MS = 15000;
    static final int DEFAULT_MAX_STORED = 50000;
    static final int MAX_STORED_LIMIT = 500000;
    static final String DEFAULT_CHANNEL_NAME = "Location recording";

    final String title;
    final String text;
    final String stopActionLabel;
    final String smallIcon;
    final String channelName;
    final String channelDescription;
    final long minIntervalMs;
    final double minDistanceMeters;
    final long gapThresholdMs;
    final Double maxAccuracyMeters;
    final int maxStoredLocations;

    StartConfig(
        String title,
        String text,
        String stopActionLabel,
        String smallIcon,
        String channelName,
        String channelDescription,
        long minIntervalMs,
        double minDistanceMeters,
        long gapThresholdMs,
        Double maxAccuracyMeters,
        int maxStoredLocations
    ) {
        this.title = title;
        this.text = text;
        this.stopActionLabel = stopActionLabel;
        this.smallIcon = smallIcon;
        this.channelName = channelName;
        this.channelDescription = channelDescription;
        this.minIntervalMs = minIntervalMs;
        this.minDistanceMeters = minDistanceMeters;
        this.gapThresholdMs = gapThresholdMs;
        this.maxAccuracyMeters = maxAccuracyMeters;
        this.maxStoredLocations = maxStoredLocations;
    }

    /** Builds a configuration from raw values (null = absent), applying defaults and validation. */
    static StartConfig create(
        String title,
        String text,
        String stopActionLabel,
        String smallIcon,
        String channelName,
        String channelDescription,
        Double minIntervalMs,
        Double minDistanceMeters,
        Double gapThresholdMs,
        Double maxAccuracyMeters,
        Double maxStoredLocations
    ) throws InvalidOptionException {
        requireText("notification.title", title);
        requireText("notification.text", text);
        requireText("notification.stopActionLabel", stopActionLabel);
        long interval = minIntervalMs == null ? DEFAULT_MIN_INTERVAL_MS : (long) positive("minIntervalMs", minIntervalMs);
        double distance = minDistanceMeters == null ? DEFAULT_MIN_DISTANCE_METERS : positive("minDistanceMeters", minDistanceMeters);
        long gap = gapThresholdMs == null ? DEFAULT_GAP_THRESHOLD_MS : (long) positive("gapThresholdMs", gapThresholdMs);
        Double accuracy = maxAccuracyMeters == null ? null : positive("maxAccuracyMeters", maxAccuracyMeters);
        int max = DEFAULT_MAX_STORED;
        if (maxStoredLocations != null) {
            double value = positive("maxStoredLocations", maxStoredLocations);
            if (value != Math.floor(value) || value > MAX_STORED_LIMIT) {
                throw new InvalidOptionException("maxStoredLocations must be a whole number from 1 to " + MAX_STORED_LIMIT);
            }
            max = (int) value;
        }
        if (interval < 1 || gap < 1) {
            throw new InvalidOptionException("minIntervalMs and gapThresholdMs must be at least 1");
        }
        return new StartConfig(
            title,
            text,
            stopActionLabel,
            blankToNull(smallIcon),
            blankToNull(channelName) == null ? DEFAULT_CHANNEL_NAME : channelName,
            blankToNull(channelDescription),
            interval,
            distance,
            gap,
            accuracy,
            max
        );
    }

    /** The cadence requested from the GPS provider (the recording rules filter further). */
    long providerIntervalMs() {
        return Math.min(minIntervalMs, Math.max(1000, gapThresholdMs / 2));
    }

    private static void requireText(String name, String value) throws InvalidOptionException {
        if (value == null || value.trim().isEmpty()) {
            throw new InvalidOptionException(name + " is required");
        }
    }

    private static double positive(String name, double value) throws InvalidOptionException {
        if (Double.isNaN(value) || Double.isInfinite(value) || value <= 0) {
            throw new InvalidOptionException(name + " must be a finite number greater than zero");
        }
        return value;
    }

    private static String blankToNull(String value) {
        return value == null || value.trim().isEmpty() ? null : value;
    }
}
