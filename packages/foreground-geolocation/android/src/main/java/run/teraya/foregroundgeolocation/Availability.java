package run.teraya.foregroundgeolocation;

/** Whether a provider can be used on this device, and why not. */
final class Availability {

    static final Availability AVAILABLE = new Availability(null);

    final String reason;

    private Availability(String reason) {
        this.reason = reason;
    }

    static Availability unavailable(String reason) {
        return new Availability(reason);
    }

    boolean isAvailable() {
        return reason == null;
    }
}
