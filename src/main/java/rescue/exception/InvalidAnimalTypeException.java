package rescue.exception;

/**
 * Thrown when an animal type is not one of the supported categories (bird, reptile, mammal, amphibian).
 *
 * @author RGU ID 2522837
 */
public class InvalidAnimalTypeException extends RescueException {
    private static final long serialVersionUID = 1L;

    public InvalidAnimalTypeException(String message) {
        super(message);
    }

    public InvalidAnimalTypeException(String message, Throwable cause) {
        super(message, cause);
    }
}
