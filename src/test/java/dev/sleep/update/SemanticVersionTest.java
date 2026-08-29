package dev.sleep.update;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class SemanticVersionTest {
    @Test
    void comparesNumerically() {
        assertTrue(SemanticVersion.parse("0.10.0").compareTo(SemanticVersion.parse("0.9.0")) > 0);
    }

    @Test
    void acceptsPrereleaseSuffixForCurrentBuilds() {
        assertEquals(new SemanticVersion(1, 2, 3), SemanticVersion.parse("1.2.3-alpha"));
    }
}
