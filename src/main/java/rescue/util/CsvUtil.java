package rescue.util;

import java.util.ArrayList;
import java.util.List;

import rescue.exception.InvalidCsvDataException;

/**
 * Minimal RFC-4180 style CSV helper: fields containing commas, quotes or line breaks are wrapped in
 * double quotes and embedded quotes are doubled. Used by the file manager for reading and writing.
 *
 * @author RGU ID 2522837
 */
public final class CsvUtil {

    private CsvUtil() {
        // utility class
    }

    /**
     * Splits one CSV line into fields.
     *
     * @param line       the raw line
     * @param lineNumber 1-based line number used in error messages
     * @throws InvalidCsvDataException if a quoted field is not closed or stray text follows a closing quote
     */
    public static List<String> parseLine(String line, int lineNumber) throws InvalidCsvDataException {
        List<String> fields = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean inQuotes = false;
        boolean justClosedQuote = false;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (inQuotes) {
                if (c == '"') {
                    if (i + 1 < line.length() && line.charAt(i + 1) == '"') {
                        current.append('"');
                        i++;
                    } else {
                        inQuotes = false;
                        justClosedQuote = true;
                    }
                } else {
                    current.append(c);
                }
            } else if (c == ',') {
                fields.add(current.toString());
                current.setLength(0);
                justClosedQuote = false;
            } else if (c == '"' && current.length() == 0 && !justClosedQuote) {
                inQuotes = true;
            } else if (justClosedQuote) {
                throw new InvalidCsvDataException("unexpected character '" + c + "' after closing quote", lineNumber);
            } else {
                current.append(c);
            }
        }
        if (inQuotes) {
            throw new InvalidCsvDataException("unterminated quoted field", lineNumber);
        }
        fields.add(current.toString());
        return fields;
    }

    /** Quotes a value if it needs it. Line breaks are replaced by spaces so every record stays on one line. */
    public static String escape(String value) {
        if (value == null) {
            return "";
        }
        String clean = value.replace('\r', ' ').replace('\n', ' ');
        if (clean.contains(",") || clean.contains("\"")) {
            return "\"" + clean.replace("\"", "\"\"") + "\"";
        }
        return clean;
    }

    /** Joins already-converted values into one CSV line. */
    public static String join(List<String> values) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < values.size(); i++) {
            if (i > 0) {
                sb.append(',');
            }
            sb.append(escape(values.get(i)));
        }
        return sb.toString();
    }
}
