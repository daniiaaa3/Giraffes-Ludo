package Model;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;
import java.util.Objects;
import java.util.Properties;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/**
 * Administrator authentication with a persistent PBKDF2 password verifier.
 *
 * The initial demonstration account is "admin" with the course demo password.
 * No plaintext password is kept in source or in the credentials file.
 * After the first successful login, the bootstrap verifier is replaced with
 * a unique, randomly salted verifier for this installation.
 *
 * NOTE: The public demonstration password is not suitable for production use.
 */
public class AdminAuthenticationService {

    private static final String USERNAME = "admin";
    private static final int ITERATIONS = 120_000;
    private static final int KEY_BITS = 256;
    private static final int SALT_BYTES = 16;

    // PBKDF2WithHmacSHA256 verifier for the initial demonstration password.
    // This is a *hash*, not the password, and is replaced after first login.
    private static final String BOOTSTRAP_SALT =
            "xDdqzhh7U/DDhJunbF0H7w==";
    private static final String BOOTSTRAP_HASH =
            "EYZRebXR592YMegerXZEDJ8NGC7vWj/gkSLw+kVWCZM=";

    private final Path credentialsPath;
    private boolean authenticated;

    /** Uses the application's persistent local data directory. */
    public AdminAuthenticationService() {
        this(Path.of(System.getProperty("user.home"),
                ".giraffes-ludo", "admin-credentials.properties"));
    }

    /** Path injection allows tests to use temporary directories safely. */
    public AdminAuthenticationService(Path credentialsPath) {
        this.credentialsPath = Objects.requireNonNull(credentialsPath)
                .toAbsolutePath();
        initializeIfMissing();
    }

    public boolean login(String username, String password) {
        authenticated = false;
        if (username == null || password == null) {
            return false;
        }

        Properties credentials = readCredentials();
        String storedUsername = credentials.getProperty("username");
        String saltText = credentials.getProperty("salt");
        String hashText = credentials.getProperty("hash");
        String roundsText = credentials.getProperty("iterations");

        if (storedUsername == null || saltText == null
                || hashText == null || roundsText == null) {
            throw new IllegalStateException("Administrator credentials are incomplete.");
        }

        final int rounds;
        final byte[] salt;
        final byte[] expected;
        try {
            rounds = Integer.parseInt(roundsText);
            salt = Base64.getDecoder().decode(saltText);
            expected = Base64.getDecoder().decode(hashText);
        } catch (IllegalArgumentException e) {
            throw new IllegalStateException("Administrator credentials are invalid.", e);
        }

        if (rounds < ITERATIONS || rounds > 2_000_000
                || salt.length != SALT_BYTES || expected.length != KEY_BITS / 8) {
            throw new IllegalStateException("Administrator credentials are invalid.");
        }

        byte[] actual = derive(password, salt, rounds);
        boolean passwordMatches = MessageDigest.isEqual(expected, actual);
        Arrays.fill(actual, (byte) 0);
        boolean usernameMatches = storedUsername.equals(username);

        if (!passwordMatches || !usernameMatches) {
            return false;
        }

        // Upgrade the shared bootstrap verifier to a unique salt on this PC.
        if (BOOTSTRAP_SALT.equals(saltText)
                && BOOTSTRAP_HASH.equals(hashText)) {
            byte[] randomSalt = new byte[SALT_BYTES];
            new SecureRandom().nextBytes(randomSalt);
            byte[] newHash = derive(password, randomSalt, ITERATIONS);
            try {
                writeCredentials(storedUsername, randomSalt, newHash, ITERATIONS);
            } finally {
                Arrays.fill(newHash, (byte) 0);
            }
        }

        authenticated = true;
        return true;
    }

    public void logout() {
        authenticated = false;
    }

    public boolean isAuthenticated() {
        return authenticated;
    }

    private void initializeIfMissing() {
        if (Files.exists(credentialsPath)) {
            readCredentials(); // Never overwrite existing administrator credentials.
            return;
        }
        try {
            Path parent = credentialsPath.getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            byte[] salt = Base64.getDecoder().decode(BOOTSTRAP_SALT);
            byte[] hash = Base64.getDecoder().decode(BOOTSTRAP_HASH);
            writeCredentials(USERNAME, salt, hash, ITERATIONS);
        } catch (IOException e) {
            throw new IllegalStateException("Cannot initialize administrator credentials.", e);
        }
    }

    private Properties readCredentials() {
        Properties properties = new Properties();
        try (InputStream input = Files.newInputStream(credentialsPath)) {
            properties.load(input);
            return properties;
        } catch (IOException e) {
            throw new IllegalStateException("Cannot read administrator credentials.", e);
        }
    }

    private void writeCredentials(String username, byte[] salt,
            byte[] hash, int rounds) {
        Properties properties = new Properties();
        properties.setProperty("username", username);
        properties.setProperty("salt", Base64.getEncoder().encodeToString(salt));
        properties.setProperty("hash", Base64.getEncoder().encodeToString(hash));
        properties.setProperty("iterations", Integer.toString(rounds));

        Path temp = null;
        try {
            Path parent = credentialsPath.getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            temp = Files.createTempFile(parent, "admin-credentials-", ".tmp");
            try (OutputStream output = Files.newOutputStream(temp)) {
                properties.store(output, "Administrator password verifier");
            }
            restrictPermissions(temp);
            try {
                Files.move(temp, credentialsPath,
                        StandardCopyOption.REPLACE_EXISTING,
                        StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(temp, credentialsPath,
                        StandardCopyOption.REPLACE_EXISTING);
            }
            restrictPermissions(credentialsPath);
        } catch (IOException e) {
            throw new IllegalStateException("Cannot save administrator credentials.", e);
        } finally {
            if (temp != null) {
                try {
                    Files.deleteIfExists(temp);
                } catch (IOException ignored) {
                    // The original error, if any, is more important.
                }
            }
        }
    }

    private static void restrictPermissions(Path file) throws IOException {
        // On Windows, filesystem permissions are controlled by Windows ACLs.
        // On POSIX systems, restrict the file to its owner.
        if (Files.getFileStore(file).supportsFileAttributeView("posix")) {
            Files.setPosixFilePermissions(file,
                    java.nio.file.attribute.PosixFilePermissions.fromString("rw-------"));
        }
    }

    private static byte[] derive(String password, byte[] salt, int rounds) {
        char[] characters = password.toCharArray();
        PBEKeySpec spec = new PBEKeySpec(characters, salt, rounds, KEY_BITS);
        try {
            SecretKeyFactory factory = SecretKeyFactory.getInstance(
                    "PBKDF2WithHmacSHA256");
            return factory.generateSecret(spec).getEncoded();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Password hashing is unavailable.", e);
        } finally {
            spec.clearPassword();
            Arrays.fill(characters, '\0');
        }
    }
}
