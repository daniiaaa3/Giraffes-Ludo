
package Model;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Locale;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * SQLite persistence for the Giraffes Ludo question bank.
 *
 * Stores complete questions in a relational database.
 * Does not handle administrator authentication; that
 * remains the responsibility of QuestionManagementService.
 */
public final class QuestionDatabaseStorage {

    private final Path databaseFile;

    public QuestionDatabaseStorage(Path databaseFile) {
        this.databaseFile = Objects.requireNonNull(
                databaseFile, "Database path is required");
    }

    private Connection connect() throws SQLException {
        return DriverManager.getConnection(
                "jdbc:sqlite:" + databaseFile.toAbsolutePath());
    }

    private void createTable(Connection connection)
            throws SQLException {

        String sql = """
                CREATE TABLE IF NOT EXISTS questions (
                    id TEXT PRIMARY KEY,
                    question_text TEXT NOT NULL,
                    difficulty TEXT NOT NULL
                        CHECK (difficulty IN
                            ('EASY', 'MEDIUM', 'HARD')),
                    answer_a TEXT NOT NULL,
                    answer_b TEXT NOT NULL,
                    answer_c TEXT NOT NULL,
                    answer_d TEXT NOT NULL,
                    correct_answer INTEGER NOT NULL
                        CHECK (correct_answer BETWEEN 0 AND 3),
                    source TEXT NOT NULL,
                    display_order INTEGER NOT NULL UNIQUE
                )
                """;

        try (Statement statement =
                connection.createStatement()) {

            statement.execute(sql);
        }
    }

    /**
     * Checks whether the database already contains
     * a question table.
     */
    public boolean exists() throws IOException {

        if (!Files.isRegularFile(databaseFile)) {
            return false;
        }

        try (Connection connection = connect();
             PreparedStatement statement =
                     connection.prepareStatement("""
                         SELECT name
                         FROM sqlite_master
                         WHERE type = 'table'
                           AND name = 'questions'
                         """);
             ResultSet result = statement.executeQuery()) {

            return result.next();

        } catch (SQLException e) {
            throw new IOException(
                    "Failed to inspect question database.", e);
        }
    }

    /**
     * Replaces the complete question bank in one
     * database transaction.
     *
     * This preserves the same save semantics as
     * the existing QuestionBankStorage class.
     */
    public void save(List<Question> questions)
            throws IOException {

        validateBank(questions);

        Path absolute = databaseFile.toAbsolutePath();
        Path parent = absolute.getParent();

        if (parent != null) {
            Files.createDirectories(parent);
        }

        try (Connection connection = connect()) {

            createTable(connection);
            connection.setAutoCommit(false);

            try {
                try (Statement statement =
                        connection.createStatement()) {

                    statement.executeUpdate(
                            "DELETE FROM questions");
                }

                String insert = """
                        INSERT INTO questions (
                            id,
                            question_text,
                            difficulty,
                            answer_a,
                            answer_b,
                            answer_c,
                            answer_d,
                            correct_answer,
                            source,
                            display_order
                        ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                        """;

                try (PreparedStatement statement =
                        connection.prepareStatement(insert)) {

                    for (int i = 0; i < questions.size(); i++) {

                        Question question = questions.get(i);

                        statement.setString(
                                1, question.getId());
                        statement.setString(
                                2, question.getText());
                        statement.setString(
                                3, question.getDifficulty().name());

                        for (int answer = 0; answer < 4; answer++) {
                            statement.setString(
                                    4 + answer,
                                    question.getAnswers().get(answer));
                        }

                        statement.setInt(
                                8, question.getCorrectAnswerIndex());
                        statement.setString(
                                9, question.getSource());
                        statement.setInt(10, i);

                        statement.addBatch();
                    }

                    statement.executeBatch();
                }

                connection.commit();

            } catch (SQLException | RuntimeException e) {

                try {
                    connection.rollback();
                } catch (SQLException rollbackError) {
                    e.addSuppressed(rollbackError);
                }

                throw e;
            }

        } catch (SQLException e) {
            throw new IOException(
                    "Failed to save questions to database.", e);
        }
    }

