package rescue.model;

import rescue.exception.InvalidInputException;

/**
 * The organisation staff member who reviews incidents and assigns rescue teams.
 * The coordinator's name is recorded against every assignment for accountability.
 *
 * @author RGU ID 2522837
 */
public class RescueCoordinator extends Person {

    public RescueCoordinator(String name, String contact) throws InvalidInputException {
        super(name, contact);
    }

    public RescueCoordinator(String name) throws InvalidInputException {
        this(name, "");
    }

    @Override
    public String getRoleDescription() {
        return "Rescue coordinator";
    }
}
