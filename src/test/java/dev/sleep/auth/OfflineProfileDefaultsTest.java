package dev.sleep.auth;

import dev.sleep.security.InMemoryCredentialStore;
import dev.sleep.storage.SleepDirectories;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertTrue;

final class OfflineProfileDefaultsTest {
    @TempDir
    Path temp;

    @Test
    void offlineProfilesAreEnabledByDefault() throws Exception {
        String oldProperty = System.getProperty("sleep.offlineTest");
        try {
            System.clearProperty("sleep.offlineTest");
            SleepDirectories dirs = new SleepDirectories(
                    temp,
                    temp.resolve("config"),
                    temp.resolve("instances"),
                    temp.resolve("cache"),
                    temp.resolve("versions"),
                    temp.resolve("assets"),
                    temp.resolve("libraries"),
                    temp.resolve("java"),
                    temp.resolve("logs"),
                    temp.resolve("temp"),
                    temp.resolve("downloads"),
                    temp.resolve("update")
            );
            dirs.createRequiredDirectories();
            AuthenticationService auth = new AuthenticationService(dirs, new InMemoryCredentialStore());
            assertTrue(auth.offlineTestEnabled());
        } finally {
            if (oldProperty == null) System.clearProperty("sleep.offlineTest");
            else System.setProperty("sleep.offlineTest", oldProperty);
        }
    }
}
