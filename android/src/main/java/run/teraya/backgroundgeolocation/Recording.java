package run.teraya.backgroundgeolocation;

import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import androidx.core.content.ContextCompat;
import java.util.UUID;

/**
 * The plugin's operations without any Capacitor type: the plugin class only translates calls
 * and errors, which keeps these rules testable on a device without a WebView.
 */
final class Recording {

    /** A refused call, carrying the public error code of src/definitions.ts. */
    static final class ApiException extends Exception {

        final String code;

        ApiException(String code, String message) {
            super(message);
            this.code = code;
        }
    }

    private static final Object START_LOCK = new Object();

    private Recording() {}

    /**
     * Starts a session. Never deletes stored positions.
     *
     * @param visible whether the host app is visible (Android forbids starting a location
     *     service from the background)
     */
    static String start(Context context, StartConfig config, boolean visible) throws ApiException {
        synchronized (START_LOCK) {
            boolean activated = false;
            try {
                LocationStore store = LocationStore.get(context);
                Payloads.status(context); // turns a stale "running" into "interrupted"
                if (LocationService.isActive()) {
                    throw new ApiException("ALREADY_RUNNING", "A recording is already running");
                }
                if (store.getSession() != null) {
                    throw new ApiException(
                        "SESSION_EXISTS",
                        "A previous session is still stored: read it with getLocations(), then call clear()"
                    );
                }
                if (
                    ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) !=
                    PackageManager.PERMISSION_GRANTED
                ) {
                    throw new ApiException("PERMISSION_DENIED", "The precise location permission is not granted");
                }
                if (!visible) {
                    throw new ApiException("NOT_VISIBLE", "The app must be visible to start a recording");
                }
                String sessionId = UUID.randomUUID().toString();
                LocationService.setActive(true);
                activated = true;
                try {
                    store.createSession(sessionId, System.currentTimeMillis(), config);
                    ContextCompat.startForegroundService(context, new Intent(context, LocationService.class));
                } catch (SecurityException e) {
                    rollback(store, sessionId);
                    throw new ApiException("PERMISSION_DENIED", "The system refused to start the location service");
                } catch (IllegalStateException e) {
                    rollback(store, sessionId); // Android 12+: starting from the background is forbidden
                    throw new ApiException("NOT_VISIBLE", "The system refused to start the service from the background");
                } catch (RuntimeException e) {
                    rollback(store, sessionId);
                    throw e;
                }
                return sessionId;
            } catch (StorageException e) {
                if (activated) {
                    LocationService.setActive(false);
                }
                throw new ApiException("STORAGE_ERROR", "Storage error: " + e.getMessage());
            }
        }
    }

    private static void rollback(LocationStore store, String sessionId) {
        LocationService.setActive(false);
        try {
            store.abortStart(sessionId); // only the session just created, which never recorded
        } catch (RuntimeException ignored) {
            // reported as interrupted at the next status read
        }
    }

    static void stop(Context context) {
        synchronized (START_LOCK) {
            LocationService.stopRecording(context, "stop_call");
        }
    }

    /** Reads a batch. {@code limit} is clamped to 1..1000. */
    static LocationStore.Page locations(Context context, String sessionId, long after, int limit) throws ApiException {
        try {
            Payloads.status(context); // settles a stale "running" before reading
            LocationStore store = LocationStore.get(context);
            SessionInfo session = store.getSession();
            if (session == null || !session.sessionId.equals(sessionId)) {
                throw new ApiException("UNKNOWN_SESSION", "Unknown session");
            }
            return store.query(sessionId, after, Math.max(1, Math.min(1000, limit)));
        } catch (StorageException e) {
            throw new ApiException("STORAGE_ERROR", "Storage error: " + e.getMessage());
        }
    }

    /** Deletes the stored session. The only operation that deletes positions. */
    static void clear(Context context, String sessionId) throws ApiException {
        try {
            LocationStore store = LocationStore.get(context);
            Payloads.status(context);
            if (LocationService.isActive()) {
                throw new ApiException("RUNNING", "A recording is running: stop it first");
            }
            SessionInfo session = store.getSession();
            if (session != null && sessionId != null && !session.sessionId.equals(sessionId)) {
                throw new ApiException("SESSION_MISMATCH", "The stored session is not " + sessionId);
            }
            store.clear();
            EventBridge.emitStatus(context);
        } catch (StorageException e) {
            throw new ApiException("STORAGE_ERROR", "Storage error: " + e.getMessage());
        }
    }
}
