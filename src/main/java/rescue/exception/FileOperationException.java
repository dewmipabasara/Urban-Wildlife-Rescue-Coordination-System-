package rescue.exception;

/**
 * Thrown when a file cannot be read or written (missing file, permissions, I/O failure).
 *
 * @author RGU ID 2522837
 */
public class FileOperationException extends RescueException {
    private static final long serialVersionUID = 1L;

    public FileOperationException(String message) {
        super(message);
    }

    public FileOperationException(String message, Throwable cause) {
        super(message, cause);
    }
}
