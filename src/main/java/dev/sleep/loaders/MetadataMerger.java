package dev.sleep.loaders;

import dev.sleep.minecraft.metadata.MinecraftVersionMetadata;
import java.util.ArrayList;
import java.util.List;

public final class MetadataMerger {
    public MinecraftVersionMetadata merge(MinecraftVersionMetadata base,MinecraftVersionMetadata overlay){
        var libraries=new ArrayList<>(base.libraries());libraries.addAll(overlay.libraries());var jvm=new ArrayList<>(base.jvmArguments());jvm.addAll(overlay.jvmArguments());var game=new ArrayList<>(base.gameArguments());game.addAll(overlay.gameArguments());
        return new MinecraftVersionMetadata(overlay.id(),overlay.type()==null?base.type():overlay.type(),overlay.mainClass()==null?base.mainClass():overlay.mainClass(),base.assets(),base.assetIndex(),base.client(),base.javaVersion(),ListCopy.uniqueLibraries(libraries),List.copyOf(jvm),List.copyOf(game),overlay.legacyMinecraftArguments()!=null?overlay.legacyMinecraftArguments():base.legacyMinecraftArguments(),base.logging(),base.id());
    }
    private static final class ListCopy {
        static java.util.List<dev.sleep.minecraft.library.MinecraftLibrary> uniqueLibraries(java.util.List<dev.sleep.minecraft.library.MinecraftLibrary> libs){java.util.LinkedHashMap<String,dev.sleep.minecraft.library.MinecraftLibrary> map=new java.util.LinkedHashMap<>();for(var lib:libs)map.put(lib.name(),lib);return java.util.List.copyOf(map.values());}
    }
}
