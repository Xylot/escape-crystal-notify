package com.escapecrystalnotify.entrance.thresholds;

import com.escapecrystalnotify.EscapeCrystalNotifyConfig;
import com.escapecrystalnotify.location.regions.Encounters;
import com.escapecrystalnotify.location.regions.RegionDefinition;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.function.Supplier;
import javax.inject.Inject;
import javax.inject.Singleton;
import net.runelite.client.config.ConfigManager;

/** Reads through to RuneLite so overlay and menu checks always use the active profile. */
@Singleton
public final class WarningThresholds {
    public static final String PREFIX = "maximumSeconds_";
    public static final int MIN_SECONDS = 2;
    private final Function<String, String> read;
    private final BiConsumer<String, Integer> write;
    private final Supplier<Object> profile;

    @Inject
    public WarningThresholds(ConfigManager configManager) {
        this(key -> configManager.getConfiguration(EscapeCrystalNotifyConfig.GROUP, key),
            (key, value) -> configManager.setConfiguration(EscapeCrystalNotifyConfig.GROUP, key, value), configManager::getProfile);
    }

    public WarningThresholds(Function<String, String> read, BiConsumer<String, Integer> write, Supplier<Object> profile) {
        this.read = read;
        this.write = write;
        this.profile = profile;
    }

    public Object profile() { return profile.get(); }

    public int get(RegionDefinition encounter) {
        String saved = read.apply(key(encounter));
        if (saved == null || saved.trim().isEmpty()) return WarningThresholdDefaults.seconds(encounter);
        try {
            return parseSeconds(saved);
        } catch (NumberFormatException e) {
            return WarningThresholdDefaults.seconds(encounter);
        }
    }

    public void set(RegionDefinition encounter, int seconds, Object editedProfile) {
        if (seconds >= MIN_SECONDS && editedProfile == profile()) {
            write.accept(key(encounter), seconds);
        }
    }

    public static int parseSeconds(String text) {
        if (text == null || !text.trim().matches("[0-9]+")) throw new NumberFormatException();
        int seconds = Integer.parseInt(text.trim());
        if (seconds < MIN_SECONDS) throw new NumberFormatException();
        return seconds;
    }

    public static String key(RegionDefinition encounter) {
        return PREFIX + Encounters.canonical(encounter).name();
    }
}
