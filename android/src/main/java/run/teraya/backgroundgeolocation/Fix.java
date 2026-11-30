package run.teraya.backgroundgeolocation;

/** One GPS fix, independent of the Android classes so the recording rules are unit-testable. */
final class Fix {

    final long time;
    final long elapsedRealtimeMs;
    final double latitude;
    final double longitude;
    final double accuracy;
    final Double altitude;
    final Double speed;
    final Double bearing;
    final Boolean isMock;

    Fix(
        long time,
        long elapsedRealtimeMs,
        double latitude,
        double longitude,
        double accuracy,
        Double altitude,
        Double speed,
        Double bearing,
        Boolean isMock
    ) {
        this.time = time;
        this.elapsedRealtimeMs = elapsedRealtimeMs;
        this.latitude = latitude;
        this.longitude = longitude;
        this.accuracy = accuracy;
        this.altitude = altitude;
        this.speed = speed;
        this.bearing = bearing;
        this.isMock = isMock;
    }
}
