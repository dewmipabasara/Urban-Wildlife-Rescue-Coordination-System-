package rescue.io;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * The outcome of reading a CSV file: the records that were valid plus a message for each row that was
 * rejected. Reading therefore never stops at the first bad row - the application loads what it can and
 * tells the user exactly what was skipped and why.
 *
 * @param <T> the record type
 * @author RGU ID 2522837
 */
public class LoadResult<T> {

    private final List<T> items = new ArrayList<>();
    private final List<String> errors = new ArrayList<>();

    void addItem(T item) {
        items.add(item);
    }

    void addError(String message) {
        errors.add(message);
    }

    public List<T> getItems() {
        return Collections.unmodifiableList(items);
    }

    public List<String> getErrors() {
        return Collections.unmodifiableList(errors);
    }

    public boolean hasErrors() {
        return !errors.isEmpty();
    }
}
