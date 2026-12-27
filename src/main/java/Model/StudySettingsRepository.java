package Model;

import Model.LearningRepository.LearningAttempt;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Objects;

/**
 * Per-nickname study preferences in a separate SQLite file. Neither loading nor
 * saving settings changes the question bank or answer history.
 */
public final class StudySettingsRepository {
    private final Path path;

    public StudySettingsRepository(Path path) {
        this.path = Objects.requireNonNull(path).toAbsolutePath().normalize();
    }

    private Connection open() throws IOException, SQLException {
        Files.createDirectories(path.getParent());
        Connection connection = DriverManager.getConnection("jdbc:sqlite:" + path);
        try (Statement sql = connection.createStatement()) {
            sql.execute("PRAGMA busy_timeout = 3000");
            sql.execute("""
                    CREATE TABLE IF NOT EXISTS study_settings (
                        player_key TEXT PRIMARY KEY NOT NULL,
                        daily_goal INTEGER NOT NULL CHECK (daily_goal BETWEEN 1 AND 40),
                        session_limit INTEGER NOT NULL CHECK (session_limit BETWEEN 1 AND 20)
                    )
                    """);
            return connection;
        } catch (SQLException ex) {
            try {
                connection.close();
            } catch (SQLException close) {
                ex.addSuppressed(close);
            }
            throw ex;
        }
    }

    public StudyPlanSettings load(String player) throws IOException {
        String key = LearningAttempt.playerKey(player);
        try (Connection connection = open();
             PreparedStatement sql = connection.prepareStatement("""
                     SELECT daily_goal, session_limit FROM study_settings
                     WHERE player_key = ?
                     """)) {
            sql.setString(1, key);
            try (ResultSet rows = sql.executeQuery()) {
                if (!rows.next()) {
                    return StudyPlanSettings.DEFAULT;
                }
                return new StudyPlanSettings(rows.getInt("daily_goal"),
                        rows.getInt("session_limit"));
            }
        } catch (SQLException | IllegalArgumentException ex) {
            throw new IOException("Could not load study preferences.", ex);
        }
    }

    public void save(String player, StudyPlanSettings settings) throws IOException {
        String key = LearningAttempt.playerKey(player);
        Objects.requireNonNull(settings);
        try (Connection connection = open();
             PreparedStatement sql = connection.prepareStatement("""
                     INSERT INTO study_settings (player_key, daily_goal, session_limit)
                     VALUES (?, ?, ?)
                     ON CONFLICT(player_key) DO UPDATE SET
                         daily_goal = excluded.daily_goal,
                         session_limit = excluded.session_limit
                     """)) {
            sql.setString(1, key);
            sql.setInt(2, settings.dailyGoal());
            sql.setInt(3, settings.sessionLimit());
            sql.executeUpdate();
        } catch (SQLException ex) {
            throw new IOException("Could not save study preferences.", ex);
        }
    }
}
