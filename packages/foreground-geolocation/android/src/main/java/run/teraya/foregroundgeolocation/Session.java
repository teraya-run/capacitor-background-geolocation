package run.teraya.foregroundgeolocation;

import java.util.UUID;

/**
 * The one active session. It guarantees that a single provider feeds the output at a time, that
 * nothing is delivered after a stop or while the app is in the background, and that late updates of
 * a previous run are dropped.
 */
final class Session {

    interface Output {
        void onFix(Fix fix, String sessionId, String provider);

        void onStatus(Status status);
    }

    /** What the session asks the device before (re)starting a provider. */
    interface Device {
        boolean hasPrecisePermission();

        boolean isLocationEnabled();
    }

    static final class Status {

        final String state;
        final String reason;
        final String sessionId;
        final String provider;

        Status(String state, String reason, String sessionId, String provider) {
            this.state = state;
            this.reason = reason;
            this.sessionId = sessionId;
            this.provider = provider;
        }
    }

    static final class StartRefused extends Exception {

        final String code;
        final String reason;

        StartRefused(String code, String message, String reason) {
            super(message);
            this.code = code;
            this.reason = reason;
        }
    }

    private static final Status IDLE = new Status("stopped", null, null, null);

    private final ProviderRegistry registry;
    private final Device device;
    private final Output output;

    private StartConfig config;
    private String sessionId;
    private LocationProvider provider;
    /** Identifier of the provider actually running, which positions carry. */
    private String source;
    private int generation;
    private boolean visible = true;
    private Status status = IDLE;

    Session(ProviderRegistry registry, Device device, Output output) {
        this.registry = registry;
        this.device = device;
        this.output = output;
    }

    synchronized Status status() {
        return status;
    }

    synchronized String start(StartConfig requested) throws StartRefused {
        if (sessionId != null) {
            throw new StartRefused("ALREADY_RUNNING", "A session is already running", null);
        }
        LocationProvider.Factory factory = registry.find(requested.provider);
        if (factory == null) {
            throw new StartRefused("UNSUPPORTED_PROVIDER", "Unknown provider: " + requested.provider, null);
        }
        if (!device.hasPrecisePermission()) {
            throw new StartRefused("PRECISE_PERMISSION_REQUIRED", "Precise location permission is required", null);
        }
        Availability availability = factory.availability();
        if (!availability.isAvailable()) {
            throw new StartRefused("PROVIDER_UNAVAILABLE", "Provider unavailable: " + availability.reason, availability.reason);
        }
        if (!device.isLocationEnabled()) {
            throw new StartRefused("LOCATION_SETTINGS_OFF", "Location is turned off on the device", "location-off");
        }
        String started = UUID.randomUUID().toString();
        config = requested;
        sessionId = started;
        if (visible) {
            runProvider();
        } else {
            publish("paused", "app-background");
        }
        return started;
    }

    synchronized void stop() {
        end("requested");
    }

    synchronized void pause() {
        visible = false;
        if (sessionId != null && provider != null) {
            stopProvider();
            publish("paused", "app-background");
        }
    }

    synchronized void resume() {
        visible = true;
        if (sessionId == null || provider != null) {
            return;
        }
        if (!device.hasPrecisePermission()) {
            end("permission-revoked");
        } else {
            runProvider();
        }
    }

    private void runProvider() {
        LocationProvider.Factory factory = registry.find(config.provider);
        LocationProvider next = factory.create();
        provider = next;
        source = factory.id();
        int run = ++generation;
        // Location may have been turned off while the app was in the background.
        publish("searching", device.isLocationEnabled() ? null : "location-off");
        next.start(
            config,
            new LocationProvider.Listener() {
                @Override
                public void onFix(Fix fix) {
                    deliver(run, fix);
                }

                @Override
                public void onAvailabilityChanged(boolean available) {
                    availabilityChanged(run, available);
                }

                @Override
                public void onFailure(String reason) {
                    failed(run, reason);
                }
            }
        );
    }

    private boolean isCurrent(int run) {
        return run == generation && provider != null;
    }

    private synchronized void deliver(int run, Fix fix) {
        if (!isCurrent(run)) {
            return;
        }
        if (!"active".equals(status.state)) {
            publish("active", null);
        }
        output.onFix(fix, sessionId, source);
    }

    private synchronized void availabilityChanged(int run, boolean available) {
        // "Unavailable" is only the provider's best guess: it is a search, never an error.
        if (!isCurrent(run)) {
            return;
        }
        if (available) {
            if ("searching".equals(status.state) && status.reason != null) {
                publish("searching", null);
            }
            return;
        }
        String reason = device.isLocationEnabled() ? "no-position" : "location-off";
        if (!"searching".equals(status.state) || !reason.equals(status.reason)) {
            publish("searching", reason);
        }
    }

    private synchronized void failed(int run, String reason) {
        if (isCurrent(run)) {
            end(reason);
        }
    }

    private void stopProvider() {
        LocationProvider current = provider;
        provider = null;
        generation++;
        if (current != null) {
            current.stop();
        }
    }

    private void end(String reason) {
        if (sessionId == null) {
            return;
        }
        stopProvider();
        publish("stopped", reason);
        sessionId = null;
        config = null;
        status = IDLE;
    }

    private void publish(String state, String reason) {
        status = new Status(state, reason, sessionId, config.provider);
        output.onStatus(status);
    }
}
