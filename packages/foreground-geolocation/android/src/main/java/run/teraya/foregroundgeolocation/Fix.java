package run.teraya.foregroundgeolocation;

/**
 * One position, independent of the provider that produced it. A value Android did not provide is
 * {@code null}, never zero.
 */
final class Fix {

    final long time;
    final long elapsedRealtimeMs;
    final double latitude;
    final double longitude;
    final Double accuracy;
    final Double altitude;
    final Double verticalAccuracy;
    final Double speed;
    final Double speedAccuracy;
    final Double bearing;
    final Double bearingAccuracy;
    final Boolean isMock;
    /** Provider name Android attached to the position, informative only. */
    final String androidProvider;

    Fix(
        long time,
        long elapsedRealtimeMs,
        double latitude,
        double longitude,
        Double accuracy,
        Double altitude,
        Double verticalAccuracy,
        Double speed,
        Double speedAccuracy,
        Double bearing,
        Double bearingAccuracy,
        Boolean isMock,
        String androidProvider
    ) {
        this.time = time;
        this.elapsedRealtimeMs = elapsedRealtimeMs;
        this.latitude = latitude;
        this.longitude = longitude;
        this.accuracy = accuracy;
        this.altitude = altitude;
        this.verticalAccuracy = verticalAccuracy;
        this.speed = speed;
        this.speedAccuracy = speedAccuracy;
        this.bearing = bearing;
        this.bearingAccuracy = bearingAccuracy;
        this.isMock = isMock;
        this.androidProvider = androidProvider;
    }
}
