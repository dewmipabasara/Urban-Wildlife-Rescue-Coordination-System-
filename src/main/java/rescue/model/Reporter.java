package rescue.model;

import rescue.exception.InvalidInputException;

/**
 * A member of the public or an organisation staff member who reports an incident.
 *
 * @author RGU ID 2522837
 */
public class Reporter extends Person {

    private final boolean staff;

    public Reporter(String name, String contact, boolean staff) throws InvalidInputException {
        super(name, contact);
        if (contact == null || contact.isBlank()) {
            throw new InvalidInputException("Reporter contact details are required");
        }
        this.staff = staff;
    }

    public Reporter(String name, String contact) throws InvalidInputException {
        this(name, contact, false);
    }

    public boolean isStaff() {
        return staff;
    }

    @Override
    public String getRoleDescription() {
        return staff ? "Staff reporter" : "Public reporter";
    }
}
