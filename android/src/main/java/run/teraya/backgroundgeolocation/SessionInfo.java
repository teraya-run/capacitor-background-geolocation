package run.teraya.backgroundgeolocation;

/** The single stored session, as persisted. */
final class SessionInfo {

    static final String RUNNING = "running";
    static final String STOPPED = "stopped";
    static final String INTERRUPTED = "interrupted";

    final String sessionId;
    final String state;
    final long startedAt;
    final Long stoppedAt;
    final String stopReason;
    final int discardedCount;
    final StartConfig config;

    SessionInfo(String sessionId, String state, long startedAt, Long stoppedAt, String stopReason, int discardedCount, StartConfig config) {
        this.sessionId = sessionId;
        this.state = state;
        this.startedAt = startedAt;
        this.stoppedAt = stoppedAt;
        this.stopReason = stopReason;
        this.discardedCount = discardedCount;
        this.config = config;
    }
}
