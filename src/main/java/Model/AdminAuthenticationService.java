
package Model;

/**
 * Handles demonstration administrator authentication
 * for the Question Management feature.
 */
public class AdminAuthenticationService {

    private static final String ADMIN_USERNAME = "admin";
    private static final String ADMIN_PASSWORD = "Giraffes";

    private boolean authenticated = false;

    /**
     * Attempts to authenticate an administrator.
     *
     * @return true if the credentials are correct
     */
    public boolean login(String username, String password) {
        authenticated = false;

        if (username == null || password == null) {
            return false;
        }

        authenticated = ADMIN_USERNAME.equals(username)
                && ADMIN_PASSWORD.equals(password);

        return authenticated;
    }

    /**
     * Ends the current administrator session.
     */
    public void logout() {
        authenticated = false;
    }

    /**
     * Checks whether an administrator is logged in.
     */
    public boolean isAuthenticated() {
        return authenticated;
    }
}
