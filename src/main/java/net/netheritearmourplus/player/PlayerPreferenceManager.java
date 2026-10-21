package net.netheritearmourplus.player;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import net.fabricmc.loader.api.FabricLoader;
import net.netheritearmourplus.NetheriteArmourPlus;
import net.netheritearmourplus.effect.NapEffectType;
import net.netheritearmourplus.util.AtomicFileWriter;

import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

/**
 * Persists player-selected effects between sessions.
 */
public final class PlayerPreferenceManager implements AutoCloseable {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final String FILE_NAME = "netheritearmourplus-player-settings.json";

    private final Path filePath;
    private final Map<UUID, EnumSet<NapEffectType>> enabledEffectsByPlayer = new LinkedHashMap<>();
    private ScheduledThreadPoolExecutor writer;
    private ScheduledFuture<?> pendingSave;
    private long revision;
    private long savedRevision;
    private boolean closing;

    public PlayerPreferenceManager() {
        this(FabricLoader.getInstance().getConfigDir().resolve(FILE_NAME));
    }

    PlayerPreferenceManager(Path filePath) {
        this.filePath = filePath;
    }

    public synchronized void load() {
        enabledEffectsByPlayer.clear();

        if (!Files.exists(filePath)) {
            return;
        }

        try (Reader reader = Files.newBufferedReader(filePath)) {
            StoredPreferences storedPreferences = GSON.fromJson(reader, StoredPreferences.class);
            if (storedPreferences == null || storedPreferences.players == null) {
                return;
            }

            for (Map.Entry<String, Set<String>> entry : storedPreferences.players.entrySet()) {
                try {
                    UUID playerId = UUID.fromString(entry.getKey());
                    Set<String> storedEffects = entry.getValue();
                    if (storedEffects == null) {
                        NetheriteArmourPlus.LOGGER.warn("{} Ignoring null effect list for player '{}' in saved preferences.", NetheriteArmourPlus.getLogPrefix(), entry.getKey());
                        continue;
                    }

                    EnumSet<NapEffectType> effects = EnumSet.noneOf(NapEffectType.class);
                    for (String effectId : storedEffects) {
                        if (effectId == null) {
                            NetheriteArmourPlus.LOGGER.warn("{} Ignoring null effect entry for player '{}' in saved preferences.", NetheriteArmourPlus.getLogPrefix(), entry.getKey());
                            continue;
                        }

                        NapEffectType effect = NapEffectType.fromStorageId(effectId);
                        if (effect != null) {
                            effects.add(effect);
                        }
                    }
                    if (!effects.isEmpty()) {
                        enabledEffectsByPlayer.put(playerId, effects);
                    }
                } catch (IllegalArgumentException ignored) {
                    NetheriteArmourPlus.LOGGER.warn("{} Ignoring invalid player UUID '{}' in saved preferences.", NetheriteArmourPlus.getLogPrefix(), entry.getKey());
                }
            }

            NetheriteArmourPlus.LOGGER.debug("{} Loaded {} player preference entries.", NetheriteArmourPlus.getLogPrefix(), enabledEffectsByPlayer.size());
        } catch (IOException | JsonParseException | IllegalStateException exception) {
            NetheriteArmourPlus.LOGGER.warn("{} Failed to load player preferences.", NetheriteArmourPlus.getLogPrefix(), exception);
        }
    }

    public synchronized EnumSet<NapEffectType> getEnabledEffects(UUID playerId) {
        EnumSet<NapEffectType> effects = enabledEffectsByPlayer.get(playerId);
        return effects == null ? EnumSet.noneOf(NapEffectType.class) : EnumSet.copyOf(effects);
    }

    public synchronized void setEnabled(UUID playerId, NapEffectType effect, boolean enabled) {
        EnumSet<NapEffectType> effects = enabledEffectsByPlayer.get(playerId);
        if (enabled == (effects != null && effects.contains(effect))) {
            return;
        }

        if (enabled) {
            if (effects == null) {
                effects = EnumSet.noneOf(NapEffectType.class);
                enabledEffectsByPlayer.put(playerId, effects);
            }
            effects.add(effect);
        } else {
            effects.remove(effect);
            if (effects.isEmpty()) {
                enabledEffectsByPlayer.remove(playerId);
            }
        }

        revision++;
        scheduleSave(1);
    }

    public synchronized void clear(UUID playerId) {
        if (enabledEffectsByPlayer.remove(playerId) != null) {
            revision++;
            scheduleSave(1);
        }
    }

    private void scheduleSave(int delaySeconds) {
        if (closing || pendingSave != null) {
            return;
        }
        if (writer == null) {
            writer = new ScheduledThreadPoolExecutor(1, task -> {
                Thread thread = new Thread(task, "NetheriteArmourPlus-preferences");
                thread.setDaemon(true);
                return thread;
            });
            writer.setRemoveOnCancelPolicy(true);
            writer.setExecuteExistingDelayedTasksAfterShutdownPolicy(false);
        }
        pendingSave = writer.schedule(this::savePending, delaySeconds, TimeUnit.SECONDS);
    }

    private StoredPreferences snapshot() {
        StoredPreferences storedPreferences = new StoredPreferences();
        for (Map.Entry<UUID, EnumSet<NapEffectType>> entry : enabledEffectsByPlayer.entrySet()) {
            Set<String> effects = new LinkedHashSet<>();
            for (NapEffectType effect : entry.getValue()) {
                effects.add(effect.storageId());
            }
            storedPreferences.players.put(entry.getKey().toString(), effects);
        }
        return storedPreferences;
    }

    private void savePending() {
        StoredPreferences preferences;
        long targetRevision;
        synchronized (this) {
            pendingSave = null;
            if (revision == savedRevision) {
                return;
            }
            preferences = snapshot();
            targetRevision = revision;
        }

        try {
            AtomicFileWriter.write(filePath, GSON.toJson(preferences));
            synchronized (this) {
                savedRevision = targetRevision;
            }
            NetheriteArmourPlus.LOGGER.debug("{} Saved player preferences to {}", NetheriteArmourPlus.getLogPrefix(), filePath);
        } catch (IOException exception) {
            NetheriteArmourPlus.LOGGER.warn("{} Failed to save player preferences.", NetheriteArmourPlus.getLogPrefix(), exception);
            synchronized (this) {
                scheduleSave(5);
            }
        }
    }

    @Override
    public void close() {
        ScheduledThreadPoolExecutor activeWriter;
        synchronized (this) {
            activeWriter = writer;
            if (activeWriter == null) {
                return;
            }
            closing = true;
            if (pendingSave != null) {
                pendingSave.cancel(false);
                pendingSave = null;
            }
            activeWriter.execute(this::savePending);
            activeWriter.shutdown();
        }
        // Wait outside the monitor so the writer can finish its final snapshot and save.
        activeWriter.close();
        synchronized (this) {
            writer = null;
            closing = false;
        }
    }

    private static final class StoredPreferences {
        private final Map<String, Set<String>> players = new LinkedHashMap<>();
    }
}
