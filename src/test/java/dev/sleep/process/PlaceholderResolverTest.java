package dev.sleep.process;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

final class PlaceholderResolverTest {
    @Test
    void replacesLiteralReplacementCharactersSafely() {
        String result = new PlaceholderResolver().resolve("hello ${name}", Map.of("name", "A$\\B"));
        assertEquals("hello A$\\B", result);
    }

    @Test
    void rejectsUnknownPlaceholder() {
        assertThrows(IllegalArgumentException.class,
                () -> new PlaceholderResolver().resolve("${future_field}", Map.of()));
    }
}
