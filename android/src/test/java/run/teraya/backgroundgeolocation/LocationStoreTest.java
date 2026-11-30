package run.teraya.backgroundgeolocation;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import android.content.Context;
import androidx.test.core.app.ApplicationProvider;
import java.util.List;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

@RunWith(RobolectricTestRunner.class)
public class LocationStoreTest {

    private Context context;
    private LocationStore store;
    private final StartConfig config = config();

    private static StartConfig config() {
        try {
            return StartConfig.create("T", "x", "Stop", "icon", "Chan", "Desc", 1000.0, 5.0, 15000.0, 30.0, 10.0);
        } catch (InvalidOptionException e) {
            throw new IllegalStateException(e);
        }
    }

    private static Fix fix(int i) {
        return new Fix(1000L + i, 5000L + i, 45.0 + i * 1e-5, 6.0, 4.5, i % 2 == 0 ? 300.0 : null, 2.0, null, i == 3);
    }

    @Before
    public void open() {
        context = ApplicationProvider.getApplicationContext();
        store = new LocationStore(context, "test-" + System.nanoTime() + ".db");
    }

    @After
    public void close() {
        store.close();
    }

    @Test
    public void startsIdle() {
        assertNull(store.getSession());
    }

    @Test
    public void sessionRoundTripsItsConfiguration() {
        store.createSession("abc", 42L, config);
        SessionInfo s = store.getSession();
        assertEquals("abc", s.sessionId);
        assertEquals(SessionInfo.RUNNING, s.state);
        assertEquals(42L, s.startedAt);
        assertEquals("Chan", s.config.channelName);
        assertEquals("icon", s.config.smallIcon);
        assertEquals(Double.valueOf(30.0), s.config.maxAccuracyMeters);
        assertEquals(10, s.config.maxStoredLocations);
    }

    @Test
    public void onlyOneSessionIsStoredAtATime() {
        store.createSession("a", 1L, config);
        try {
            store.createSession("b", 2L, config);
            fail("a second session must be refused");
        } catch (StorageException expected) {
            assertEquals("a", store.getSession().sessionId);
        }
    }

    @Test
    public void readsPositionsInOrderByBatchesWithACursor() {
        store.createSession("s", 1L, config);
        for (int i = 0; i < 7; i++) {
            store.insert("s", i < 4 ? 0 : 1, fix(i));
        }
        LocationStore.Page first = store.query("s", 0, 3);
        assertEquals(3, first.locations.size());
        assertTrue(first.hasMore);
        LocationStore.Page second = store.query("s", first.locations.get(2).seq, 3);
        assertTrue(second.hasMore);
        LocationStore.Page third = store.query("s", second.locations.get(2).seq, 3);
        assertFalse(third.hasMore);
        assertEquals(1, third.locations.size());
        long previous = 0;
        for (LocationStore.Page p : new LocationStore.Page[] { first, second, third }) {
            for (StoredLocation l : p.locations) {
                assertTrue(l.seq > previous);
                previous = l.seq;
            }
        }
        assertEquals(7, store.count("s"));
        assertEquals(Long.valueOf(1006L), store.lastLocationTime("s"));
        assertEquals(1, third.locations.get(0).segment);
    }

    @Test
    public void preservesNullableFieldsAndTheMockFlag() {
        store.createSession("s", 1L, config);
        for (int i = 0; i < 4; i++) {
            store.insert("s", 0, fix(i));
        }
        List<StoredLocation> all = store.query("s", 0, 10).locations;
        assertEquals(Double.valueOf(300.0), all.get(0).fix.altitude);
        assertNull(all.get(1).fix.altitude);
        assertNull(all.get(0).fix.bearing);
        assertTrue(all.get(3).fix.isMock);
        assertFalse(all.get(0).fix.isMock);
    }

    @Test
    public void stopKeepsThePositions() {
        store.createSession("s", 1L, config);
        store.insert("s", 0, fix(0));
        store.markStopped("s", "stop_call", 99L, 2);
        SessionInfo s = store.getSession();
        assertEquals(SessionInfo.STOPPED, s.state);
        assertEquals("stop_call", s.stopReason);
        assertEquals(Long.valueOf(99L), s.stoppedAt);
        assertEquals(2, s.discardedCount);
        assertEquals(1, store.count("s"));
    }

