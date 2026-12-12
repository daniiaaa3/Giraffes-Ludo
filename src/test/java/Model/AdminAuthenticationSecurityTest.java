package Model;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Security and persistence regression tests for administrator credentials.
 * Uses a temporary folder so the real administrator account is untouched.
 */
class AdminAuthenticationSecurityTest {

    @TempDir
    Path temporaryFolder;

    private Path credentialsFile() {
        return temporaryFolder.resolve("admin-credentials.properties");
    }

    private Properties readCredentials() throws IOException {
        Properties properties = new Properties();
        try (InputStream input = Files.newInputStream(credentialsFile())) {
            properties.load(input);
        }
        return properties;
    }

    @Test
    void newInstallationCreatesCredentialFileWithoutPlaintextPassword() throws IOException {
        new AdminAuthenticationService(credentialsFile());

        assertTrue(Files.isRegularFile(credentialsFile()));
        Properties saved = readCredentials();
        assertEquals("admin", saved.getProperty("username"));
        assertNotNull(saved.getProperty("salt"));
        assertNotNull(saved.getProperty("hash"));
        assertNotNull(saved.getProperty("iterations"));
        assertNull(saved.getProperty("password"));
        assertFalse(Files.readString(credentialsFile()).contains("Giraffes"));
    }

    @Test
    void firstSuccessfulLoginReplacesBootstrapSaltAndHash() throws IOException {
        AdminAuthenticationService auth = new AdminAuthenticationService(credentialsFile());
        Properties before = readCredentials();

        assertTrue(auth.login("admin", "Giraffes"));
        assertTrue(auth.isAuthenticated());

        Properties after = readCredentials();
        assertNotEquals(before.getProperty("salt"), after.getProperty("salt"));
        assertNotEquals(before.getProperty("hash"), after.getProperty("hash"));
    }

    @Test
    void correctPasswordWorksAfterServiceRestart() {
        AdminAuthenticationService first = new AdminAuthenticationService(credentialsFile());
        assertTrue(first.login("admin", "Giraffes"));
        first.logout();

        AdminAuthenticationService restarted = new AdminAuthenticationService(credentialsFile());
        assertFalse(restarted.isAuthenticated());
        assertTrue(restarted.login("admin", "Giraffes"));
        assertTrue(restarted.isAuthenticated());
    }

    @Test
    void restartingServiceDoesNotOverwriteSaltedCredentials() throws IOException {
        AdminAuthenticationService first = new AdminAuthenticationService(credentialsFile());
        assertTrue(first.login("admin", "Giraffes"));
        Properties before = readCredentials();

        new AdminAuthenticationService(credentialsFile());
        Properties after = readCredentials();

        assertEquals(before.getProperty("salt"), after.getProperty("salt"));
        assertEquals(before.getProperty("hash"), after.getProperty("hash"));
        assertEquals(before.getProperty("iterations"), after.getProperty("iterations"));
    }

    @Test
    void wrongPasswordAndUsernameCannotAuthenticate() {
        AdminAuthenticationService auth = new AdminAuthenticationService(credentialsFile());

        assertFalse(auth.login("admin", "incorrect"));
        assertFalse(auth.login("someone-else", "Giraffes"));
        assertFalse(auth.login(null, "Giraffes"));
        assertFalse(auth.login("admin", null));
        assertFalse(auth.isAuthenticated());
    }

    @Test
    void failedLoginRevokesPreviouslyAuthenticatedSession() {
        AdminAuthenticationService auth = new AdminAuthenticationService(credentialsFile());
        assertTrue(auth.login("admin", "Giraffes"));

        assertFalse(auth.login("admin", "incorrect"));
        assertFalse(auth.isAuthenticated());
    }

    @Test
    void incompleteCredentialFileFailsClosed() throws IOException {
        Files.writeString(credentialsFile(), "username=admin\n");
        AdminAuthenticationService auth = new AdminAuthenticationService(credentialsFile());

        assertThrows(IllegalStateException.class,
                () -> auth.login("admin", "Giraffes"));
        assertFalse(auth.isAuthenticated());
        assertEquals("username=admin\n", Files.readString(credentialsFile()));
    }

    @Test
    void invalidEncodedHashIsRejectedWithoutReplacingFile() throws IOException {
        new AdminAuthenticationService(credentialsFile());
        Properties corrupted = readCredentials();
        corrupted.setProperty("hash", "not-valid-base64!");
        try (var output = Files.newOutputStream(credentialsFile())) {
            corrupted.store(output, "deliberately corrupted for testing");
        }

        AdminAuthenticationService auth = new AdminAuthenticationService(credentialsFile());
        assertThrows(IllegalStateException.class,
                () -> auth.login("admin", "Giraffes"));
        assertFalse(auth.isAuthenticated());
        assertEquals("not-valid-base64!", readCredentials().getProperty("hash"));
    }
}
