package net.netheritearmourplus.player;

import net.netheritearmourplus.effect.NapEffectType;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardWatchEventKinds;
import java.nio.file.WatchKey;
import java.nio.file.attribute.FileTime;
import java.util.EnumSet;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

class PlayerPreferenceManagerTest {
    @TempDir
    Path directory;

    @Test
    void scheduledWriterSavesChangesBeforeServerShutdown() throws Exception {
        Path path = directory.resolve("preferences.json");
        UUID player = UUID.randomUUID();
        try (var changes = directory.getFileSystem().newWatchService();
             var preferences = new PlayerPreferenceManager(path)) {
            directory.register(changes, StandardWatchEventKinds.ENTRY_CREATE, StandardWatchEventKinds.ENTRY_MODIFY);
            preferences.setEnabled(player, NapEffectType.FIRE_RESISTANCE, true);
            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
            boolean saved = false;
            while (!saved && System.nanoTime() < deadline) {
                WatchKey key = changes.poll(Math.max(1, deadline - System.nanoTime()), TimeUnit.NANOSECONDS);
                if (key == null) {
                    break;
                }
                saved = key.pollEvents().stream().anyMatch(event -> event.context().equals(path.getFileName()));
                key.reset();
            }
            assertTrue(saved, "Background writer should replace the preferences file without waiting for shutdown");
            assertTrue(Files.readString(path).contains("fire_resistance"));
        }
    }

    @Test
    void shutdownFlushesPendingChangesAndRetainsTheExistingJsonFormat() throws Exception {
        Path path = directory.resolve("preferences.json");
        UUID player = UUID.randomUUID();
        try (var preferences = new PlayerPreferenceManager(path)) {
            preferences.load();
            preferences.setEnabled(player, NapEffectType.SPEED_1, true);
            preferences.setEnabled(player, NapEffectType.SPEED_2, true);
            preferences.setEnabled(player, NapEffectType.NIGHT_VISION, true);
        }
        assertTrue(Files.readString(path).contains("\"speed_2\""));
        try (var restored = new PlayerPreferenceManager(path)) {
            restored.load();
            assertEquals(EnumSet.of(NapEffectType.SPEED_1, NapEffectType.SPEED_2, NapEffectType.NIGHT_VISION),
                    restored.getEnabledEffects(player));
            var copy = restored.getEnabledEffects(player);
            copy.clear();
            assertEquals(3, restored.getEnabledEffects(player).size());
        }
    }

    @Test
    void repeatedNoOpCommandsDoNotRewriteOrCreateFiles() throws Exception {
        Path path = directory.resolve("preferences.json");
        UUID player = UUID.randomUUID();
        try (var preferences = new PlayerPreferenceManager(path)) {
            preferences.load();
            for (int i = 0; i < 1000; i++) {
                preferences.clear(player);
                preferences.setEnabled(player, NapEffectType.SPEED_1, false);
            }
        }
        assertFalse(Files.exists(path));

        try (var preferences = new PlayerPreferenceManager(path)) {
            preferences.setEnabled(player, NapEffectType.SPEED_1, true);
        }
        FileTime timestamp = FileTime.fromMillis(100000);
        Files.setLastModifiedTime(path, timestamp);
        try (var preferences = new PlayerPreferenceManager(path)) {
            preferences.load();
            for (int i = 0; i < 1000; i++) {
                preferences.setEnabled(player, NapEffectType.SPEED_1, true);
                preferences.clear(UUID.randomUUID());
            }
        }
        assertEquals(timestamp, Files.getLastModifiedTime(path));
    }

    @Test
    void managerCanBeReusedWhenAnotherSingleplayerWorldStarts() throws Exception {
        Path path = directory.resolve("preferences.json");
        UUID player = UUID.randomUUID();
        var preferences = new PlayerPreferenceManager(path);
        preferences.setEnabled(player, NapEffectType.SPEED_1, true);
        preferences.close();
        preferences.close();
        preferences.setEnabled(player, NapEffectType.SPEED_2, true);
        preferences.setEnabled(player, NapEffectType.SPEED_1, false);
        preferences.close();
        try (var restored = new PlayerPreferenceManager(path)) {
            restored.load();
            assertEquals(EnumSet.of(NapEffectType.SPEED_2), restored.getEnabledEffects(player));
            restored.clear(player);
        }
        try (var cleared = new PlayerPreferenceManager(path)) {
            cleared.load();
            assertTrue(cleared.getEnabledEffects(player).isEmpty());
        }
        assertTrue(Thread.getAllStackTraces().keySet().stream()
                .noneMatch(thread -> thread.isAlive() && thread.getName().equals("NetheriteArmourPlus-preferences")));
    }
}
