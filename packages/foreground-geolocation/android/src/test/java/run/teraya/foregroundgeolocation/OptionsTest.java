package run.teraya.foregroundgeolocation;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import com.google.android.gms.common.ConnectionResult;
import com.google.android.gms.location.LocationRequest;
import com.google.android.gms.location.Priority;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

@RunWith(RobolectricTestRunner.class)
public class OptionsTest {

    @Test
    public void defaultsAskForHighAccuracyAboutOncePerSecond() throws Exception {
        StartConfig config = StartConfig.create(null, null, null, null, null, null, null);
        LocationRequest request = GoogleFusedProvider.request(config);

        assertEquals("google_fused", config.provider);
        assertEquals(Priority.PRIORITY_HIGH_ACCURACY, request.getPriority());
        assertEquals(1000, request.getIntervalMillis());
        assertEquals(500, request.getMinUpdateIntervalMillis());
        // Batching would need a delay of at least twice the interval.
        assertTrue(request.getMaxUpdateDelayMillis() < 2 * request.getIntervalMillis());
        assertFalse(request.isWaitForAccurateLocation());
    }

    @Test
    public void aShortIntervalLowersTheDefaultMinimum() throws Exception {
        assertEquals(200, StartConfig.create(null, null, 200.0, null, null, null, null).minIntervalMs);
    }

    @Test
    public void rejectsInvalidOptions() {
        assertInvalid("medium", null, null, null);
        assertInvalid(null, 50.0, null, null);
        assertInvalid(null, Double.NaN, null, null);
        assertInvalid(null, 1000.0, 2000.0, null);
        assertInvalid(null, null, null, -1.0);
    }

    private static void assertInvalid(String accuracy, Double interval, Double minInterval, Double distance) {
        try {
            StartConfig.create(null, accuracy, interval, minInterval, distance, null, null);
            fail("expected InvalidOptionException");
        } catch (InvalidOptionException expected) {
            // expected
        }
    }

    @Test
    public void everyPlayServicesFailureHasAReason() {
        assertNull(GoogleFusedProvider.fromConnectionResult(ConnectionResult.SUCCESS).reason);
        int[] failures = {
            ConnectionResult.SERVICE_MISSING,
            ConnectionResult.SERVICE_VERSION_UPDATE_REQUIRED,
            ConnectionResult.SERVICE_DISABLED,
            ConnectionResult.SERVICE_INVALID,
            ConnectionResult.SERVICE_UPDATING,
            ConnectionResult.INTERNAL_ERROR
        };
        for (int code : failures) {
            assertTrue(GoogleFusedProvider.fromConnectionResult(code).reason.startsWith("services-"));
        }
    }
}
