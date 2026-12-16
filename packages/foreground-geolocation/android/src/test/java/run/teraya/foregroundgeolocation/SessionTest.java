package run.teraya.foregroundgeolocation;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.Before;
import org.junit.Test;

public class SessionTest {

    private static final class FakeProvider implements LocationProvider {

        Listener listener;
        boolean stopped;

        @Override
        public void start(StartConfig config, Listener listener) {
            this.listener = listener;
        }

        @Override
        public void stop() {
            stopped = true;
        }
    }

    private final List<FakeProvider> runs = new ArrayList<>();
    private final List<Fix> fixes = new ArrayList<>();
    private final List<String> statuses = new ArrayList<>();
    private Availability availability = Availability.AVAILABLE;
    private boolean permission = true;
    private boolean locationEnabled = true;
    private Session session;

    @Before
    public void setUp() {
        ProviderRegistry registry = new ProviderRegistry();
        registry.register(
            new LocationProvider.Factory() {
                @Override
                public String id() {
                    return "google_fused";
                }

                @Override
                public Availability availability() {
                    return availability;
                }

                @Override
                public LocationProvider create() {
                    FakeProvider provider = new FakeProvider();
                    runs.add(provider);
                    return provider;
                }
            }
        );
        session = new Session(
            registry,
            new Session.Device() {
                @Override
                public boolean hasPrecisePermission() {
                    return permission;
                }

                @Override
                public boolean isLocationEnabled() {
                    return locationEnabled;
                }
            },
            new Session.Output() {
                @Override
                public void onFix(Fix fix, String sessionId, String provider) {
                    fixes.add(fix);
                }

                @Override
                public void onStatus(Session.Status status) {
                    statuses.add(status.reason == null ? status.state : status.state + ":" + status.reason);
                }
            }
        );
    }

    private static StartConfig config(String provider) throws InvalidOptionException {
        return StartConfig.create(provider, null, null, null, null, null, null);
    }

    private static Fix fix() {
        return new Fix(1, 1, 0, 0, null, null, null, null, null, null, null, null, null);
    }

    private String lastStatus() {
        return statuses.get(statuses.size() - 1);
    }

    private void expectRefusal(StartConfig config, String code) {
        try {
            session.start(config);
            fail("expected " + code);
        } catch (Session.StartRefused e) {
            assertEquals(code, e.code);
        }
    }

    @Test
    public void deliversPositionsOfTheRunningSession() throws Exception {
        session.start(config(null));
        runs.get(0).listener.onFix(fix());
        runs.get(0).listener.onFix(fix());

        assertEquals(2, fixes.size());
        assertEquals(Arrays.asList("searching", "active"), statuses);
    }

    @Test
    public void dropsPositionsArrivingAfterStop() throws Exception {
        session.start(config(null));
        session.stop();
        runs.get(0).listener.onFix(fix());

        assertEquals(0, fixes.size());
        assertTrue(runs.get(0).stopped);
        assertEquals(Arrays.asList("searching", "stopped:requested"), statuses);
        assertEquals("stopped", session.status().state);
    }

    @Test
    public void dropsUpdatesOfAPreviousSession() throws Exception {
        String first = session.start(config(null));
        session.stop();
        String second = session.start(config(null));
        runs.get(0).listener.onFix(fix());
        runs.get(0).listener.onFailure("provider-error");

        assertEquals(0, fixes.size());
        assertNotEquals(first, second);
        assertEquals(second, session.status().sessionId);
    }

    @Test
    public void stopsTheProviderInTheBackgroundAndResumesTheSameSession() throws Exception {
        String sessionId = session.start(config(null));
        session.pause();
        runs.get(0).listener.onFix(fix());
        assertTrue(runs.get(0).stopped);
        assertEquals("paused", session.status().state);

        session.resume();
        assertEquals(2, runs.size());
        runs.get(1).listener.onFix(fix());

        assertEquals(1, fixes.size());
        assertEquals(sessionId, session.status().sessionId);
    }

    @Test
    public void resumingDoesNotRunASecondProvider() throws Exception {
        session.start(config(null));
        session.resume();

        assertEquals(1, runs.size());
    }

    @Test
    public void resumingDoesNotRestartAStoppedSession() throws Exception {
        session.start(config(null));
        session.pause();
        session.stop();
        session.resume();

        assertEquals(1, runs.size());
    }

    @Test
    public void startedInTheBackgroundWaitsForTheAppToBeVisible() throws Exception {
        session.pause();
        session.start(config(null));
        assertEquals(0, runs.size());

        session.resume();
        assertEquals(1, runs.size());
    }

    @Test
    public void endsWhenThePermissionIsGoneOnResume() throws Exception {
        session.start(config(null));
        session.pause();
        permission = false;
        session.resume();

        assertEquals(1, runs.size());
        assertEquals("stopped:permission-revoked", lastStatus());
    }

    @Test
    public void unavailabilityIsASearchNotAnError() throws Exception {
        session.start(config(null));
        runs.get(0).listener.onFix(fix());
        runs.get(0).listener.onAvailabilityChanged(false);
        locationEnabled = false;
        runs.get(0).listener.onAvailabilityChanged(false);

        assertEquals(Arrays.asList("searching", "active", "searching:no-position", "searching:location-off"), statuses);
    }

    @Test
    public void availabilityComingBackClearsTheReason() throws Exception {
        session.start(config(null));
        runs.get(0).listener.onAvailabilityChanged(false);
        runs.get(0).listener.onAvailabilityChanged(true);
        runs.get(0).listener.onAvailabilityChanged(true);

        assertEquals(Arrays.asList("searching", "searching:no-position", "searching"), statuses);
    }

    @Test
    public void resumingWithLocationTurnedOffSaysSo() throws Exception {
        session.start(config(null));
        session.pause();
        locationEnabled = false;
        session.resume();

        assertEquals("searching:location-off", lastStatus());
    }

    @Test
    public void aProviderFailureEndsTheSession() throws Exception {
        session.start(config(null));
        runs.get(0).listener.onFailure("provider-error");

        assertEquals("stopped:provider-error", lastStatus());
        assertEquals("stopped", session.status().state);
    }

    @Test
    public void refusesToStart() throws Exception {
        expectRefusal(config("gnss"), "UNSUPPORTED_PROVIDER");
        permission = false;
        expectRefusal(config(null), "PRECISE_PERMISSION_REQUIRED");
        permission = true;
        availability = Availability.unavailable("services-missing");
        expectRefusal(config(null), "PROVIDER_UNAVAILABLE");
        availability = Availability.AVAILABLE;
        locationEnabled = false;
        expectRefusal(config(null), "LOCATION_SETTINGS_OFF");
        locationEnabled = true;
        session.start(config(null));
        expectRefusal(config(null), "ALREADY_RUNNING");

        assertEquals(1, runs.size());
    }
}
