// Package of this file: com.northwind.taskmanager.support.
package com.northwind.taskmanager.support;

// Imports: our role converter, the Keycloak user record and Spring's JWT test helper.
import com.northwind.taskmanager.security.KeycloakRealmRoleConverter;
// Our own class KeycloakUser (package user).
import com.northwind.taskmanager.user.KeycloakUser;
// Spring Security test: customizes a fake token on a request.
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor;

// JDK: ordered collection.
import java.util.List;
// JDK: key to value collection.
import java.util.Map;
// JDK: 128-bit unique identifier, used for user and task ids.
import java.util.UUID;

// Spring Security test: attach a fake token to a request.
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;

/** The users of the shipped realm (same fixed ids), plus one without any application role. */
// An enum is a fixed set of constants: here the five demo users, with the same ids as the real realm.
public enum TestUser {

    // Name, username, full name, Keycloak realm role. Alice is the assigner.
    ALICE("a11ce000-0000-4000-8000-000000000001", "alice", "Alice Anderson", "assigner"),
    BOB("b0b00000-0000-4000-8000-000000000002", "bob", "Bob Brown", "assignee"),
    CAROL("ca201000-0000-4000-8000-000000000003", "carol", "Carol Clark", "assignee"),
    DAVE("da7e0000-0000-4000-8000-000000000004", "dave", "Dave Davis", "assignee"),
    // A user with no application role: used to check that such a user is refused.
    NOROLE("0e0e0000-0000-4000-8000-000000000005", "norole", "Nora Role", "offline_access");

    // Per-user data.
    private final UUID id;
    // Field username of type String.
    private final String username;
    // Field fullName of type String.
    private final String fullName;
    // Field realmRole of type String.
    private final String realmRole;

    // Constructor, called once for each constant above.
    TestUser(String id, String username, String fullName, String realmRole) {
        // Stores UUID.fromString(id) in the field id.
        this.id = UUID.fromString(id);
        // Stores username in the field username.
        this.username = username;
        // Stores fullName in the field fullName.
        this.fullName = fullName;
        // Stores realmRole in the field realmRole.
        this.realmRole = realmRole;
    }

    // Test: id.
    public UUID id() {
        // Gives the value of id back to the caller.
        return id;
    }

    // Test: username.
    public String username() {
        // Gives the value of username back to the caller.
        return username;
    }

    // Test: full name.
    public String fullName() {
        // Gives the value of fullName back to the caller.
        return fullName;
    }

    // The same person in the form the (mocked) Keycloak Admin API returns.
    public KeycloakUser asKeycloakUser() {
        // Gives back new KeycloakUser(id, username, fullName).
        return new KeycloakUser(id, username, fullName);
    }

    /**
     * A MockMvc token for this user. {@code jwt()} bypasses the decoder, so the production role converter is plugged
     * in explicitly to keep the realm-role mapping under test.
     */
    // Attaches a fake, already-validated JWT to a MockMvc request.
    public JwtRequestPostProcessor token() {
        // jwt() skips real signature checking (there is no Keycloak), so the claims below are exactly what the app sees.
        return jwt()
                .jwt(builder -> builder
                        // sub = the user's id.
                        .subject(id.toString())
                        // Username and full name claims, as Keycloak puts them in the token.
                        .claim("preferred_username", username)
                        .claim("name", fullName)
                        // The realm roles, plus a role every Keycloak user has, to prove unknown roles are ignored.
                        .claim("realm_access", Map.of("roles", List.of(realmRole, "default-roles-northwind"))))
                // Use OUR converter to turn roles into Spring authorities, so that mapping is tested as in production.
                .authorities(new KeycloakRealmRoleConverter());
    }
}
