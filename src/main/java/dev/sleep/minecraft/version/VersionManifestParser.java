package dev.sleep.minecraft.version;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import dev.sleep.storage.JsonSupport;
import java.io.IOException;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;

public final class VersionManifestParser {
    private final ObjectMapper mapper=JsonSupport.mapper();
    public MinecraftVersionManifest parse(String json)throws IOException{JsonNode root=mapper.readTree(json);JsonNode latest=root.path("latest");List<MinecraftVersionReference> versions=new ArrayList<>();for(JsonNode item:root.path("versions")){versions.add(new MinecraftVersionReference(required(item,"id"),required(item,"type"),URI.create(required(item,"url")),required(item,"sha1")));}return new MinecraftVersionManifest(required(latest,"release"),required(latest,"snapshot"),List.copyOf(versions));}
    private String required(JsonNode node,String field)throws IOException{String value=node.path(field).asText(null);if(value==null||value.isBlank())throw new IOException("Missing manifest field: "+field);return value;}
}