    @Test
    public void interruptedKeepsThePositionsAndHasNoReason() {
        store.createSession("s", 1L, config);
        store.insert("s", 0, fix(0));
        store.markInterrupted("s");
        SessionInfo s = store.getSession();
        assertEquals(SessionInfo.INTERRUPTED, s.state);
        assertNull(s.stopReason);
        assertNull(s.stoppedAt);
        assertEquals(1, store.count("s"));
    }

    @Test
    public void aStoppedSessionCannotBecomeInterrupted() {
        store.createSession("s", 1L, config);
        store.markStopped("s", "overflow", 5L, 0);
        store.markInterrupted("s");
        assertEquals(SessionInfo.STOPPED, store.getSession().state);
    }

    @Test
    public void clearDeletesEverythingButNeverReusesSequenceNumbers() {
        store.createSession("s", 1L, config);
        long last = 0;
        for (int i = 0; i < 3; i++) {
            last = store.insert("s", 0, fix(i));
        }
        store.markStopped("s", "stop_call", 5L, 0);
        store.clear();
        assertNull(store.getSession());
        assertEquals(0, store.count("s"));
        store.createSession("t", 2L, config);
        assertTrue(store.insert("t", 0, fix(0)) > last);
    }

    @Test
    public void positionsOfAnotherSessionAreNotReturned() {
        store.createSession("s", 1L, config);
        store.insert("s", 0, fix(0));
        assertEquals(0, store.query("other", 0, 10).locations.size());
    }

    @Test
    public void aStaleRunningSessionIsReportedInterruptedNeverRunning() {
        LocationStore shared = LocationStore.get(context);
        shared.clear();
        shared.createSession("zombie", 1L, config);
        shared.insert("zombie", 0, fix(0));
        LocationService.setActive(false); // a new process: no service is alive
        assertEquals("interrupted", Payloads.status(context).optString("state"));
        assertEquals(1, Payloads.status(context).optInt("storedCount"));
        shared.clear();
    }

    @Test
    public void aLiveSessionIsReportedRunning() {
        LocationStore shared = LocationStore.get(context);
        shared.clear();
        LocationService.setActive(true);
        shared.createSession("live", 1L, config);
        assertEquals("running", Payloads.status(context).optString("state"));
        LocationService.setActive(false);
        shared.clear();
    }

    @Test
    public void aCorruptDatabaseIsRenamedAndKeptNeverDeleted() throws Exception {
        String name = "corrupt-" + System.nanoTime() + ".db";
        LocationStore first = new LocationStore(context, name);
        first.createSession("s", 1L, config);
        first.insert("s", 0, fix(0));
        first.close();
        java.io.File file = new java.io.File(context.getNoBackupFilesDir(), name);
        try (java.io.FileOutputStream out = new java.io.FileOutputStream(file)) {
            out.write(new byte[8192]);
            out.write("this is not a database".getBytes());
        }
        LocationStore second = new LocationStore(context, name);
        try {
            second.getSession(); // the corruption is detected here (this call may fail once)
        } catch (RuntimeException expected) {
            // the next access works on a fresh database
        }
        second.close();
        LocationStore third = new LocationStore(context, name);
        assertNull(third.getSession()); // a fresh empty database
        third.close();
        boolean kept = false;
        for (java.io.File f : context.getNoBackupFilesDir().listFiles()) {
            kept |= f.getName().startsWith(name + ".corrupt-");
        }
        assertTrue("the corrupt file must be kept", kept);
    }

    @Test
    public void abortStartRemovesOnlyASessionThatNeverRecorded() {
        store.createSession("empty", 1L, config);
        store.abortStart("empty");
        assertNull(store.getSession());
        store.createSession("used", 2L, config);
        store.insert("used", 0, fix(0));
        store.abortStart("used");
        assertEquals("used", store.getSession().sessionId);
        assertEquals(1, store.count("used"));
    }

    @Test
    public void clearIsTheOnlyDeletionOfTheStore() {
        for (java.lang.reflect.Method m : LocationStore.class.getDeclaredMethods()) {
            String name = m.getName().toLowerCase();
            assertFalse(m.getName(), name.contains("delete") || name.contains("remove") || name.contains("purge") || name.contains("trim"));
        }
    }
}
