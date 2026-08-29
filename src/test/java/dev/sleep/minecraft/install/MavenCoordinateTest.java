package dev.sleep.minecraft.install;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

final class MavenCoordinateTest {
    @Test
    void parsesClassifierAndBuildsMavenPath() {
        MavenCoordinate coordinate = MavenCoordinate.parse("net.minecraftforge:forge:1.20.1-47.4.0:universal");
        assertEquals("net/minecraftforge/forge/1.20.1-47.4.0/forge-1.20.1-47.4.0-universal.jar", coordinate.path());
    }

    @Test
    void parsesCustomExtension() {
        assertEquals("zip", MavenCoordinate.parse("example:test:1.0@zip").extension());
    }

    @Test
    void rejectsPathCharacters() {
        assertThrows(IllegalArgumentException.class, () -> MavenCoordinate.parse("example:test:../bad"));
    }
}
