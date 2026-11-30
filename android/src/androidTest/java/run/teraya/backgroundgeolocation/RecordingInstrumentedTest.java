package run.teraya.backgroundgeolocation;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import android.Manifest;
import android.app.UiAutomation;
import android.content.Context;
import android.content.Intent;
import android.location.Criteria;
import android.location.Location;
import android.location.LocationManager;
import android.location.provider.ProviderProperties;
import android.os.Build;
import android.os.ParcelFileDescriptor;
import android.os.Process;
import android.os.SystemClock;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.rule.GrantPermissionRule;
import java.io.File;
import java.io.FileInputStream;
import java.util.List;
import java.util.concurrent.Callable;
import org.junit.After;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

/**
 * End-to-end tests of the recording service on a device or emulator, without a WebView: positions
 * are injected through a mock GPS provider. Run with: npm run test:device (needs a running
 * emulator or a connected device). The "phase" tests are run by that script, one process each.
 */
@RunWith(AndroidJUnit4.class)
public class RecordingInstrumentedTest {

    @Rule
    public GrantPermissionRule permissions =
        Build.VERSION.SDK_INT >= 33
            ? GrantPermissionRule.grant(
                  Manifest.permission.ACCESS_FINE_LOCATION,
                  Manifest.permission.ACCESS_COARSE_LOCATION,
                  Manifest.permission.POST_NOTIFICATIONS
              )
            : GrantPermissionRule.grant(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION);

    private Context context;
    private LocationManager lm;
    private LocationStore store;
    private double lat = 45.0;

    @Before
    public void setUp() throws Exception {
        context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        store = LocationStore.get(context);
        // A previous failed test may have left a session: tests start from a clean device.
        if (!"verify".equals(phase())) {
            LocationService.stopRecording(context, "stop_call");
            store.clear();
        }
        shell("appops set " + context.getPackageName() + " android:mock_location allow");
        lm = (LocationManager) context.getSystemService(Context.LOCATION_SERVICE);
        try {
            lm.removeTestProvider(LocationManager.GPS_PROVIDER);
        } catch (RuntimeException ignored) {
            // none registered
        }
        if (Build.VERSION.SDK_INT >= 31) {
            lm.addTestProvider(
                LocationManager.GPS_PROVIDER,
                false,
                false,
                false,
                false,
                true,
                true,
                true,
                ProviderProperties.POWER_USAGE_LOW,
                ProviderProperties.ACCURACY_FINE
            );
        } else {
            lm.addTestProvider(
                LocationManager.GPS_PROVIDER,
                false,
                false,
                false,
                false,
                true,
                true,
                true,
                Criteria.POWER_LOW,
                Criteria.ACCURACY_FINE
            );
        }
        lm.setTestProviderEnabled(LocationManager.GPS_PROVIDER, true);
    }

    @After
    public void tearDown() throws Exception {
        try {
            LocationService.stopRecording(context, "stop_call");
            lm.removeTestProvider(LocationManager.GPS_PROVIDER);
        } catch (RuntimeException ignored) {
            // already gone
        }
        shell("input keyevent KEYCODE_WAKEUP");
    }

    // ---- helpers ------------------------------------------------------------------------

    private static String phase() {
        return InstrumentationRegistry.getArguments().getString("phase", "");
    }

    private static String shell(String command) throws Exception {
        UiAutomation ui = InstrumentationRegistry.getInstrumentation().getUiAutomation();
        ParcelFileDescriptor fd = ui.executeShellCommand(command);
        try (FileInputStream in = new FileInputStream(fd.getFileDescriptor())) {
            java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
            byte[] buffer = new byte[1024];
            int n;
            while ((n = in.read(buffer)) != -1) {
                out.write(buffer, 0, n);
            }
            return out.toString();
        }
    }

    private StartConfig config(Double maxAccuracy, int max) throws Exception {
        return StartConfig.create("Recording", "Test", "Stop", null, null, null, 100.0, 1.0, 3000.0, maxAccuracy, (double) max);
    }

    private String start(StartConfig config) throws Exception {
        String id = Recording.start(context, config, true);
        waitFor("service running", () -> LocationService.isActive() && "running".equals(Payloads.status(context).optString("state")));
        SystemClock.sleep(500);
        assertTrue(!"inactive".equals(status("gps"))); // recording: ok, searching or disabled
        return id;
    }

    /** Injects one position about 20 m north of the previous one. */
    private void push(double accuracy) {
        lat += 0.0002;
        Location l = new Location(LocationManager.GPS_PROVIDER);
        l.setLatitude(lat);
        l.setLongitude(6.0);
        l.setAccuracy((float) accuracy);
        l.setAltitude(300);
        l.setTime(System.currentTimeMillis());
        l.setElapsedRealtimeNanos(SystemClock.elapsedRealtimeNanos());
        lm.setTestProviderLocation(LocationManager.GPS_PROVIDER, l);
    }

