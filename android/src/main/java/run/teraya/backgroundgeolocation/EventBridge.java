package run.teraya.backgroundgeolocation;

import android.content.Context;
import com.getcapacitor.JSObject;

/**
 * In-process link from the recording service to the plugin, which forwards events to the
 * WebView. Events are only delivered while the plugin is loaded (the app is in the foreground);
 * the stored positions never depend on it.
 */
final class EventBridge {

    interface Listener {
        void onLocation(JSObject location);

        void onStatus(JSObject status);
    }

    private static volatile Listener listener;

    private EventBridge() {}

    static synchronized void setListener(Listener value) {
        listener = value;
    }

    /** Removes the listener only if it is still the given one (a newer plugin instance keeps its own). */
    static synchronized void clearListener(Listener expected) {
        if (listener == expected) {
            listener = null;
        }
    }

    static void emitLocation(StoredLocation location) {
        Listener l = listener;
        if (l != null) {
            l.onLocation(Payloads.location(location));
        }
    }

    static void emitStatus(Context context) {
        Listener l = listener;
        if (l != null) {
            try {
                l.onStatus(Payloads.status(context));
            } catch (StorageException e) {
                // The event is informative: the status can still be read with getStatus().
            }
        }
    }
}
