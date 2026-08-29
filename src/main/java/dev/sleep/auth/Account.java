package dev.sleep.auth;

import java.time.Instant;

public record Account(
        String id,
        String minecraftUuid,
        String username,
        String xuid,
        Instant addedAt,
        Instant lastUsedAt,
        boolean offline
) {
    public Account {
        if (addedAt == null) addedAt = Instant.now();
    }

    public Account withLastUsed(Instant when) {
        return new Account(id, minecraftUuid, username, xuid, addedAt, when, offline);
    }
}
