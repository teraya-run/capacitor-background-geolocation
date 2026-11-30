package run.teraya.backgroundgeolocation;

import android.content.Context;
import com.getcapacitor.JSObject;

/** Builds the JSON objects of the public API (see src/definitions.ts). */
final class Payloads {

    private Payloads() {}

    static JSObject location(StoredLocation l) {
        JSObject o = new JSObject();
        o.put("seq", l.seq);
        o.put("sessionId", l.sessionId);
        o.put("segment", l.segment);
        o.put("time", l.fix.time);
        o.put("elapsedRealtimeMs", l.fix.elapsedRealtimeMs);
        o.put("latitude", l.fix.latitude);
        o.put("longitude", l.fix.longitude);
        o.put("accuracy", l.fix.accuracy);
        o.put("altitude", l.fix.altitude == null ? org.json.JSONObject.NULL : l.fix.altitude);
        o.put("speed", l.fix.speed == null ? org.json.JSONObject.NULL : l.fix.speed);
        o.put("bearing", l.fix.bearing == null ? org.json.JSONObject.NULL : l.fix.bearing);
        o.put("isMock", l.fix.isMock == null ? org.json.JSONObject.NULL : l.fix.isMock);
        return o;
    }

    /**
     * Current status. A stored session still marked running while no recording service is alive
     * in this process means the process ended without a stop: it is reported (and recorded) as
     * interrupted, never as a stale running.
     */
    static JSObject status(Context context) {
        LocationStore store = LocationStore.get(context);
        SessionInfo s = store.getSession();
        if (s != null && SessionInfo.RUNNING.equals(s.state) && !LocationService.isActive()) {
            store.markInterrupted(s.sessionId);
            s = store.getSession();
        }
        JSObject o = new JSObject();
        if (s == null) {
            o.put("state", "idle");
            o.put("sessionId", org.json.JSONObject.NULL);
            o.put("startedAt", org.json.JSONObject.NULL);
            o.put("stoppedAt", org.json.JSONObject.NULL);
            o.put("stopReason", org.json.JSONObject.NULL);
            o.put("gps", "searching");
            o.put("storedCount", 0);
            o.put("discardedCount", 0);
            o.put("lastLocationTime", org.json.JSONObject.NULL);
            o.put("overflow", false);
            return o;
        }
        boolean running = SessionInfo.RUNNING.equals(s.state);
        o.put("state", s.state);
        o.put("sessionId", s.sessionId);
        o.put("startedAt", s.startedAt);
        o.put("stoppedAt", s.stoppedAt == null ? org.json.JSONObject.NULL : s.stoppedAt);
        o.put("stopReason", s.stopReason == null ? org.json.JSONObject.NULL : s.stopReason);
        o.put("gps", running ? LocationService.gpsState() : "searching");
        o.put("storedCount", store.count(s.sessionId));
        o.put("discardedCount", running ? LocationService.discardedCount(s.discardedCount) : s.discardedCount);
        Long last = store.lastLocationTime(s.sessionId);
        o.put("lastLocationTime", last == null ? org.json.JSONObject.NULL : last);
        o.put("overflow", "overflow".equals(s.stopReason));
        return o;
    }
}
