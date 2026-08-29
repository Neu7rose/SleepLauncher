package dev.sleep.discord;

import java.time.Instant;

public record DiscordActivity(
        String details,
        String state,
        Instant startedAt,
        String largeImageKey,
        String largeImageText
) {
    public DiscordActivity {
        if (details != null && details.isBlank()) details = null;
        if (state != null && state.isBlank()) state = null;
        if (largeImageKey != null && largeImageKey.isBlank()) largeImageKey = null;
        if (largeImageText != null && largeImageText.isBlank()) largeImageText = null;
    }
}
