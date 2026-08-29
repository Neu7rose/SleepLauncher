package dev.sleep.minecraft.asset;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class AssetIndexParserTest {
    @Test
    void readsLegacyVirtualFlagsAndLogicalNames() throws Exception {
        String json = """
                {
                  "virtual": true,
                  "map_to_resources": false,
                  "objects": {
                    "sound/random/click.ogg": {
                      "hash": "0123456789abcdef0123456789abcdef01234567",
                      "size": 123
                    }
                  }
                }
                """;

        AssetIndex index = new AssetIndexParser().parse(json);

        assertTrue(index.virtual());
        assertFalse(index.mapToResources());
        assertEquals(1, index.objects().size());
        assertEquals("sound/random/click.ogg", index.objects().getFirst().logicalName());
    }
}
