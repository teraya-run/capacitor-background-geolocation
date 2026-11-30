package run.teraya.backgroundgeolocation;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.List;
import org.junit.Test;

public class RecorderTest {

    /** In-memory repository that can be told to fail. */
    private static final class FakeRepository implements LocationRepository {

        final List<Integer> segments = new ArrayList<>();
        boolean failing;
        long next = 1;

        @Override
        public long insert(String sessionId, int segment, Fix fix) {
            if (failing) {
                throw new StorageException("disk full", null);
            }
            segments.add(segment);
            return next++;
        }
    }

    private static StartConfig config(Double maxAccuracy, int max) throws InvalidOptionException {
        return StartConfig.create("t", "x", "Stop", null, null, null, 1000.0, 5.0, 15000.0, maxAccuracy, (double) max);
    }

    /** A fix {@code seconds} after the start, {@code meters} north of the origin. */
    private static Fix fix(long seconds, double meters, double accuracy) {
        return new Fix(
            1_700_000_000_000L + seconds * 1000,
            100_000 + seconds * 1000,
            45.0 + meters / 111_195.0,
            6.0,
            accuracy,
            null,
            null,
            null,
            false
        );
    }

    @Test
    public void storesFixesInOrderInOneSegment() throws Exception {
        FakeRepository repo = new FakeRepository();
        Recorder r = new Recorder(config(null, 100), repo, "s", 0);
        for (int i = 0; i < 5; i++) {
            assertEquals(Recorder.Outcome.STORED, r.onFix(fix(i * 2, i * 10, 5)));
            assertEquals(i + 1, r.lastStored.seq);
        }
        assertEquals(5, r.stored());
        assertEquals(List.of(0, 0, 0, 0, 0), repo.segments);
    }

    @Test
    public void accuracyFilterDiscardsAndCountsButNeverStores() throws Exception {
        FakeRepository repo = new FakeRepository();
        Recorder r = new Recorder(config(20.0, 100), repo, "s", 0);
        assertEquals(Recorder.Outcome.DISCARDED_ACCURACY, r.onFix(fix(0, 0, 50)));
        assertEquals(Recorder.Outcome.STORED, r.onFix(fix(1, 10, 20)));
        assertEquals(1, r.stored());
        assertEquals(1, r.discarded());
        assertEquals(1, repo.segments.size());
    }

    @Test
    public void silenceLongerThanTheThresholdStartsANewSegment() throws Exception {
        FakeRepository repo = new FakeRepository();
        Recorder r = new Recorder(config(null, 100), repo, "s", 0);
        r.onFix(fix(0, 0, 5));
        r.onFix(fix(2, 10, 5));
        r.onFix(fix(30, 400, 5)); // 28 s of silence
        r.onFix(fix(32, 410, 5));
        assertEquals(List.of(0, 0, 1, 1), repo.segments);
    }

    @Test
    public void imprecisePositionsDoNotCountAsGpsContact() throws Exception {
        FakeRepository repo = new FakeRepository();
        Recorder r = new Recorder(config(20.0, 100), repo, "s", 0);
        r.onFix(fix(0, 0, 5));
        r.onFix(fix(10, 50, 90)); // rejected
        r.onFix(fix(20, 100, 90)); // rejected
        r.onFix(fix(25, 150, 5)); // 25 s since the last real contact
        assertEquals(List.of(0, 1), repo.segments);
    }

    @Test
    public void standingStillNeverSplitsTheSegment() throws Exception {
        FakeRepository repo = new FakeRepository();
        Recorder r = new Recorder(config(null, 100), repo, "s", 0);
        r.onFix(fix(0, 0, 5));
        for (int s = 1; s <= 120; s++) {
            assertEquals(Recorder.Outcome.SKIPPED, r.onFix(fix(s, 1, 5))); // under 5 m
        }
        assertEquals(Recorder.Outcome.STORED, r.onFix(fix(121, 30, 5)));
        assertEquals(List.of(0, 0), repo.segments);
    }

    @Test
    public void intervalAndStaleFixesAreSkipped() throws Exception {
        Recorder r = new Recorder(config(null, 100), new FakeRepository(), "s", 0);
        r.onFix(fix(10, 0, 5));
        assertEquals(Recorder.Outcome.SKIPPED, r.onFix(new Fix(0, 110_500, 45.001, 6.0, 5, null, null, null, false)));
        assertEquals(Recorder.Outcome.SKIPPED, r.onFix(fix(5, 100, 5))); // older than the last fix
    }

    @Test
    public void bufferFullStopsAfterStoringTheLastPosition() throws Exception {
        FakeRepository repo = new FakeRepository();
        Recorder r = new Recorder(config(null, 3), repo, "s", 0);
        assertEquals(Recorder.Outcome.STORED, r.onFix(fix(0, 0, 5)));
        assertEquals(Recorder.Outcome.STORED, r.onFix(fix(2, 10, 5)));
        assertEquals(Recorder.Outcome.STORED_THEN_FULL, r.onFix(fix(4, 20, 5)));
        assertEquals(3, repo.segments.size()); // nothing overwritten, nothing deleted
    }

    @Test
    public void storageFailureIsReportedAndStoresNothing() throws Exception {
        FakeRepository repo = new FakeRepository();
        Recorder r = new Recorder(config(null, 100), repo, "s", 0);
        r.onFix(fix(0, 0, 5));
        repo.failing = true;
        assertEquals(Recorder.Outcome.STORAGE_ERROR, r.onFix(fix(2, 10, 5)));
        assertEquals(1, r.stored());
    }

    @Test
    public void mockPositionsAreRecordedLikeAnyOther() throws Exception {
        FakeRepository repo = new FakeRepository();
        Recorder r = new Recorder(config(null, 100), repo, "s", 0);
        Fix mock = new Fix(1, 1000, 45.0, 6.0, 5, null, null, null, true);
        assertEquals(Recorder.Outcome.STORED, r.onFix(mock));
        assertTrue(r.lastStored.fix.isMock);
    }

    @Test
    public void lastLocationTimeFollowsTheLastStoredFix() throws Exception {
        Recorder r = new Recorder(config(null, 100), new FakeRepository(), "s", 0);
        assertNull(r.lastLocationTime());
        Fix f = fix(0, 0, 5);
        r.onFix(f);
        assertEquals(Long.valueOf(f.time), r.lastLocationTime());
    }
}
