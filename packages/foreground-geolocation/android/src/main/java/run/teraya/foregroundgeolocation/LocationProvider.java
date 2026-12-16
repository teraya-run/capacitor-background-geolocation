package run.teraya.foregroundgeolocation;

/**
 * A source of positions. Adding one means implementing this interface and registering it: the
 * session logic, the public API and the position format do not change.
 *
 * <p>An instance serves one run: {@link #start} then {@link #stop}. Updates may still arrive after
 * {@code stop()}; the session ignores them.
 */
interface LocationProvider {
    interface Listener {
        void onFix(Fix fix);

        /** The provider's own estimate of whether positions can currently be expected. */
        void onAvailabilityChanged(boolean available);

        /** The provider cannot deliver positions; the session is over. */
        void onFailure(String reason);
    }

    interface Factory {
        String id();

        Availability availability();

        LocationProvider create();
    }

    void start(StartConfig config, Listener listener);

    void stop();
}
