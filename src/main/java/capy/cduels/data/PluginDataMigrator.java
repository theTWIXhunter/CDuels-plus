package capy.cduels.data;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.function.Consumer;

public final class PluginDataMigrator {
    private PluginDataMigrator() {
    }

    public static void migrate(Path legacyDirectory, Path currentDirectory, Consumer<String> warningLogger) throws IOException {
        if (!Files.exists(legacyDirectory)) {
            return;
        }
        if (!Files.isDirectory(legacyDirectory)) {
            throw new IOException("Legacy plugin data path is not a directory: " + legacyDirectory);
        }

        Files.createDirectories(currentDirectory);
        migrateDirectory(legacyDirectory, currentDirectory, warningLogger, true);
    }

    public static void removeEmptyLegacyDirectory(Path legacyDirectory, Path currentDirectory) throws IOException {
        if (!Files.isDirectory(legacyDirectory)
            || Files.exists(legacyDirectory.resolve("config.yml"))
            || !Files.isRegularFile(currentDirectory.resolve("config.yml"))) {
            return;
        }
        try (var contents = Files.list(legacyDirectory)) {
            if (contents.findAny().isEmpty()) {
                Files.delete(legacyDirectory);
            }
        }
    }

    private static void migrateDirectory(Path source, Path target, Consumer<String> warningLogger, boolean root) throws IOException {
        try (var contents = Files.list(source)) {
            for (Path sourceEntry : contents.toList()) {
                Path targetEntry = target.resolve(sourceEntry.getFileName());
                if (Files.isDirectory(sourceEntry) && !Files.isSymbolicLink(sourceEntry)) {
                    if (Files.exists(targetEntry) && !Files.isDirectory(targetEntry)) {
                        warningLogger.accept("Keeping legacy data because the destination is not a directory: " + targetEntry);
                        continue;
                    }
                    Files.createDirectories(targetEntry);
                    migrateDirectory(sourceEntry, targetEntry, warningLogger, false);
                    continue;
                }

                if (Files.exists(targetEntry)) {
                    warningLogger.accept("Keeping legacy file because the destination already exists: " + sourceEntry);
                    continue;
                }
                Files.move(sourceEntry, targetEntry);
            }
        }

        if (!root) {
            try (var contents = Files.list(source)) {
                if (contents.findAny().isEmpty()) {
                    Files.delete(source);
                }
            }
        }
    }
}
