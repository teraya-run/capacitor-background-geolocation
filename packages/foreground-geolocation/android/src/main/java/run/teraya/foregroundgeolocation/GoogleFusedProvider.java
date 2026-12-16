package run.teraya.foregroundgeolocation;

import android.annotation.SuppressLint;
import android.content.Context;
import android.location.Location;
import android.os.Looper;
import com.google.android.gms.common.ConnectionResult;
import com.google.android.gms.common.GoogleApiAvailability;
import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationAvailability;
import com.google.android.gms.location.LocationCallback;
import com.google.android.gms.location.LocationRequest;
import com.google.android.gms.location.LocationResult;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.location.Priority;

/**
 * The fused location provider of Google Play services. With {@link GoogleSettingsDialog}, the only
 * code that knows about Google.
 */
final class GoogleFusedProvider implements LocationProvider {

    static final String ID = "google_fused";

    static final class Factory implements LocationProvider.Factory {

        private final Context context;

        Factory(Context context) {
            this.context = context.getApplicationContext();
        }

        @Override
        public String id() {
            return ID;
        }

        @Override
        public Availability availability() {
            return fromConnectionResult(GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(context));
        }

        @Override
        public LocationProvider create() {
            return new GoogleFusedProvider(context);
        }
    }

    static Availability fromConnectionResult(int code) {
        switch (code) {
            case ConnectionResult.SUCCESS:
                return Availability.AVAILABLE;
            case ConnectionResult.SERVICE_MISSING:
                return Availability.unavailable("services-missing");
            case ConnectionResult.SERVICE_VERSION_UPDATE_REQUIRED:
                return Availability.unavailable("services-update-required");
            case ConnectionResult.SERVICE_DISABLED:
                return Availability.unavailable("services-disabled");
            case ConnectionResult.SERVICE_INVALID:
                return Availability.unavailable("services-invalid");
            case ConnectionResult.SERVICE_UPDATING:
                return Availability.unavailable("services-updating");
            default:
                return Availability.unavailable("services-unavailable");
        }
    }

    static LocationRequest request(StartConfig config) {
        LocationRequest.Builder builder = new LocationRequest.Builder(
            // Google's default priority rarely uses GPS: always set it.
            config.highAccuracy ? Priority.PRIORITY_HIGH_ACCURACY : Priority.PRIORITY_BALANCED_POWER_ACCURACY,
            config.intervalMs
        )
            .setMinUpdateIntervalMillis(config.minIntervalMs)
            .setMinUpdateDistanceMeters((float) config.minDistanceMeters)
            // No batching: a position is delivered when it is computed.
            .setMaxUpdateDelayMillis(0)
            .setWaitForAccurateLocation(config.waitForAccurateLocation);
        if (config.maxInitialAgeMs != null) {
            builder.setMaxUpdateAgeMillis(config.maxInitialAgeMs);
        }
        return builder.build();
    }

    private final FusedLocationProviderClient client;
    private LocationCallback callback;

    private GoogleFusedProvider(Context context) {
        this.client = LocationServices.getFusedLocationProviderClient(context);
    }

    @Override
    @SuppressLint("MissingPermission") // the session checks the permission before starting
    public void start(StartConfig config, Listener listener) {
        callback = new LocationCallback() {
            @Override
            public void onLocationResult(LocationResult result) {
                for (Location location : result.getLocations()) {
                    listener.onFix(FixMapper.from(location));
                }
            }

            @Override
            public void onLocationAvailability(LocationAvailability availability) {
                listener.onAvailabilityChanged(availability.isLocationAvailable());
            }
        };
        try {
            client
                .requestLocationUpdates(request(config), callback, Looper.getMainLooper())
                .addOnFailureListener((e) -> listener.onFailure("provider-error"));
        } catch (SecurityException e) {
            listener.onFailure("permission-revoked");
        }
    }

    @Override
    public void stop() {
        if (callback != null) {
            client.removeLocationUpdates(callback);
            callback = null;
        }
    }
}
