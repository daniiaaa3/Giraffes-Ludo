package Model;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.Path;

class SoloMatchRepositoryTest {
    @TempDir Path temp;
    @Test void roundTripSeparationIdempotenceAndCorruptSave() throws Exception {
        SoloModelChecks.persistence(temp.resolve("solo.db"));
    }
}
