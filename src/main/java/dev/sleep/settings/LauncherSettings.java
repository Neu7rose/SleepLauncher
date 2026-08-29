package dev.sleep.settings;

public record LauncherSettings(
        int schemaVersion,
        String selectedInstanceId,
        String selectedAccountId,
        int maximumConcurrentDownloads,
        boolean animations,
        String updateChannel,
        Boolean richPresenceEnabled
) {
    public static final int CURRENT_SCHEMA = 2;

    public LauncherSettings {
        if (schemaVersion < CURRENT_SCHEMA) schemaVersion = CURRENT_SCHEMA;
        if (maximumConcurrentDownloads < 1 || maximumConcurrentDownloads > 32) maximumConcurrentDownloads = 6;
        if (updateChannel == null || updateChannel.isBlank()) updateChannel = "stable";
        if (richPresenceEnabled == null) richPresenceEnabled = Boolean.TRUE;
    }

    public static LauncherSettings defaults() {
        return new LauncherSettings(CURRENT_SCHEMA, null, null, 6, true, "stable", Boolean.TRUE);
    }

    public LauncherSettings withSelectedInstance(String id) {
        return new LauncherSettings(schemaVersion, id, selectedAccountId, maximumConcurrentDownloads, animations, updateChannel, richPresenceEnabled);
    }

    public LauncherSettings withSelectedAccount(String id) {
        return new LauncherSettings(schemaVersion, selectedInstanceId, id, maximumConcurrentDownloads, animations, updateChannel, richPresenceEnabled);
    }

    public LauncherSettings withRichPresenceEnabled(boolean enabled) {
        return new LauncherSettings(schemaVersion, selectedInstanceId, selectedAccountId, maximumConcurrentDownloads, animations, updateChannel, enabled);
    }
}
