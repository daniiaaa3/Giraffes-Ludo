
package Model;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class AdminAuthenticationServiceTest {

    private AdminAuthenticationService auth;

    @BeforeEach
    void setUp() {
        auth = new AdminAuthenticationService();
    }

    @Test
    void administratorIsInitiallyLoggedOut() {
        assertFalse(auth.isAuthenticated());
    }

    @Test
    void validCredentialsAllowLogin() {
        assertTrue(auth.login("admin", "Giraffes"));
        assertTrue(auth.isAuthenticated());
    }

    @Test
    void incorrectPasswordIsRejected() {
        assertFalse(auth.login("admin", "wrongPassword"));
        assertFalse(auth.isAuthenticated());
    }

    @Test
    void incorrectUsernameIsRejected() {
        assertFalse(auth.login("player", "Giraffes"));
        assertFalse(auth.isAuthenticated());
    }

    @Test
    void nullCredentialsAreRejected() {
        assertFalse(auth.login(null, "Giraffes"));
        assertFalse(auth.login("admin", null));
        assertFalse(auth.login(null, null));
        assertFalse(auth.isAuthenticated());
    }

    @Test
    void logoutEndsAdministratorSession() {
        assertTrue(auth.login("admin", "Giraffes"));

        auth.logout();

        assertFalse(auth.isAuthenticated());
    }

    @Test
    void failedLoginRemovesPreviousAuthentication() {
        assertTrue(auth.login("admin", "Giraffes"));

        assertFalse(auth.login("admin", "incorrect"));
        assertFalse(auth.isAuthenticated());
    }
}
