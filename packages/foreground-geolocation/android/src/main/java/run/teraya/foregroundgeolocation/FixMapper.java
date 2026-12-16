package run.teraya.foregroundgeolocation;

import android.location.Location;
import android.os.Build;

/** Converts an Android position without inventing values: every optional field is guarded. */
final class FixMapper {

    private FixMapper() {}

    @SuppressWarnings("deprecation")
    static Fix from(Location location) {
        boolean extras = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O;
        boolean mock = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ? location.isMock() : location.isFromMockProvider();
        return new Fix(
            location.getTime(),
            location.getElapsedRealtimeNanos() / 1_000_000L,
            location.getLatitude(),
            location.getLongitude(),
            location.hasAccuracy() ? (double) location.getAccuracy() : null,
            location.hasAltitude() ? location.getAltitude() : null,
            extras && location.hasVerticalAccuracy() ? (double) location.getVerticalAccuracyMeters() : null,
            location.hasSpeed() ? (double) location.getSpeed() : null,
            extras && location.hasSpeedAccuracy() ? (double) location.getSpeedAccuracyMetersPerSecond() : null,
            location.hasBearing() ? (double) location.getBearing() : null,
            extras && location.hasBearingAccuracy() ? (double) location.getBearingAccuracyDegrees() : null,
            mock,
            location.getProvider()
        );
    }
}
