package rescue.model;

import rescue.exception.InvalidInputException;

/**
 * Abstract base class for every human who interacts with the system (reporters, team members,
 * coordinators). Holds the data common to all of them and enforces that the name is never blank.
 *
 * @author RGU ID 2522837
 */
public abstract class Person {

    private final String name;
    private final String contact;

    protected Person(String name, String contact) throws InvalidInputException {
        if (name == null || name.isBlank()) {
            throw new InvalidInputException("Name must not be blank");
        }
        this.name = name.trim();
        this.contact = contact == null ? "" : contact.trim();
    }

    public String getName() {
        return name;
    }

    public String getContact() {
        return contact;
    }

    /** @return a short description of the person's role in the system (polymorphic) */
    public abstract String getRoleDescription();

    @Override
    public String toString() {
        return name + " (" + getRoleDescription() + ")";
    }
}
