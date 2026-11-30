package run.teraya.backgroundgeolocation;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Build;
import androidx.core.content.ContextCompat;
import com.getcapacitor.JSArray;
import com.getcapacitor.JSObject;
import com.getcapacitor.PermissionState;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;
import com.getcapacitor.annotation.Permission;
import com.getcapacitor.annotation.PermissionCallback;
import java.util.ArrayList;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONException;

@CapacitorPlugin(
    name = "TerayaBackgroundGeolocation",
    permissions = {
        @Permission(alias = "location", strings = { Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION }),
        @Permission(alias = "notifications", strings = { "android.permission.POST_NOTIFICATIONS" })
    }
)
public class TerayaBackgroundGeolocationPlugin extends Plugin {

    private volatile boolean visible;
    private EventBridge.Listener listener;

    @Override
    public void load() {
        listener = new EventBridge.Listener() {
            @Override
            public void onLocation(JSObject location) {
                if (hasListeners("location")) {
                    notifyListeners("location", location);
                }
            }

            @Override
            public void onStatus(JSObject status) {
                if (hasListeners("status")) {
                    notifyListeners("status", status);
                }
            }
        };
        EventBridge.setListener(listener);
    }

    @Override
    protected void handleOnStart() {
        visible = true;
    }

    @Override
    protected void handleOnStop() {
        visible = false;
    }

    @Override
    protected void handleOnDestroy() {
        EventBridge.clearListener(listener);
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
        List<String> aliases = new ArrayList<>();
        JSArray requested = call.getArray("permissions");
        if (requested == null) {
            aliases.add("location");
            aliases.add("notifications");
        } else {
            try {
                for (int i = 0; i < requested.length(); i++) {
                    String name = requested.getString(i);
                    if (!"location".equals(name) && !"notifications".equals(name)) {
                        call.reject("Unknown permission: " + name, "INVALID_OPTION");
                        return;
                    }
                    aliases.add(name);
                }
            } catch (JSONException e) {
                call.reject("permissions must be an array of strings", "INVALID_OPTION");
                return;
            }
        }
        List<String> missing = new ArrayList<>();
        for (String alias : aliases) {
            if (!"granted".equals(permissions().optString(alias))) {
                missing.add(alias);
            }
        }
        if (missing.isEmpty()) {
            call.resolve(permissions());
            return;
        }
        requestPermissionForAliases(missing.toArray(new String[0]), call, "permissionsResult");
    }

    @PermissionCallback
    private void permissionsResult(PluginCall call) {
        call.resolve(permissions());
    }

    /** Location is granted only with the precise permission; notifications are implicit before Android 13. */
    private JSObject permissions() {
        JSObject o = new JSObject();
        boolean fine =
            ContextCompat.checkSelfPermission(getContext(), Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED;
        PermissionState location = fine ? PermissionState.GRANTED : getPermissionState("location");
        if (location == PermissionState.GRANTED && !fine) {
            location = PermissionState.DENIED; // approximate only: not enough to record a track
        }
        PermissionState notifications;
        if (Build.VERSION.SDK_INT < 33) {
            notifications = PermissionState.GRANTED;
        } else {
            notifications = getPermissionState("notifications");
        }
        o.put("location", location.toString());
        o.put("notifications", notifications.toString());
        return o;
    }

    // ---- Session -----------------------------------------------------------------------

    @PluginMethod
    public void start(PluginCall call) {
        StartConfig config;
        try {
            config = parseOptions(call);
            String sessionId = Recording.start(getContext(), config, visible);
            JSObject result = new JSObject();
            result.put("sessionId", sessionId);
            call.resolve(result);
        } catch (InvalidOptionException e) {
            call.reject(e.getMessage(), "INVALID_OPTION");
        } catch (Recording.ApiException e) {
            call.reject(e.getMessage(), e.code);
        }
    }

    @PluginMethod
    public void stop(PluginCall call) {
        try {
            Recording.stop(getContext());
            call.resolve(Payloads.status(getContext()));
        } catch (StorageException e) {
            call.reject("Storage error: " + e.getMessage(), "STORAGE_ERROR");
        }
    }

    @PluginMethod
    public void getStatus(PluginCall call) {
        try {
            call.resolve(Payloads.status(getContext()));
        } catch (StorageException e) {
            call.reject("Storage error: " + e.getMessage(), "STORAGE_ERROR");
        }
    }

    @PluginMethod
    public void getLocations(PluginCall call) {
        String sessionId = call.getString("sessionId");
        if (sessionId == null || sessionId.isEmpty()) {
            call.reject("sessionId is required", "INVALID_OPTION");
            return;
        }
        long after = 0;
        int limit = 500;
        try {
            Double afterValue = number(call, "after");
            if (afterValue != null) {
                if (afterValue < 0 || afterValue != Math.floor(afterValue)) {
                    call.reject("after must be a whole number, zero or more", "INVALID_OPTION");
                    return;
                }
                after = (long) (double) afterValue;
            }
            Double limitValue = number(call, "limit");
            if (limitValue != null) {
                limit = (int) Math.max(1, Math.min(1000, Math.floor(limitValue)));
            }
            LocationStore.Page page = Recording.locations(getContext(), sessionId, after, limit);
            JSONArray array = new JSONArray();
            long next = after;
            for (StoredLocation l : page.locations) {
                array.put(Payloads.location(l));
                next = l.seq;
            }
            JSObject result = new JSObject();
            result.put("locations", array);
            result.put("nextCursor", next);
            result.put("hasMore", page.hasMore);
            call.resolve(result);
        } catch (InvalidOptionException e) {
            call.reject(e.getMessage(), "INVALID_OPTION");
        } catch (Recording.ApiException e) {
            call.reject(e.getMessage(), e.code);
        }
    }

    @PluginMethod
    public void clear(PluginCall call) {
        try {
            Recording.clear(getContext(), call.getString("sessionId"));
            call.resolve();
        } catch (Recording.ApiException e) {
            call.reject(e.getMessage(), e.code);
        }
    }

    // ---- Options -----------------------------------------------------------------------

    private static StartConfig parseOptions(PluginCall call) throws InvalidOptionException {
        JSObject notification = call.getObject("notification");
        if (notification == null) {
            throw new InvalidOptionException("notification is required");
        }
        return StartConfig.create(
            text(notification, "title"),
            text(notification, "text"),
            text(notification, "stopActionLabel"),
            text(notification, "smallIcon"),
            text(notification, "channelName"),
            text(notification, "channelDescription"),
            number(call, "minIntervalMs"),
            number(call, "minDistanceMeters"),
            number(call, "gapThresholdMs"),
            number(call, "maxAccuracyMeters"),
            number(call, "maxStoredLocations")
        );
    }

    private static String text(JSObject object, String key) throws InvalidOptionException {
        Object value = object.opt(key);
        if (value == null || value == org.json.JSONObject.NULL) {
            return null;
        }
        if (!(value instanceof String)) {
            throw new InvalidOptionException("notification." + key + " must be a string");
        }
        return (String) value;
    }

    private static Double number(PluginCall call, String key) throws InvalidOptionException {
        Object value = call.getData().opt(key);
        if (value == null || value == org.json.JSONObject.NULL) {
            return null;
        }
        if (!(value instanceof Number)) {
            throw new InvalidOptionException(key + " must be a number");
        }
        return ((Number) value).doubleValue();
    }
}
