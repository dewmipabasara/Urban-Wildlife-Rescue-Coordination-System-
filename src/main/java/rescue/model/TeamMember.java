package rescue.model;

import rescue.exception.InvalidInputException;

/**
 * A person who belongs to a rescue team, with a role such as "Leader" or "Handler".
 *
 * @author RGU ID 2522837
 */
public class TeamMember extends Person {

    private final String role;

    public TeamMember(String name, String role) throws InvalidInputException {
        super(name, "");
        this.role = (role == null || role.isBlank()) ? "Member" : role.trim();
    }

    public String getRole() {
        return role;
    }

    @Override
    public String getRoleDescription() {
        return "Team " + role.toLowerCase();
    }
}
