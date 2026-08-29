package dev.sleep.diagnostics;

import dev.sleep.BuildInfo;
import dev.sleep.instances.service.InstanceService;
import dev.sleep.java.JavaManager;
import dev.sleep.storage.JsonSupport;
import dev.sleep.storage.SleepDirectories;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

public final class DiagnosticsExporter {
    private final SleepDirectories dirs;private final InstanceService instances;private final JavaManager java;
    public DiagnosticsExporter(SleepDirectories dirs,InstanceService instances,JavaManager java){this.dirs=dirs;this.instances=instances;this.java=java;}
    public Path export(Path destination)throws IOException{Files.createDirectories(destination.getParent());try(ZipOutputStream zip=new ZipOutputStream(Files.newOutputStream(destination))){Map<String,Object> system=new HashMap<>();system.put("sleepVersion",BuildInfo.VERSION);system.put("generatedAt",Instant.now().toString());system.put("osName",System.getProperty("os.name"));system.put("osVersion",System.getProperty("os.version"));system.put("osArch",System.getProperty("os.arch"));system.put("launcherJava",System.getProperty("java.version"));writeJson(zip,"system.json",system);writeJson(zip,"instances.json",instances.findAll());writeJson(zip,"java.json",java.detectAll());}return destination;}
    private void writeJson(ZipOutputStream zip,String name,Object value)throws IOException{zip.putNextEntry(new ZipEntry(name));byte[] bytes=JsonSupport.mapper().writerWithDefaultPrettyPrinter().writeValueAsString(value).getBytes(StandardCharsets.UTF_8);zip.write(bytes);zip.closeEntry();}
}