    /** Injects n positions, waiting for each one to be handled (stored or discarded). */
    private void pushMany(int n, double accuracy) throws Exception {
        for (int i = 0; i < n; i++) {
            int before = handled();
            long pushedAt = SystemClock.elapsedRealtime();
            push(accuracy);
            waitFor("position " + (i + 1) + " handled", () -> handled() > before || !LocationService.isActive());
            // The system drops mock fixes closer than about a second: keep a realistic 1 Hz.
            SystemClock.sleep(Math.max(0, 1100 - (SystemClock.elapsedRealtime() - pushedAt)));
        }
    }

    private int handled() {
        org.json.JSONObject status = Payloads.status(context);
        return status.optInt("storedCount") + status.optInt("discardedCount");
    }

    private static void waitFor(String what, Callable<Boolean> condition) throws Exception {
        long end = SystemClock.elapsedRealtime() + 15000;
        while (SystemClock.elapsedRealtime() < end) {
            if (condition.call()) {
                return;
            }
            SystemClock.sleep(200);
        }
        fail("Timeout waiting for: " + what);
    }

    private List<StoredLocation> readAll(String sessionId) throws Exception {
        java.util.ArrayList<StoredLocation> all = new java.util.ArrayList<>();
        long after = 0;
        for (;;) {
            LocationStore.Page page = Recording.locations(context, sessionId, after, 3);
            all.addAll(page.locations);
            if (!page.hasMore) {
                return all;
            }
            after = page.locations.get(page.locations.size() - 1).seq;
        }
    }

    private String status(String key) {
        return Payloads.status(context).optString(key);
    }

    // ---- tests --------------------------------------------------------------------------

    @Test
    public void recordsWithTheScreenOffAndReadsInOrderByBatches() throws Exception {
        String id = start(config(null, 1000));
        shell("input keyevent KEYCODE_SLEEP");
        SystemClock.sleep(1500);
        pushMany(12, 5);
        Recording.stop(context);
        assertEquals("stopped", status("state"));
        assertEquals("stop_call", status("stopReason"));
        assertEquals("inactive", status("gps"));
        List<StoredLocation> all = readAll(id);
        assertEquals(12, all.size());
        long previousSeq = 0;
        long previousElapsed = 0;
        for (StoredLocation l : all) {
            assertTrue(l.seq > previousSeq);
            assertTrue(l.fix.elapsedRealtimeMs > previousElapsed);
            assertEquals(0, l.segment);
            assertEquals(Boolean.TRUE, l.fix.isMock); // mock positions are recorded, and flagged
            previousSeq = l.seq;
            previousElapsed = l.fix.elapsedRealtimeMs;
        }
    }

    @Test
    public void recordsWhenTheAppIsInTheBackground() throws Exception {
        String id = start(config(null, 1000));
        shell("input keyevent KEYCODE_HOME");
        SystemClock.sleep(1000);
        pushMany(5, 5);
        Recording.stop(context);
        assertEquals(5, readAll(id).size());
    }

    @Test
    public void accuracyFilterKeepsOnlyPrecisePositions() throws Exception {
        String id = start(config(20.0, 1000));
        pushMany(4, 5);
        pushMany(3, 80);
        Recording.stop(context);
        assertEquals(4, readAll(id).size());
        assertEquals("3", status("discardedCount"));
    }

    @Test
    public void aGpsLossOpensANewSegment() throws Exception {
        String id = start(config(null, 1000));
        pushMany(3, 5);
        SystemClock.sleep(4500); // longer than the 3 s gap threshold
        pushMany(3, 5);
        Recording.stop(context);
        List<StoredLocation> all = readAll(id);
        assertEquals(6, all.size());
        assertEquals(0, all.get(2).segment);
        assertEquals(1, all.get(3).segment);
    }

    @Test
    public void stopFromTheNotificationStopsTheRecordingAndKeepsTheData() throws Exception {
        String id = start(config(null, 1000));
        pushMany(3, 5);
        // The notification button starts the service with this action.
        context.startService(new Intent(context, LocationService.class).setAction(LocationService.ACTION_STOP));
        waitFor("stopped", () -> "stopped".equals(status("state")));
        assertEquals("notification", status("stopReason"));
        assertEquals(3, readAll(id).size());
    }

    @Test
    public void nothingIsCollectedAfterStop() throws Exception {
        String id = start(config(null, 1000));
        pushMany(3, 5);
        Recording.stop(context);
        pushMany(5, 5);
        assertEquals(3, readAll(id).size());
        assertFalse(LocationService.isActive());
    }

    @Test
    public void startRefusesWhileAPreviousSessionIsStoredAndNeverDeletesIt() throws Exception {
        String id = start(config(null, 1000));
        pushMany(2, 5);
        try {
            Recording.start(context, config(null, 1000), true);
            fail("ALREADY_RUNNING expected");
        } catch (Recording.ApiException e) {
            assertEquals("ALREADY_RUNNING", e.code);
        }
        Recording.stop(context);
        try {
            Recording.start(context, config(null, 1000), true);
            fail("SESSION_EXISTS expected");
        } catch (Recording.ApiException e) {
            assertEquals("SESSION_EXISTS", e.code);
        }
        assertEquals(2, readAll(id).size()); // still there
        try {
            Recording.clear(context, "another-session");
            fail("SESSION_MISMATCH expected");
        } catch (Recording.ApiException e) {
            assertEquals("SESSION_MISMATCH", e.code);
        }
        Recording.clear(context, id);
        assertEquals("idle", status("state"));
        assertEquals("inactive", status("gps"));
        assertNotNull(start(config(null, 1000)));
    }

