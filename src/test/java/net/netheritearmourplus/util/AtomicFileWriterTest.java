package net.netheritearmourplus.util;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class AtomicFileWriterTest {
    @TempDir
    Path directory;

    @Test
    void replacesCompleteFileAndCleansTemporaryFiles() throws Exception {
        Path target = directory.resolve("preferences.json");
        AtomicFileWriter.write(target, "old");
        AtomicFileWriter.write(target, "new complete contents");
        assertEquals("new complete contents", Files.readString(target));
        try (var files = Files.list(directory)) {
            assertEquals(1, files.count());
        }
    }

    @Test
    void failedReplacementPreservesExistingTargetAndCleansTemporaryFile() throws Exception {
        Path target = Files.createDirectory(directory.resolve("blocked.json"));
        Path original = target.resolve("original.json");
        Files.writeString(original, "original contents");
        assertThrows(IOException.class, () -> AtomicFileWriter.write(target, "replacement"));
        assertEquals("original contents", Files.readString(original));
        try (var files = Files.list(directory)) {
            assertEquals(1, files.count());
        }
    }
}
