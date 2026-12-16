package run.teraya.foregroundgeolocation;

import com.getcapacitor.JSObject;
import org.json.JSONObject;

/** JavaScript shapes. An absent value is an explicit {@code null}, never a missing key or zero. */
final class Payloads {

    private Payloads() {}

    /**
     * "granted" means precise. With less than that, {@code location} is what Capacitor remembers of
     * the request and is never "granted": {@code accuracy} tells what the user gave.
     */
    static JSObject permissions(boolean fine, boolean coarse, String requestState) {
        JSObject o = new JSObject();
        o.put("location", fine ? "granted" : "granted".equals(requestState) ? "denied" : requestState);
        o.put("accuracy", fine ? "precise" : coarse ? "approximate" : "none");
        return o;
    }

    static JSObject location(Fix fix, String sessionId, String provider, long nowElapsedMs) {
        JSObject o = new JSObject();
        o.put("sessionId", sessionId);
        o.put("provider", provider);
        o.put("time", fix.time);
        o.put("elapsedRealtimeMs", fix.elapsedRealtimeMs);
        o.put("ageMs", Math.max(0, nowElapsedMs - fix.elapsedRealtimeMs));
        putNullable(o, "latitude", fix.latitude);
        putNullable(o, "longitude", fix.longitude);
        putNullable(o, "accuracy", fix.accuracy);
        putNullable(o, "altitude", fix.altitude);
        putNullable(o, "verticalAccuracy", fix.verticalAccuracy);
        putNullable(o, "speed", fix.speed);
        putNullable(o, "speedAccuracy", fix.speedAccuracy);
        putNullable(o, "bearing", fix.bearing);
        putNullable(o, "bearingAccuracy", fix.bearingAccuracy);
        putNullable(o, "isMock", fix.isMock);
        putNullable(o, "androidProvider", fix.androidProvider);
        return o;
    }

    static JSObject status(Session.Status status) {
        JSObject o = new JSObject();
        o.put("state", status.state);
        putNullable(o, "reason", status.reason);
        putNullable(o, "sessionId", status.sessionId);
        putNullable(o, "provider", status.provider);
        return o;
    }

    /** {@code JSONObject.put(key, null)} removes the key, and it refuses NaN and infinity. */
    private static void putNullable(JSObject object, String key, Object value) {
        boolean notFinite = value instanceof Double && (((Double) value).isNaN() || ((Double) value).isInfinite());
        Object sent = value == null || notFinite ? JSONObject.NULL : value;
        object.put(key, sent);
    }
}
