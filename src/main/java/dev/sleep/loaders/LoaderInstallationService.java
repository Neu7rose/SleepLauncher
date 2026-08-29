package dev.sleep.loaders;

import dev.sleep.download.Checksum;
import dev.sleep.download.ChecksumAlgorithm;
import dev.sleep.download.DownloadManager;
import dev.sleep.download.DownloadRequest;
import dev.sleep.instances.model.LoaderType;
import dev.sleep.instances.model.MinecraftInstance;
import dev.sleep.instances.model.InstanceInstallationState;
import dev.sleep.instances.service.InstanceService;
import dev.sleep.java.JavaManager;
import dev.sleep.minecraft.install.MavenCoordinate;
import dev.sleep.minecraft.install.MinecraftInstallListener;
import dev.sleep.minecraft.install.MinecraftInstallation;
import dev.sleep.minecraft.install.MinecraftInstaller;
import dev.sleep.minecraft.library.MinecraftLibrary;
import dev.sleep.minecraft.metadata.DownloadInfo;
import dev.sleep.minecraft.metadata.MinecraftVersionMetadata;
import dev.sleep.minecraft.metadata.VersionMetadataParser;
import dev.sleep.minecraft.rule.PlatformContext;
import dev.sleep.minecraft.rule.RuleEvaluator;
import dev.sleep.storage.AtomicFiles;
import dev.sleep.storage.SleepDirectories;

import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.ConcurrentHashMap;

public final class LoaderInstallationService {
    private final SleepDirectories dirs;private final DownloadManager downloads;private final MinecraftInstaller vanilla;private final JavaManager javaManager;private final InstanceService instances;private final FabricMetaClient fabric=new FabricMetaClient();private final QuiltMetaClient quilt=new QuiltMetaClient();private final MavenMetadataVersionClient mavenVersions=new MavenMetadataVersionClient();private final VersionMetadataParser parser=new VersionMetadataParser();private final MetadataMerger merger=new MetadataMerger();private final RuleEvaluator rules=new RuleEvaluator();private final RemoteChecksumClient checksums=new RemoteChecksumClient();private final ConcurrentHashMap<String,CachedInstallation> resolvedCache=new ConcurrentHashMap<>();
    public LoaderInstallationService(SleepDirectories dirs,DownloadManager downloads,MinecraftInstaller vanilla,JavaManager javaManager,InstanceService instances){this.dirs=dirs;this.downloads=downloads;this.vanilla=vanilla;this.javaManager=javaManager;this.instances=instances;}
    public List<LoaderVersion> versions(LoaderType type,String minecraft)throws IOException,InterruptedException{return switch(type){
        case VANILLA->List.of(new LoaderVersion(minecraft,true));
        case FABRIC->fabric.versions(minecraft);
        case QUILT->quilt.versions(minecraft);
        case FORGE->forgeVersions(minecraft);
        case NEOFORGE->neoForgeVersions(minecraft);
    };}
    public MinecraftInstallation install(MinecraftInstance instance,MinecraftInstallListener listener)throws IOException,InterruptedException{
        try {
            MinecraftInstallation base=vanilla.install(instance,listener);
            if(instance.loader()==LoaderType.VANILLA){resolvedCache.put(instance.id(),new CachedInstallation(signature(instance),base));return base;}
            MinecraftInstallation installed=switch(instance.loader()){case FABRIC->installMetaProfile(base,instance,fabric.profile(instance.minecraftVersion(),requireLoader(instance)));case QUILT->installMetaProfile(base,instance,quilt.profile(instance.minecraftVersion(),requireLoader(instance)));case FORGE->installInstallerBridge(base,instance,false,listener);case NEOFORGE->installInstallerBridge(base,instance,true,listener);default->base;};
            instances.setInstallationState(instance.id(),InstanceInstallationState.READY);
            resolvedCache.put(instance.id(),new CachedInstallation(signature(instance),installed));
            return installed;
        } catch(IOException|InterruptedException|RuntimeException e) {
            try { instances.setInstallationState(instance.id(),InstanceInstallationState.ERROR); } catch(IOException ignored) { }
            throw e;
        }
    }
    public MinecraftInstallation resolveInstalled(MinecraftInstance instance)throws IOException{
        String signature=signature(instance);CachedInstallation cached=resolvedCache.get(instance.id());
        if(cached!=null&&cached.signature().equals(signature)&&Files.isRegularFile(cached.installation().clientJar()))return cached.installation();
        MinecraftInstallation base=vanilla.resolveInstalled(instance);
        MinecraftInstallation resolved;
        if(instance.loader()==LoaderType.VANILLA)resolved=base;
        else{Path loaderJson=loaderMetadataPath(instance);if(!Files.isRegularFile(loaderJson))throw new IOException(instance.loader().displayName()+" is not installed");MinecraftVersionMetadata overlay=parser.parse(Files.readString(loaderJson,StandardCharsets.UTF_8));MinecraftVersionMetadata merged=merger.merge(base.metadata(),overlay);resolved=new MinecraftInstallation(merged,loaderJson,base.clientJar(),base.assetIndex(),resolveLibraries(merged),base.loggingConfig(),base.nativesDirectory());}
        resolvedCache.put(instance.id(),new CachedInstallation(signature,resolved));
        return resolved;
    }
    public void warmup(MinecraftInstance instance){try{if(instance.installationState()==InstanceInstallationState.READY)resolveInstalled(instance);}catch(IOException ignored){}}
    private String signature(MinecraftInstance instance){return instance.minecraftVersion()+"|"+instance.loader()+"|"+(instance.loaderVersion()==null?"":instance.loaderVersion());}

