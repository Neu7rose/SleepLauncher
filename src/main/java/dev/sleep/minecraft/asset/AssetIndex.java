package dev.sleep.minecraft.asset;

import java.util.List;

public record AssetIndex(boolean virtual, boolean mapToResources, List<AssetObject> objects) {
    public AssetIndex {
        objects = objects == null ? List.of() : List.copyOf(objects);
    }
}
