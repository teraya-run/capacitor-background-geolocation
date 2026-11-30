package run.teraya.backgroundgeolocation;

/** The local database could not be written or read. */
final class StorageException extends RuntimeException {

    StorageException(String message, Throwable cause) {
        super(message, cause);
    }
}
