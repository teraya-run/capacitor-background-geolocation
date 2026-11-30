package run.teraya.backgroundgeolocation;

/** What the recorder needs from the storage; implemented by {@link LocationStore}. */
interface LocationRepository {
    /** Stores a position and returns its sequence number. Throws {@link StorageException}. */
    long insert(String sessionId, int segment, Fix fix);
}
