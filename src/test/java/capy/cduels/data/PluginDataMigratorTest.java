package capy.cduels.data;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PluginDataMigratorTest {
    @TempDir
    Path temporaryDirectory;

    @Test
    void movesLegacyFilesAndRemovesTheEmptyOldDirectoryAfterConfigExists() throws Exception {
        Path legacy = temporaryDirectory.resolve("CDuels");
        Path current = temporaryDirectory.resolve("CDuels-plus");
        Files.createDirectories(legacy.resolve("arena-region-snapshots"));
        Files.writeString(legacy.resolve("config.yml"), "duel:\n  countdown-seconds: 8\n");
        Files.writeString(legacy.resolve("arena-region-snapshots/arena.dat"), "snapshot");

        PluginDataMigrator.migrate(legacy, current, ignored -> { });

        assertEquals("duel:\n  countdown-seconds: 8\n", Files.readString(current.resolve("config.yml")));
        assertEquals("snapshot", Files.readString(current.resolve("arena-region-snapshots/arena.dat")));
        assertTrue(Files.isDirectory(legacy));

        Files.writeString(current.resolve("config.yml"), "migrated");
        PluginDataMigrator.removeEmptyLegacyDirectory(legacy, current);

        assertFalse(Files.exists(legacy));
    }

    @Test
    void keepsConflictingLegacyConfigWithoutOverwritingCurrentConfig() throws Exception {
        Path legacy = temporaryDirectory.resolve("CDuels");
        Path current = temporaryDirectory.resolve("CDuels-plus");
        Files.createDirectories(legacy);
        Files.createDirectories(current);
        Files.writeString(legacy.resolve("config.yml"), "legacy");
        Files.writeString(legacy.resolve("kits.yml"), "legacy kits");
        Files.writeString(current.resolve("config.yml"), "current");
        ArrayList<String> warnings = new ArrayList<>();

        PluginDataMigrator.migrate(legacy, current, warnings::add);
        PluginDataMigrator.removeEmptyLegacyDirectory(legacy, current);

        assertEquals("current", Files.readString(current.resolve("config.yml")));
        assertEquals("legacy kits", Files.readString(current.resolve("kits.yml")));
        assertEquals("legacy", Files.readString(legacy.resolve("config.yml")));
        assertTrue(Files.isDirectory(legacy));
        assertFalse(warnings.isEmpty());
    }
}