    @Test
    public void clearIsRefusedWhileRunning() throws Exception {
        start(config(null, 1000));
        try {
            Recording.clear(context, null);
            fail("RUNNING expected");
        } catch (Recording.ApiException e) {
            assertEquals("RUNNING", e.code);
        }
    }

    @Test
    public void startIsRefusedWhenTheAppIsNotVisible() throws Exception {
        try {
            Recording.start(context, config(null, 1000), false);
            fail("NOT_VISIBLE expected");
        } catch (Recording.ApiException e) {
            assertEquals("NOT_VISIBLE", e.code);
        }
        assertEquals("idle", status("state"));
    }

    @Test
    public void bufferOverflowStopsRecordingWithoutDeletingAnything() throws Exception {
        String id = start(config(null, 3));
        pushMany(6, 5);
        waitFor("overflow stop", () -> "stopped".equals(status("state")));
        assertEquals("overflow", status("stopReason"));
        assertEquals("true", status("overflow"));
        List<StoredLocation> all = readAll(id);
        assertEquals(3, all.size());
        assertTrue(all.get(0).seq < all.get(2).seq); // the first positions are kept, none overwritten
    }

    @Test
    public void aStorageWriteErrorStopsTheRecordingAndKeepsWhatWasWritten() throws Exception {
        String id = start(config(null, 1000));
        pushMany(2, 5);
        store.getWritableDatabase().execSQL("ALTER TABLE location RENAME TO location_broken");
        push(5);
        waitFor("the service to stop", () -> !LocationService.isActive());
        store.getWritableDatabase().execSQL("ALTER TABLE location_broken RENAME TO location");
        assertEquals("stopped", status("state"));
        assertEquals("storage_error", status("stopReason"));
        assertEquals(2, readAll(id).size());
    }

    @Test
    public void stopRightAfterStartIsNeverLost() throws Exception {
        String id = Recording.start(context, config(null, 1000), true);
        Recording.stop(context); // before the service took the session over
        waitFor("not active", () -> !LocationService.isActive());
        SystemClock.sleep(1500);
        assertEquals("stopped", status("state"));
        assertEquals("stop_call", status("stopReason"));
        push(5);
        SystemClock.sleep(1500);
        assertEquals(0, readAll(id).size()); // nothing recorded after the stop
    }

    @Test
    public void stopClearStartBackToBackStartsAWorkingNewSession() throws Exception {
        String first = start(config(null, 1000));
        pushMany(2, 5);
        Recording.stop(context);
        Recording.clear(context, first);
        String second = Recording.start(context, config(null, 1000), true);
        waitFor("running", () -> "running".equals(status("state")));
        SystemClock.sleep(800);
        pushMany(3, 5);
        Recording.stop(context);
        assertEquals(3, readAll(second).size());
    }

    @Test
    public void goingToTheBackgroundRightAfterStartKeepsRecording() throws Exception {
        String id = Recording.start(context, config(null, 1000), true);
        shell("input keyevent KEYCODE_HOME");
        waitFor("running", () -> "running".equals(status("state")));
        SystemClock.sleep(800);
        pushMany(3, 5);
        Recording.stop(context);
        assertEquals(3, readAll(id).size());
    }

    // ---- process death: two instrumentation runs, driven by scripts/device-test.mjs --------

    @Test
    public void phase1StartRecordingThenKillTheProcess() throws Exception {
        Assume.assumeTrue("phase1".equals(phase()));
        start(config(null, 1000));
        pushMany(4, 5);
        Process.killProcess(Process.myPid());
    }

    @Test
    public void phase2AfterTheProcessDiedTheSessionIsInterruptedAndTheDataIsKept() throws Exception {
        Assume.assumeTrue("verify".equals(phase()));
        assertEquals("interrupted", status("state"));
        assertEquals("inactive", status("gps"));
        assertTrue(Payloads.status(context).isNull("stopReason"));
        assertEquals("4", status("storedCount"));
        String id = status("sessionId");
        assertEquals(4, readAll(id).size());
        try {
            Recording.start(context, config(null, 1000), true);
            fail("SESSION_EXISTS expected");
        } catch (Recording.ApiException e) {
            assertEquals("SESSION_EXISTS", e.code);
        }
        Recording.clear(context, id);
        assertEquals("idle", status("state"));
    }

    @Test
    public void theDatabaseLivesInTheNoBackupDirectory() {
        File db = new File(context.getNoBackupFilesDir(), LocationStore.FILE_NAME);
        assertTrue(db.exists());
        assertFalse(new File(context.getDatabasePath("x").getParentFile(), LocationStore.FILE_NAME).exists());
    }
}
