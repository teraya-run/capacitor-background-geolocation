package run.teraya.backgroundgeolocation;

/**
 * The recording rules, free of any Android class: accuracy filter, interval and distance
 * thresholds, segments, buffer limit and storage failure. One instance per session.
 *
 * <p>Gap rule: a fix rejected for its accuracy is not GPS contact, so it neither resets the gap
 * timer nor opens a segment. A fix skipped by the interval or distance threshold is contact:
 * standing still never splits a segment.
 */
final class Recorder {

    enum Outcome {
        STORED,
        /** Stored, and the buffer is now full: the caller must stop with the overflow reason. */
        STORED_THEN_FULL,
        DISCARDED_ACCURACY,
        SKIPPED,
        /** The storage failed: the caller must stop with the storage_error reason. */
        STORAGE_ERROR
    }

    private final StartConfig config;
    private final LocationRepository repository;
    private final String sessionId;
    private int stored;
    private int discarded;
    private int segment = 0;
    private Long lastContactElapsedMs;
    private Fix lastStoredFix;
    private Long lastStoredTime;

    /** The last position stored, valid right after STORED or STORED_THEN_FULL. */
    StoredLocation lastStored;

    Recorder(StartConfig config, LocationRepository repository, String sessionId, int alreadyStored) {
        this.config = config;
        this.repository = repository;
        this.sessionId = sessionId;
        this.stored = alreadyStored;
    }

    Outcome onFix(Fix fix) {
        if (config.maxAccuracyMeters != null && fix.accuracy > config.maxAccuracyMeters) {
            discarded++;
            return Outcome.DISCARDED_ACCURACY;
        }
        if (lastContactElapsedMs != null && fix.elapsedRealtimeMs <= lastContactElapsedMs) {
            return Outcome.SKIPPED; // stale or out of order
        }
        boolean newSegment = lastContactElapsedMs != null && fix.elapsedRealtimeMs - lastContactElapsedMs > config.gapThresholdMs;
        lastContactElapsedMs = fix.elapsedRealtimeMs;
        if (newSegment) {
            segment++;
        } else if (lastStoredFix != null) {
            if (fix.elapsedRealtimeMs - lastStoredFix.elapsedRealtimeMs < config.minIntervalMs) {
                return Outcome.SKIPPED;
            }
            if (distanceMeters(lastStoredFix, fix) < config.minDistanceMeters) {
                return Outcome.SKIPPED;
            }
        }
        long seq;
        try {
            seq = repository.insert(sessionId, segment, fix);
        } catch (StorageException e) {
            return Outcome.STORAGE_ERROR;
        }
        lastStoredFix = fix;
        lastStoredTime = fix.time;
        lastStored = new StoredLocation(seq, sessionId, segment, fix);
        stored++;
        return stored >= config.maxStoredLocations ? Outcome.STORED_THEN_FULL : Outcome.STORED;
    }

    int stored() {
        return stored;
    }

    int discarded() {
        return discarded;
    }

    /** Elapsed-realtime of the last fix that counted as GPS contact, or null. */
    Long lastContactElapsedMs() {
        return lastContactElapsedMs;
    }

    Long lastLocationTime() {
        return lastStoredTime;
    }

    /** Great-circle distance in meters (haversine). */
    static double distanceMeters(Fix a, Fix b) {
        double r = 6371008.8;
        double p1 = Math.toRadians(a.latitude);
        double p2 = Math.toRadians(b.latitude);
        double dp = p2 - p1;
        double dl = Math.toRadians(b.longitude - a.longitude);
        double h = Math.sin(dp / 2) * Math.sin(dp / 2) + Math.cos(p1) * Math.cos(p2) * Math.sin(dl / 2) * Math.sin(dl / 2);
        return 2 * r * Math.asin(Math.min(1, Math.sqrt(h)));
    }
}
