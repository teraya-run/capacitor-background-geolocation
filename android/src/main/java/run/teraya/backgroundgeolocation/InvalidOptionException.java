package run.teraya.backgroundgeolocation;

/** An option of start() is missing or out of range (error code INVALID_OPTION). */
final class InvalidOptionException extends Exception {

    InvalidOptionException(String message) {
        super(message);
    }
}
