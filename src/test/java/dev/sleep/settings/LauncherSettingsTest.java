package dev.sleep.settings;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

final class LauncherSettingsTest {
    @Test
    void richPresenceIsEnabledByDefault() {
        assertTrue(LauncherSettings.defaults().richPresenceEnabled());
    }
}
