package run.teraya.backgroundgeolocation;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.fail;

import org.junit.Test;

public class StartConfigTest {

    private static StartConfig create(
        Double interval,
        Double distance,
        Double gap,
        Double accuracy,
        Double max
    ) throws InvalidOptionException {
        return StartConfig.create("Title", "Text", "Stop", null, null, null, interval, distance, gap, accuracy, max);
    }

    private static void rejects(Double interval, Double distance, Double gap, Double accuracy, Double max) {
        try {
            create(interval, distance, gap, accuracy, max);
            fail("expected INVALID_OPTION");
        } catch (InvalidOptionException expected) {
            // ok
        }
    }

    @Test
    public void appliesTheDocumentedDefaults() throws Exception {
        StartConfig c = create(null, null, null, null, null);
        assertEquals(1000, c.minIntervalMs);
        assertEquals(5.0, c.minDistanceMeters, 0);
        assertEquals(15000, c.gapThresholdMs);
        assertNull(c.maxAccuracyMeters);
        assertEquals(50000, c.maxStoredLocations);
        assertEquals("Location recording", c.channelName);
    }

    @Test
    public void acceptsTheDocumentedRange() throws Exception {
        assertEquals(1, create(null, null, null, null, 1.0).maxStoredLocations);
        assertEquals(500000, create(null, null, null, null, 500000.0).maxStoredLocations);
        assertEquals(100000, create(null, null, null, null, 100000.0).maxStoredLocations);
    }

    @Test
    public void rejectsOutOfRangeAndNonFiniteValues() {
        rejects(null, null, null, null, 0.0);
        rejects(null, null, null, null, 500001.0);
        rejects(null, null, null, null, 10.5);
        rejects(0.0, null, null, null, null);
        rejects(null, -1.0, null, null, null);
        rejects(null, null, Double.NaN, null, null);
        rejects(null, null, null, Double.POSITIVE_INFINITY, null);
        rejects(null, null, null, 0.0, null);
    }

    @Test
    public void requiresTheNotificationTexts() {
        try {
            StartConfig.create(" ", "Text", "Stop", null, null, null, null, null, null, null, null);
            fail("title is required");
        } catch (InvalidOptionException expected) {
            // ok
        }
        try {
            StartConfig.create("T", "Text", null, null, null, null, null, null, null, null, null);
            fail("stopActionLabel is required");
        } catch (InvalidOptionException expected) {
            // ok
        }
    }

    @Test
    public void providerIntervalNeverExceedsHalfTheGapThreshold() throws Exception {
        assertEquals(1000, create(null, null, null, null, null).providerIntervalMs());
        assertEquals(7500, create(60000.0, null, null, null, null).providerIntervalMs());
    }
}
