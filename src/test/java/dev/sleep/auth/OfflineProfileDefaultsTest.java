package dev.sleep.auth;

import dev.sleep.security.InMemoryCredentialStore;
import dev.sleep.storage.SleepDirectories;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

final class OfflineProfileDefaultsTest {
    @TempDir
    Path temp;

    private SleepDirectories dirs() {
        return new SleepDirectories(temp, temp.resolve("config"), temp.resolve("instances"),
                temp.resolve("cache"), temp.resolve("versions"), temp.resolve("assets"),
                temp.resolve("libraries"), temp.resolve("java"), temp.resolve("logs"),
                temp.resolve("temp"), temp.resolve("downloads"), temp.resolve("update"));
    }

    @Test
    void legacyLocalProfilesArePreservedButCannotLaunch() throws Exception {
        SleepDirectories dirs = dirs();
        dirs.createRequiredDirectories();
        AuthenticationService auth = new AuthenticationService(dirs, new InMemoryCredentialStore());
        Account legacy = new Account("offline-example", "example", "Legacy", null,
                Instant.EPOCH, Instant.EPOCH, true);
        new AccountRepository(dirs.config()).save(List.of(legacy));
        assertFalse(auth.offlineTestEnabled());
        assertThrows(IOException.class, () -> auth.addOfflineTestAccount("Legacy"));
        assertThrows(IOException.class, () -> auth.session(legacy));
        assertEquals(List.of(legacy), auth.accounts());
    }

    @Test
    void corruptDataCannotSilentlyTurnIntoAnEmptyAccountList() throws Exception {
        Path file = temp.resolve("accounts.json");
        Files.writeString(file, "[{");
        AccountRepository repository = new AccountRepository(temp);
        assertThrows(IOException.class, repository::load);
        assertEquals("[{", Files.readString(file));
    }
}