    /**
     * Loads all saved questions in their original order.
     */
    /**
     * Adds questions that are not in the database yet, in one
     * transaction. Nothing that is already stored is changed or
     * removed, and a question whose ID or text already exists is
     * skipped. New questions are placed after the existing ones.
     *
     * Used to deliver questions that were added to the packaged
     * bank after the player's database was created.
     *
     * @param candidates questions to add if they are missing
     * @return the questions that were actually added
     * @throws IOException if the database cannot be updated
     */
    List<Question> addMissingQuestions(List<Question> candidates)
            throws IOException {
        Objects.requireNonNull(candidates);
        List<Question> added = new ArrayList<>();
        if (candidates.isEmpty()) {
            return added;
        }
        try (Connection connection = connect()) {
            connection.setAutoCommit(false);
            try {
                Set<String> ids = new HashSet<>();
                Set<String> texts = new HashSet<>();
                int nextOrder = 0;
                try (Statement statement = connection.createStatement();
                     ResultSet result = statement.executeQuery(
                             "SELECT id, question_text, display_order "
                             + "FROM questions")) {
                    while (result.next()) {
                        ids.add(result.getString(1));
                        texts.add(normalizedText(result.getString(2)));
                        nextOrder = Math.max(
                                nextOrder, result.getInt(3) + 1);
                    }
                }
                String insert = """
                        INSERT INTO questions (
                            id, question_text, difficulty,
                            answer_a, answer_b, answer_c, answer_d,
                            correct_answer, source, display_order
                        ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                        """;
                try (PreparedStatement statement =
                        connection.prepareStatement(insert)) {
                    for (Question question : candidates) {
                        if (ids.contains(question.getId())
                                || texts.contains(normalizedText(
                                        question.getText()))) {
                            continue;
                        }
                        statement.setString(1, question.getId());
                        statement.setString(2, question.getText());
                        statement.setString(
                                3, question.getDifficulty().name());
                        for (int answer = 0; answer < 4; answer++) {
                            statement.setString(4 + answer,
                                    question.getAnswers().get(answer));
                        }
                        statement.setInt(
                                8, question.getCorrectAnswerIndex());
                        statement.setString(9, question.getSource());
                        statement.setInt(10, nextOrder++);
                        statement.addBatch();
                        ids.add(question.getId());
                        texts.add(normalizedText(question.getText()));
                        added.add(question);
                    }
                    statement.executeBatch();
                }
                connection.commit();
            } catch (SQLException | RuntimeException e) {
                try {
                    connection.rollback();
                } catch (SQLException rollbackError) {
                    e.addSuppressed(rollbackError);
                }
                throw e;
            }
        } catch (SQLException e) {
            throw new IOException(
                    "Failed to add new questions to database.", e);
        }
        return added;
    }

    /**
     * IDs of packaged questions that were already offered to this
     * database. A question the administrator deleted stays deleted.
     */
    Set<String> loadOfferedBundledIds() throws IOException {
        Set<String> ids = new HashSet<>();
        try (Connection connection = connect()) {
            createOfferedTable(connection);
            try (Statement statement = connection.createStatement();
                 ResultSet result = statement.executeQuery(
                         "SELECT id FROM offered_bundled_questions")) {
                while (result.next()) {
                    ids.add(result.getString(1));
                }
            }
        } catch (SQLException e) {
            throw new IOException(
                    "Failed to read offered question IDs.", e);
        }
        return ids;
    }

    /** Remembers that these packaged questions were offered. */
    void markBundledIdsOffered(Collection<String> ids)
            throws IOException {
        try (Connection connection = connect()) {
            createOfferedTable(connection);
            connection.setAutoCommit(false);
            try (PreparedStatement statement =
                    connection.prepareStatement(
                            "INSERT OR IGNORE INTO "
                            + "offered_bundled_questions (id) "
                            + "VALUES (?)")) {
                for (String id : ids) {
                    statement.setString(1, id);
                    statement.addBatch();
                }
                statement.executeBatch();
                connection.commit();
            } catch (SQLException e) {
                connection.rollback();
                throw e;
            }
        } catch (SQLException e) {
            throw new IOException(
                    "Failed to record offered question IDs.", e);
        }
    }

    private void createOfferedTable(Connection connection)
            throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.execute("""
                    CREATE TABLE IF NOT EXISTS offered_bundled_questions (
                        id TEXT PRIMARY KEY
                    )
                    """);
        }
    }

    private static String normalizedText(String text) {
        return text.trim().replaceAll("\\s+", " ")
                .toLowerCase(Locale.ROOT);
    }

    public List<Question> load() throws IOException {

        if (!Files.isRegularFile(databaseFile)) {
            throw new IOException(
                    "Question database does not exist.");
        }

        List<Question> questions = new ArrayList<>();

        String sql = """
                SELECT id,
                       question_text,
                       difficulty,
                       answer_a,
                       answer_b,
                       answer_c,
                       answer_d,
                       correct_answer,
                       source
                FROM questions
                ORDER BY display_order
                """;

        try (Connection connection = connect();
             PreparedStatement statement =
                     connection.prepareStatement(sql);
             ResultSet result = statement.executeQuery()) {

            while (result.next()) {

                Question question = new Question(
                        result.getString("id"),
                        result.getString("question_text"),
                        QuestionDifficulty.valueOf(
                                result.getString("difficulty")),
                        List.of(
                                result.getString("answer_a"),
                                result.getString("answer_b"),
                                result.getString("answer_c"),
                                result.getString("answer_d")),
                        result.getInt("correct_answer"),
                        result.getString("source"));

                questions.add(question);
            }

        } catch (SQLException e) {
            throw new IOException(
                    "Failed to load questions from database.", e);
        }

        validateBank(questions);
        return List.copyOf(questions);
    }

    /**
     * Protects the minimum bank size, question IDs,
     * and availability of all difficulty levels.
     */
    private static void validateBank(
            List<Question> questions) {

        Objects.requireNonNull(
                questions, "Questions cannot be null.");

        if (questions.size()
                < QuestionManagementService.MIN_QUESTIONS) {

            throw new IllegalStateException(
                    "At least 30 questions are required.");
        }

        Set<String> ids = new HashSet<>();
        Set<QuestionDifficulty> difficulties =
                new HashSet<>();

        for (Question question : questions) {

            Objects.requireNonNull(question);

            if (!ids.add(question.getId())) {
                throw new IllegalStateException(
                        "Duplicate question ID: "
                                + question.getId());
            }

            difficulties.add(question.getDifficulty());
        }

        for (QuestionDifficulty difficulty
                : QuestionDifficulty.values()) {

            if (!difficulties.contains(difficulty)) {
                throw new IllegalStateException(
                        "Missing questions for difficulty: "
                                + difficulty);
            }
        }
    }
}
