package run.teraya.foregroundgeolocation;

/** Validated options of {@code start()}, in terms every provider can translate. */
final class StartConfig {

    static final String DEFAULT_PROVIDER = "google_fused";
    static final long DEFAULT_INTERVAL_MS = 1000;
    static final long DEFAULT_MIN_INTERVAL_MS = 500;

    final String provider;
    final boolean highAccuracy;
    final long intervalMs;
    final long minIntervalMs;
    final double minDistanceMeters;
    /** Maximum age of a first, already known position; {@code null} leaves the provider default. */
    final Long maxInitialAgeMs;
    final boolean waitForAccurateLocation;

    private StartConfig(
        String provider,
        boolean highAccuracy,
        long intervalMs,
        long minIntervalMs,
        double minDistanceMeters,
        Long maxInitialAgeMs,
        boolean waitForAccurateLocation
    ) {
        this.provider = provider;
        this.highAccuracy = highAccuracy;
        this.intervalMs = intervalMs;
        this.minIntervalMs = minIntervalMs;
        this.minDistanceMeters = minDistanceMeters;
        this.maxInitialAgeMs = maxInitialAgeMs;
        this.waitForAccurateLocation = waitForAccurateLocation;
    }

    static StartConfig create(
        String provider,
        String accuracy,
        Double intervalMs,
        Double minIntervalMs,
        Double minDistanceMeters,
        Double maxInitialAgeMs,
        Boolean waitForAccurateLocation
    ) throws InvalidOptionException {
        if (accuracy != null && !"high".equals(accuracy) && !"balanced".equals(accuracy)) {
            throw new InvalidOptionException("accuracy must be 'high' or 'balanced'");
        }
        long interval = intervalMs == null ? DEFAULT_INTERVAL_MS : whole("intervalMs", intervalMs, 100);
        long minInterval = minIntervalMs == null ? Math.min(DEFAULT_MIN_INTERVAL_MS, interval) : whole("minIntervalMs", minIntervalMs, 0);
        if (minInterval > interval) {
            throw new InvalidOptionException("minIntervalMs must not be greater than intervalMs");
        }
        double distance = minDistanceMeters == null ? 0 : finite("minDistanceMeters", minDistanceMeters, 0);
        Long initialAge = maxInitialAgeMs == null ? null : whole("maxInitialAgeMs", maxInitialAgeMs, 0);
        return new StartConfig(
            provider == null ? DEFAULT_PROVIDER : provider,
            !"balanced".equals(accuracy),
            interval,
            minInterval,
            distance,
            initialAge,
            waitForAccurateLocation != null && waitForAccurateLocation
        );
    }

    private static double finite(String name, double value, long min) throws InvalidOptionException {
        if (Double.isNaN(value) || Double.isInfinite(value) || value < min) {
            throw new InvalidOptionException(name + " must be a number, " + min + " or more");
        }
        return value;
    }

    private static long whole(String name, double value, long min) throws InvalidOptionException {
        return Math.round(finite(name, value, min));
    }
}
