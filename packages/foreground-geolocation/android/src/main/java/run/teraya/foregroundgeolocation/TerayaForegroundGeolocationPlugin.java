package run.teraya.foregroundgeolocation;

import android.Manifest;
import android.app.Activity;
import android.content.Context;
import android.content.pm.PackageManager;
import android.location.LocationManager;
import android.os.SystemClock;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.IntentSenderRequest;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.core.content.ContextCompat;
import androidx.core.location.LocationManagerCompat;
import com.getcapacitor.JSArray;
import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;
import com.getcapacitor.annotation.Permission;
import com.getcapacitor.annotation.PermissionCallback;

/** Capacitor entry point: parses options and wires the {@link Session} to the device. */
@CapacitorPlugin(
    name = "TerayaForegroundGeolocation",
    permissions = {
        @Permission(alias = "location", strings = { Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION })
    }
)
public class TerayaForegroundGeolocationPlugin extends Plugin {

    private final ProviderRegistry registry = new ProviderRegistry();
    private Session session;
    private ActivityResultLauncher<IntentSenderRequest> settingsLauncher;
    /** Touched on the main thread only. */
    private PluginCall settingsCall;

    @Override
    public void load() {
        registry.register(new GoogleFusedProvider.Factory(getContext()));
        session = new Session(
            registry,
            new Session.Device() {
                @Override
                public boolean hasPrecisePermission() {
                    return granted(Manifest.permission.ACCESS_FINE_LOCATION);
                }

                @Override
                public boolean isLocationEnabled() {
                    LocationManager manager = (LocationManager) getContext().getSystemService(Context.LOCATION_SERVICE);
                    return manager != null && LocationManagerCompat.isLocationEnabled(manager);
                }
            },
            new Session.Output() {
                @Override
                public void onFix(Fix fix, String sessionId, String provider) {
                    if (hasListeners("location")) {
                        notifyListeners("location", Payloads.location(fix, sessionId, provider, SystemClock.elapsedRealtime()));
                    }
                }

                @Override
                public void onStatus(Session.Status status) {
                    if (hasListeners("status")) {
                        notifyListeners("status", Payloads.status(status));
                    }
                }
            }
        );
        settingsLauncher = getBridge().registerForActivityResult(new ActivityResultContracts.StartIntentSenderForResult(), (result) -> {
            PluginCall call = settingsCall;
            settingsCall = null;
            if (call != null) {
                resolveEnabled(call, result.getResultCode() == Activity.RESULT_OK);
            }
        });
    }

    @Override
    protected void handleOnStart() {
        session.resume();
    }

    @Override
    protected void handleOnStop() {
        session.pause();
    }

    @Override
    protected void handleOnDestroy() {
        session.stop();
    }

    /**
     * Capacitor calls this when the web page is reloaded or replaced: the page that asked for the
     * session is gone, so the session ends. (The JavaScript `removeAllListeners()` uses the other
     * overload and leaves the session running.)
     */
    @Override
    public void removeAllListeners() {
        super.removeAllListeners();
        settingsCall = null;
        if (session != null) {
            session.stop();
        }
    }

    // ---- Permissions -------------------------------------------------------------------

    @PluginMethod
    @Override
    public void checkPermissions(PluginCall call) {
        call.resolve(permissions());
    }

    @PluginMethod
    @Override
    public void requestPermissions(PluginCall call) {
        if (granted(Manifest.permission.ACCESS_FINE_LOCATION)) {
            call.resolve(permissions());
        } else {
            requestPermissionForAlias("location", call, "permissionsResult");
        }
    }

    @PermissionCallback
    private void permissionsResult(PluginCall call) {
        call.resolve(permissions());
    }

    private JSObject permissions() {
        return Payloads.permissions(
            granted(Manifest.permission.ACCESS_FINE_LOCATION),
            granted(Manifest.permission.ACCESS_COARSE_LOCATION),
            getPermissionState("location").toString()
        );
    }