    private MinecraftInstallation installMetaProfile(MinecraftInstallation base,MinecraftInstance instance,String profile)throws IOException,InterruptedException{Path file=loaderMetadataPath(instance);Files.createDirectories(file.getParent());Path tmp=file.resolveSibling(file.getFileName()+".tmp");Files.writeString(tmp,profile,StandardCharsets.UTF_8);AtomicFiles.replace(tmp,file);MinecraftVersionMetadata overlay=parser.parse(profile);MinecraftVersionMetadata merged=merger.merge(base.metadata(),overlay);downloadLibraries(overlay);return new MinecraftInstallation(merged,file,base.clientJar(),base.assetIndex(),resolveLibraries(merged),base.loggingConfig(),base.nativesDirectory());}
    private MinecraftInstallation installInstallerBridge(MinecraftInstallation base,MinecraftInstance instance,boolean neo,MinecraftInstallListener listener)throws IOException,InterruptedException{
        String loader=requireLoader(instance);String coordinateVersion=neo?loader:instance.minecraftVersion()+"-"+loader;String baseUrl=neo?"https://maven.neoforged.net/releases/net/neoforged/neoforge/":"https://maven.minecraftforge.net/net/minecraftforge/forge/";String artifact=neo?"neoforge":"forge";URI jarUri=URI.create(baseUrl+coordinateVersion+"/"+artifact+"-"+coordinateVersion+"-installer.jar");Checksum checksum=null;try{String hash=checksums.read(URI.create(jarUri+".sha256"),64);checksum=new Checksum(ChecksumAlgorithm.SHA256,hash);}catch(Exception ignored){try{String hash=checksums.read(URI.create(jarUri+".sha1"),40);checksum=new Checksum(ChecksumAlgorithm.SHA1,hash);}catch(Exception ignored2){}}
        Path installer=dirs.downloads().resolve("loaders").resolve(artifact+"-"+coordinateVersion+"-installer.jar");downloads.downloadBlocking(new DownloadRequest(jarUri,installer,null,checksum,Duration.ofSeconds(90)),null);Path compat=dirs.cache().resolve("loader-installs").resolve(instance.id());prepareCompatibilityRoot(base,instance,compat);int javaMajor=base.metadata().javaVersion().majorVersion();Path java=javaManager.resolve(javaMajor).executable();listener.onStage("Executando installer "+instance.loader().displayName());ProcessBuilder pb=new ProcessBuilder(java.toString(),"-jar",installer.toString(),neo?"--install-client":"--installClient",compat.toString());pb.directory(compat.toFile());pb.redirectErrorStream(true);sanitizeEnvironment(pb);Process process=pb.start();var outputTask=new java.util.concurrent.FutureTask<byte[]>(()->process.getInputStream().readAllBytes());Thread.ofVirtual().name("sleep-loader-installer-output").start(outputTask);String output;try{if(!process.waitFor(12,TimeUnit.MINUTES)){process.destroyForcibly();throw new IOException("Loader installer timed out");}output=new String(outputTask.get(5,TimeUnit.SECONDS),StandardCharsets.UTF_8);}catch(InterruptedException e){process.destroyForcibly();Thread.currentThread().interrupt();throw e;}catch(java.util.concurrent.ExecutionException|java.util.concurrent.TimeoutException e){process.destroyForcibly();throw new IOException("Unable to read loader installer output",e);}if(process.exitValue()!=0)throw new IOException(instance.loader().displayName()+" installer failed ("+process.exitValue()+"): "+tail(output,1200));
        copyTree(compat.resolve("libraries"),dirs.libraries());Path generated=findGeneratedVersion(compat.resolve("versions"),instance.minecraftVersion());Path sourceJson=generated.resolve(generated.getFileName()+".json");if(!Files.isRegularFile(sourceJson))throw new IOException("Loader installer did not generate version metadata");Path target=loaderMetadataPath(instance);Files.createDirectories(target.getParent());Files.copy(sourceJson,target,StandardCopyOption.REPLACE_EXISTING);MinecraftVersionMetadata overlay=parser.parse(Files.readString(target,StandardCharsets.UTF_8));MinecraftVersionMetadata merged=merger.merge(base.metadata(),overlay);return new MinecraftInstallation(merged,target,base.clientJar(),base.assetIndex(),resolveLibraries(merged),base.loggingConfig(),base.nativesDirectory());
    }
    private void prepareCompatibilityRoot(MinecraftInstallation base,MinecraftInstance instance,Path root)throws IOException{deleteTree(root);Files.createDirectories(root.resolve("versions").resolve(instance.minecraftVersion()));Files.createDirectories(root.resolve("libraries"));Files.createDirectories(root.resolve("assets"));Files.copy(base.versionJson(),root.resolve("versions").resolve(instance.minecraftVersion()).resolve(instance.minecraftVersion()+".json"),StandardCopyOption.REPLACE_EXISTING);Files.copy(base.clientJar(),root.resolve("versions").resolve(instance.minecraftVersion()).resolve(instance.minecraftVersion()+".jar"),StandardCopyOption.REPLACE_EXISTING);Files.writeString(root.resolve("launcher_profiles.json"),"{\"profiles\":{}}",StandardCharsets.UTF_8);}
    private void downloadLibraries(MinecraftVersionMetadata metadata)throws IOException,InterruptedException{for(MinecraftLibrary lib:metadata.libraries()){if(!rules.allowed(lib.rules(),PlatformContext.current(),Map.of()))continue;DownloadInfo info=lib.artifact()!=null?lib.artifact():fallback(lib);if(info==null)continue;Path target=libraryPath(info.path()!=null?info.path():MavenCoordinate.parse(lib.name()).path());Checksum checksum=info.sha1()==null?null:new Checksum(ChecksumAlgorithm.SHA1,info.sha1());downloads.downloadBlocking(new DownloadRequest(info.uri(),target,info.size(),checksum,Duration.ofSeconds(60)),null);}}
    private List<Path> resolveLibraries(MinecraftVersionMetadata metadata)throws IOException{List<Path> result=new ArrayList<>();for(MinecraftLibrary lib:metadata.libraries())if(rules.allowed(lib.rules(),PlatformContext.current(),Map.of())){DownloadInfo info=lib.artifact()!=null?lib.artifact():fallback(lib);String relative=info!=null&&info.path()!=null?info.path():MavenCoordinate.parse(lib.name()).path();Path path=libraryPath(relative);if(Files.isRegularFile(path)||info!=null)result.add(path);}return List.copyOf(result);}
    private DownloadInfo fallback(MinecraftLibrary lib){if(lib.repository()==null)return null;try{String path=MavenCoordinate.parse(lib.name()).path();return new DownloadInfo(path,null,null,URI.create(lib.repository().toString().replaceAll("/+$","")+"/"+path));}catch(Exception e){return null;}}
    private Path libraryPath(String rel)throws IOException{Path root=dirs.libraries().toAbsolutePath().normalize();Path p=root.resolve(rel).normalize();if(!p.startsWith(root))throw new IOException("Library path escaped root");return p;}
    private Path loaderMetadataPath(MinecraftInstance i){return dirs.versions().resolve(i.id()+"-loader").resolve(i.id()+"-loader.json");}
    private String requireLoader(MinecraftInstance i)throws IOException{if(i.loaderVersion()==null||i.loaderVersion().isBlank())throw new IOException("Loader version is missing");return i.loaderVersion();}
    private void sanitizeEnvironment(ProcessBuilder pb){var env=pb.environment();String root=env.get("SystemRoot"),temp=env.get("TEMP"),tmp=env.get("TMP");env.clear();if(root!=null)env.put("SystemRoot",root);if(temp!=null)env.put("TEMP",temp);if(tmp!=null)env.put("TMP",tmp);}
    private Path findGeneratedVersion(Path versions,String base)throws IOException{if(!Files.isDirectory(versions))throw new IOException("Installer versions directory missing");try(var stream=Files.list(versions)){return stream.filter(Files::isDirectory).filter(p->!p.getFileName().toString().equals(base)).max(Comparator.comparingLong(p->{try{return Files.getLastModifiedTime(p).toMillis();}catch(IOException e){return 0;}})).orElseThrow(()->new IOException("Installer generated no loader version"));}}
    private void copyTree(Path source,Path dest)throws IOException{
        if(!Files.isDirectory(source,java.nio.file.LinkOption.NOFOLLOW_LINKS))return;
        Path sourceRoot=source.toAbsolutePath().normalize(),destRoot=dest.toAbsolutePath().normalize();
        try(var stream=Files.walk(sourceRoot)){
            for(Path p:stream.toList()){
                var attrs=Files.readAttributes(p,java.nio.file.attribute.BasicFileAttributes.class,java.nio.file.LinkOption.NOFOLLOW_LINKS);
                if(attrs.isSymbolicLink()||Files.isSymbolicLink(p))throw new IOException("Symbolic link rejected while copying loader files: "+p);
                Path rel=sourceRoot.relativize(p);Path target=destRoot.resolve(rel).normalize();
                if(!target.startsWith(destRoot))throw new IOException("Copy escaped target");
                if(attrs.isDirectory())Files.createDirectories(target);else if(attrs.isRegularFile()){Files.createDirectories(target.getParent());Files.copy(p,target,StandardCopyOption.REPLACE_EXISTING,java.nio.file.LinkOption.NOFOLLOW_LINKS);}
            }
        }
    }
    private void deleteTree(Path path){if(!Files.exists(path))return;try(var stream=Files.walk(path)){for(Path p:stream.sorted(Comparator.reverseOrder()).toList())try{Files.deleteIfExists(p);}catch(IOException ignored){}}catch(IOException ignored){}}
    private String tail(String value,int max){return value.length()<=max?value:value.substring(value.length()-max);}
    private List<LoaderVersion> forgeVersions(String minecraft)throws IOException,InterruptedException{String prefix=minecraft+"-";return mavenVersions.versions(URI.create("https://maven.minecraftforge.net/net/minecraftforge/forge/maven-metadata.xml")).stream().filter(v->v.startsWith(prefix)).map(v->new LoaderVersion(v.substring(prefix.length()),true)).toList();}
    private List<LoaderVersion> neoForgeVersions(String minecraft)throws IOException,InterruptedException{String[] p=minecraft.split("\\.");if(p.length<2||!p[0].equals("1"))return List.of();String patch=p.length>=3?p[2]:"0";String prefix=p[1]+"."+patch+".";return mavenVersions.versions(URI.create("https://maven.neoforged.net/releases/net/neoforged/neoforge/maven-metadata.xml")).stream().filter(v->v.startsWith(prefix)).map(v->new LoaderVersion(v,!v.toLowerCase().contains("beta"))).toList();}

    private record CachedInstallation(String signature,MinecraftInstallation installation){}
}
