package rescue.util;

import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.regex.Pattern;

import rescue.exception.InvalidInputException;
import rescue.exception.MissingLocationException;
import rescue.model.Equipment;

/**
 * Central place for validating and converting text input, whether it came from the console or a CSV file.
 * Every method either returns a clean, converted value or throws a descriptive checked exception, so
 * invalid data can never reach the domain model.
 *
 * @author RGU ID 2522837
 */
public final class InputValidator {

    /** Largest number of animals accepted in a single report (guards against typing errors). */
    public static final int MAX_ANIMALS = 500;

    private static final Pattern EMAIL = Pattern.compile("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");
    private static final Pattern PHONE = Pattern.compile("^\\+?[0-9 ()-]{7,20}$");

    private InputValidator() {
        // utility class
    }

    /**
     * @return the trimmed text
     * @throws InvalidInputException if the text is null or blank
     */
    public static String requireText(String value, String fieldName) throws InvalidInputException {
        if (value == null || value.isBlank()) {
            throw new InvalidInputException(fieldName + " must not be blank");
        }
        return value.trim();
    }

    /**
     * @return the trimmed location
     * @throws MissingLocationException if the location is null or blank
     */
    public static String requireLocation(String value) throws MissingLocationException {
        if (value == null || value.isBlank()) {
            throw new MissingLocationException("A location is required so a team can be sent");
        }
        return value.trim();
    }

    /**
     * Parses a whole number between 1 and {@code max} inclusive.
     *
     * @throws InvalidInputException if the text is not a number or is outside the range
     */
    public static int parsePositiveInt(String value, String fieldName, int max) throws InvalidInputException {
        String text = requireText(value, fieldName);
        int number;
        try {
            number = Integer.parseInt(text);
        } catch (NumberFormatException e) {
            throw new InvalidInputException(fieldName + " must be a whole number (was '" + text + "')", e);
        }
        if (number < 1 || number > max) {
            throw new InvalidInputException(fieldName + " must be between 1 and " + max + " (was " + number + ")");
        }
        return number;
    }

    /**
     * Parses yes/no style answers: y, yes, true, n, no, false (case-insensitive).
     *
     * @throws InvalidInputException if the text is not recognised
     */
    public static boolean parseYesNo(String value, String fieldName) throws InvalidInputException {
        String text = requireText(value, fieldName).toLowerCase();
        switch (text) {
            case "y":
            case "yes":
            case "true":
                return true;
            case "n":
            case "no":
            case "false":
                return false;
            default:
                throw new InvalidInputException(fieldName + " must be Yes or No (was '" + text + "')");
        }
    }

    /**
     * Accepts an e-mail address or a phone number (7-20 digits/spaces/brackets/hyphens, optional +).
     *
     * @throws InvalidInputException if it is neither
     */
    public static String requireContact(String value) throws InvalidInputException {
        String text = requireText(value, "Contact details");
        if (EMAIL.matcher(text).matches() || (PHONE.matcher(text).matches() && countDigits(text) >= 7)) {
            return text;
        }
        throw new InvalidInputException("Contact details must be a valid phone number or e-mail address (was '" + text + "')");
    }

    /**
     * Splits a list of equipment names separated by commas, semicolons or '|'. Blank input gives an empty set.
     *
     * @throws InvalidInputException if an item is invalid
     */
    public static Set<Equipment> parseEquipmentList(String value) throws InvalidInputException {
        Set<Equipment> result = new LinkedHashSet<>();
        if (value == null || value.isBlank()) {
            return result;
        }
        for (String part : value.split("[,;|]")) {
            if (!part.isBlank()) {
                result.add(Equipment.of(part));
            }
        }
        return result;
    }

    /**
     * Parses an ISO local date-time such as {@code 2026-11-02T09:15:00}.
     *
     * @throws InvalidInputException if the text is not in that format
     */
    public static LocalDateTime parseDateTime(String value, String fieldName) throws InvalidInputException {
        String text = requireText(value, fieldName);
        try {
            return LocalDateTime.parse(text);
        } catch (DateTimeParseException e) {
            throw new InvalidInputException(fieldName + " must look like 2026-11-02T09:15:00 (was '" + text + "')", e);
        }
    }

    private static int countDigits(String text) {
        int digits = 0;
        for (char c : text.toCharArray()) {
            if (Character.isDigit(c)) {
                digits++;
            }
        }
        return digits;
    }
}
