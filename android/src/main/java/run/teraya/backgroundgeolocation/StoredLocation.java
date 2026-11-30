package run.teraya.backgroundgeolocation;

/** A fix as stored: the fix plus its sequence number, session and segment. */
final class StoredLocation {

    final long seq;
    final String sessionId;
    final int segment;
    final Fix fix;

    StoredLocation(long seq, String sessionId, int segment, Fix fix) {
        this.seq = seq;
        this.sessionId = sessionId;
        this.segment = segment;
        this.fix = fix;
    }
}
