package dev.sleep.minecraft.asset;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import dev.sleep.storage.JsonSupport;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

public final class AssetIndexParser {
    private final ObjectMapper mapper = JsonSupport.mapper();
    public AssetIndex parse(String json) throws IOException {
        JsonNode root = mapper.readTree(json);
        JsonNode objects = root.path("objects");
        if (!objects.isObject()) throw new IOException("Invalid asset index");
        List<AssetObject> result = new ArrayList<>();
        var fields = objects.fields();
        while (fields.hasNext()) {
            var entry = fields.next(); String hash = entry.getValue().path("hash").asText(null); long size = entry.getValue().path("size").asLong(-1);
            if (hash == null || !hash.matches("[0-9a-fA-F]{40}") || size < 0) throw new IOException("Invalid asset: " + entry.getKey());
            result.add(new AssetObject(entry.getKey(), hash.toLowerCase(), size));
        }
        return new AssetIndex(root.path("virtual").asBoolean(false), root.path("map_to_resources").asBoolean(false), List.copyOf(result));
    }
}
