package run.teraya.foregroundgeolocation;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.location.Location;
import com.getcapacitor.JSObject;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
public class FixMapperTest {

    private static Location location() {
        Location location = new Location("fused");
        location.setLatitude(0.5);
        location.setLongitude(1.5);
        location.setTime(1000);
        location.setElapsedRealtimeNanos(2_000_000_000L);
        return location;
    }

    @Test
    @Config(sdk = 34)
    public void absentValuesStayNullAndAreSentAsNull() {
        Fix fix = FixMapper.from(location());

        assertNull(fix.accuracy);
        assertNull(fix.speed);
        assertNull(fix.bearing);
        assertNull(fix.speedAccuracy);
        assertNull(fix.bearingAccuracy);
        JSObject payload = Payloads.location(fix, "s", "google_fused", 2500);
        for (String key : new String[] { "accuracy", "altitude", "speed", "speedAccuracy", "bearing", "bearingAccuracy" }) {
            assertTrue(key + " must be present", payload.has(key));
            assertEquals(key, JSONObject.NULL, payload.opt(key));
        }
        assertEquals(500L, ((Number) payload.opt("ageMs")).longValue());
    }

    @Test
    @Config(sdk = 34)
    public void aRealZeroStaysZero() {
        Location location = location();
        location.setSpeed(0);
        location.setBearing(0);

        Fix fix = FixMapper.from(location);

        assertEquals(Double.valueOf(0), fix.speed);
        assertEquals(Double.valueOf(0), fix.bearing);
    }

    @Test
    @Config(sdk = 34)
    public void accuraciesArePassedThroughFromAndroid8() {
        Location location = location();
        location.setSpeed(2);
        location.setSpeedAccuracyMetersPerSecond(1);
        location.setBearing(90);
        location.setBearingAccuracyDegrees(15);

        Fix fix = FixMapper.from(location);

        assertEquals(Double.valueOf(1), fix.speedAccuracy);
        assertEquals(Double.valueOf(15), fix.bearingAccuracy);
    }

    @Test
    @Config(sdk = 24)
    public void worksOnAndroid7WithoutTheAccuracies() {
        Location location = location();
        location.setSpeed(2);

        Fix fix = FixMapper.from(location);

        assertEquals(Double.valueOf(2), fix.speed);
        assertNull(fix.speedAccuracy);
        assertNull(fix.bearingAccuracy);
        assertNull(fix.verticalAccuracy);
    }
}