    private boolean granted(String permission) {
        return ContextCompat.checkSelfPermission(getContext(), permission) == PackageManager.PERMISSION_GRANTED;
    }

    // ---- Session -----------------------------------------------------------------------

    @PluginMethod
    public void getProviders(PluginCall call) {
        JSArray providers = new JSArray();
        for (LocationProvider.Factory factory : registry.all()) {
            Availability availability = factory.availability();
            JSObject o = new JSObject();
            o.put("id", factory.id());
            o.put("available", availability.isAvailable());
            if (!availability.isAvailable()) {
                o.put("reason", availability.reason);
            }
            providers.put(o);
        }
        JSObject result = new JSObject();
        result.put("providers", providers);
        call.resolve(result);
    }

    @PluginMethod
    public void start(PluginCall call) {
        try {
            String sessionId = session.start(parseOptions(call));
            JSObject result = new JSObject();
            result.put("sessionId", sessionId);
            call.resolve(result);
        } catch (InvalidOptionException e) {
            call.reject(e.getMessage(), "INVALID_OPTION");
        } catch (Session.StartRefused e) {
            reject(call, e.getMessage(), e.code, e.reason);
        }
    }

    @PluginMethod
    public void stop(PluginCall call) {
        session.stop();
        call.resolve();
    }

    @PluginMethod
    public void getStatus(PluginCall call) {
        call.resolve(Payloads.status(session.status()));
    }

    @PluginMethod
    public void requestLocationSettings(PluginCall call) {
        StartConfig config;
        try {
            config = parseOptions(call);
        } catch (InvalidOptionException e) {
            call.reject(e.getMessage(), "INVALID_OPTION");
            return;
        }
        // The system dialog belongs to Google Play services: no other provider has one.
        if (!GoogleFusedProvider.ID.equals(config.provider)) {
            reject(call, "Unknown provider: " + config.provider, "UNSUPPORTED_PROVIDER", null);
            return;
        }
        Availability availability = registry.find(config.provider).availability();
        if (!availability.isAvailable()) {
            reject(call, "Provider unavailable: " + availability.reason, "PROVIDER_UNAVAILABLE", availability.reason);
            return;
        }
        Activity activity = getActivity();
        activity.runOnUiThread(() -> {
            if (settingsCall != null) {
                call.reject("A location settings request is already pending", "REQUEST_PENDING");
                return;
            }
            settingsCall = call;
            GoogleSettingsDialog.show(activity, config, settingsLauncher::launch, (enabled) -> {
                settingsCall = null;
                resolveEnabled(call, enabled);
            });
        });
    }

    private static void resolveEnabled(PluginCall call, boolean enabled) {
        JSObject result = new JSObject();
        result.put("enabled", enabled);
        call.resolve(result);
    }

    private static void reject(PluginCall call, String message, String code, String reason) {
        JSObject data = new JSObject();
        if (reason != null) {
            data.put("reason", reason);
        }
        call.reject(message, code, data);
    }

    // ---- Options -----------------------------------------------------------------------

    private static StartConfig parseOptions(PluginCall call) throws InvalidOptionException {
        return StartConfig.create(
            option(call, "provider", String.class),
            option(call, "accuracy", String.class),
            number(call, "intervalMs"),
            number(call, "minIntervalMs"),
            number(call, "minDistanceMeters"),
            number(call, "maxInitialAgeMs"),
            option(call, "waitForAccurateLocation", Boolean.class)
        );
    }

    private static <T> T option(PluginCall call, String key, Class<T> type) throws InvalidOptionException {
        Object value = call.getData().opt(key);
        if (value == null || value == org.json.JSONObject.NULL) {
            return null;
        }
        if (!type.isInstance(value)) {
            throw new InvalidOptionException(key + " must be a " + type.getSimpleName().toLowerCase(java.util.Locale.ROOT));
        }
        return type.cast(value);
    }

    private static Double number(PluginCall call, String key) throws InvalidOptionException {
        Number value = option(call, key, Number.class);
        return value == null ? null : value.doubleValue();
    }
}
