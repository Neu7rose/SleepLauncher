package dev.sleep.minecraft.install;

import dev.sleep.download.Checksum;
import dev.sleep.download.ChecksumAlgorithm;
import dev.sleep.download.DownloadListener;
import dev.sleep.download.DownloadManager;
import dev.sleep.download.DownloadProgress;
import dev.sleep.download.DownloadRequest;
import dev.sleep.instances.model.InstanceInstallationState;
import dev.sleep.instances.model.MinecraftInstance;
import dev.sleep.instances.service.InstanceService;
import dev.sleep.minecraft.asset.AssetIndex;
import dev.sleep.minecraft.asset.AssetIndexParser;
import dev.sleep.minecraft.asset.AssetObject;
import dev.sleep.minecraft.library.MinecraftLibrary;
import dev.sleep.minecraft.metadata.AssetIndexReference;
import dev.sleep.minecraft.metadata.DownloadInfo;
import dev.sleep.minecraft.metadata.MinecraftVersionMetadata;
import dev.sleep.minecraft.metadata.VersionMetadataParser;
import dev.sleep.minecraft.rule.PlatformContext;
import dev.sleep.minecraft.rule.RuleEvaluator;
import dev.sleep.minecraft.version.MinecraftVersionReference;
import dev.sleep.minecraft.version.VersionManifestClient;
import dev.sleep.security.SafeZipExtractor;
import dev.sleep.storage.SleepDirectories;

import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;

public final class MinecraftInstaller {
    private final SleepDirectories directories;
    private final DownloadManager downloads;
    private final InstanceService instances;
    private final VersionManifestClient manifests = new VersionManifestClient();
    private final VersionMetadataParser metadataParser = new VersionMetadataParser();
    private final AssetIndexParser assetParser = new AssetIndexParser();
    private final RuleEvaluator rules = new RuleEvaluator();
    private final SafeZipExtractor extractor = new SafeZipExtractor();

    public MinecraftInstaller(SleepDirectories directories, DownloadManager downloads, InstanceService instances) {
        this.directories=directories; this.downloads=downloads; this.instances=instances;
    }

    public MinecraftInstallation install(MinecraftInstance instance, MinecraftInstallListener listener) throws IOException, InterruptedException {
        MinecraftInstallListener l=listener==null?new MinecraftInstallListener(){}:listener;
        instances.setInstallationState(instance.id(), InstanceInstallationState.VERIFYING);
        try {
            l.onStage("Consultando versões do Minecraft");
            var manifest=manifests.fetch();
            MinecraftVersionReference reference=manifest.versions().stream().filter(v->v.id().equals(instance.minecraftVersion())).findFirst()
                    .orElseThrow(()->new IOException("Minecraft version not found: "+instance.minecraftVersion()));
            Path versionDir=directories.versions().resolve(reference.id()); Files.createDirectories(versionDir);
            Path versionJson=versionDir.resolve(reference.id()+".json");
            fetch(new DownloadRequest(reference.metadataUri(),versionJson,null,new Checksum(ChecksumAlgorithm.SHA1,reference.sha1()),Duration.ofSeconds(45)),l,"Version metadata");
            MinecraftVersionMetadata metadata=metadataParser.parse(Files.readString(versionJson,StandardCharsets.UTF_8));
            if(metadata.client()==null) throw new IOException("Version has no client download metadata");

            instances.setInstallationState(instance.id(), InstanceInstallationState.DOWNLOADING);
            List<DownloadRequest> requests=new ArrayList<>();
            Path clientJar=versionDir.resolve(reference.id()+".jar"); add(requests,metadata.client(),clientJar);
            List<Path> classpath=new ArrayList<>();
            List<NativeArtifact> natives=new ArrayList<>();
            PlatformContext platform=PlatformContext.current();
            for(MinecraftLibrary library:metadata.libraries()) {
                if(!rules.allowed(library.rules(),platform,Map.of())) continue;
                DownloadInfo artifact=library.artifact()!=null?library.artifact():fallbackArtifact(library);
                if(artifact!=null){Path path=libraryPath(artifact.path()!=null?artifact.path():MavenCoordinate.parse(library.name()).path());add(requests,artifact,path);classpath.add(path);}
                String classifier=library.natives().get(platform.os().metadataName());
                if(classifier!=null){classifier=classifier.replace("${arch}",platform.architecture().matches("(?i)(x86|i[3-6]86)")?"32":"64");DownloadInfo nativeInfo=library.classifiers().get(classifier);if(nativeInfo!=null){Path nativePath=libraryPath(nativeInfo.path()!=null?nativeInfo.path():nativePathFromCoordinate(library.name(),classifier));add(requests,nativeInfo,nativePath);if(natives.stream().noneMatch(existingNative->existingNative.archive().equals(nativePath)))natives.add(new NativeArtifact(nativePath,new HashSet<>(library.extractExcludes())));}}
            }

            Path indexPath=null;
            AssetIndexReference indexRef=metadata.assetIndex();
            if(indexRef!=null){indexPath=directories.assets().resolve("indexes").resolve(indexRef.id()+".json");Files.createDirectories(indexPath.getParent());requests.add(new DownloadRequest(indexRef.uri(),indexPath,indexRef.size(),new Checksum(ChecksumAlgorithm.SHA1,indexRef.sha1()),Duration.ofSeconds(45)));}
            Path loggingPath=null;
            if(metadata.logging()!=null&&metadata.logging().file()!=null){DownloadInfo file=metadata.logging().file();loggingPath=directories.assets().resolve("log_configs").resolve(file.path()!=null?Path.of(file.path()).getFileName().toString():"client-"+file.sha1()+".xml");add(requests,file,loggingPath);}

            l.onStage("Baixando cliente e bibliotecas");
            executeAll(requests,l);
            if(indexPath!=null){
                AssetIndex index=assetParser.parse(Files.readString(indexPath,StandardCharsets.UTF_8));
                l.onStage("Baixando assets ("+index.objects().size()+")");
                List<DownloadRequest> assetRequests=new ArrayList<>(index.objects().size());
                for(AssetObject asset:index.objects()){
                    Path target=directories.assets().resolve("objects").resolve(asset.sha1().substring(0,2)).resolve(asset.sha1());
                    URI uri=URI.create("https://resources.download.minecraft.net/"+asset.sha1().substring(0,2)+"/"+asset.sha1());
                    assetRequests.add(new DownloadRequest(uri,target,asset.size(),new Checksum(ChecksumAlgorithm.SHA1,asset.sha1()),Duration.ofSeconds(45)));
                }
                executeAll(assetRequests,l);
                materializeLegacyAssets(instance, metadata, index);
            }
            instances.setInstallationState(instance.id(), InstanceInstallationState.INSTALLING);
            l.onStage("Extraindo bibliotecas nativas");
            Path instanceRoot=directories.instances().resolve(instance.id()).normalize();
            if(!instanceRoot.startsWith(directories.instances().toAbsolutePath().normalize())) throw new IOException("Instance path escaped root");
            Path nativesDir=instanceRoot.resolve("runtime/natives"); clearDirectory(nativesDir); Files.createDirectories(nativesDir);
            for(NativeArtifact nativeArtifact:natives) extractor.extract(nativeArtifact.archive(),nativesDir,SafeZipExtractor.Limits.natives(),nativeArtifact.excludes());
            instances.setInstallationState(instance.id(), InstanceInstallationState.READY);
            l.onStage("Minecraft pronto");
            return new MinecraftInstallation(metadata,versionJson,clientJar,indexPath,List.copyOf(classpath),loggingPath,nativesDir);
        } catch(IOException|InterruptedException|RuntimeException e){try{instances.setInstallationState(instance.id(),InstanceInstallationState.ERROR);}catch(IOException ignored){}throw e;}
    }

    public MinecraftInstallation resolveInstalled(MinecraftInstance instance) throws IOException {
        Path versionDir=directories.versions().resolve(instance.minecraftVersion()); Path json=versionDir.resolve(instance.minecraftVersion()+".json"); Path jar=versionDir.resolve(instance.minecraftVersion()+".jar");
        if(!Files.isRegularFile(json)||!Files.isRegularFile(jar)) throw new IOException("Minecraft is not installed for this instance");
        MinecraftVersionMetadata metadata=metadataParser.parse(Files.readString(json,StandardCharsets.UTF_8));
        List<Path> classpath=new ArrayList<>(); PlatformContext platform=PlatformContext.current();
        for(MinecraftLibrary library:metadata.libraries()) if(rules.allowed(library.rules(),platform,Map.of())) {DownloadInfo artifact=library.artifact()!=null?library.artifact():fallbackArtifact(library);if(artifact!=null)classpath.add(libraryPath(artifact.path()!=null?artifact.path():MavenCoordinate.parse(library.name()).path()));}
        Path index=metadata.assetIndex()==null?null:directories.assets().resolve("indexes").resolve(metadata.assetIndex().id()+".json");
        if(index!=null&&Files.isRegularFile(index)&&("legacy".equalsIgnoreCase(metadata.assets())||(metadata.assets()!=null&&metadata.assets().startsWith("pre-")))){
            materializeLegacyAssets(instance,metadata,assetParser.parse(Files.readString(index,StandardCharsets.UTF_8)));
        }
        Path logging=null;if(metadata.logging()!=null&&metadata.logging().file()!=null){DownloadInfo f=metadata.logging().file();logging=directories.assets().resolve("log_configs").resolve(f.path()!=null?Path.of(f.path()).getFileName().toString():"client-"+f.sha1()+".xml");}
        Path natives=directories.instances().resolve(instance.id()).resolve("runtime/natives");
        return new MinecraftInstallation(metadata,json,jar,index,List.copyOf(classpath),logging,natives);
    }

    private void executeAll(List<DownloadRequest> requests,MinecraftInstallListener listener) throws IOException,InterruptedException {
        Map<Path,DownloadRequest> unique=new LinkedHashMap<>();
        for(DownloadRequest request:requests){
            Path key=request.destination().toAbsolutePath().normalize();
            DownloadRequest previous=unique.putIfAbsent(key,request);
            if(previous!=null){
                boolean checksumConflict=previous.checksum()!=null&&request.checksum()!=null&&!previous.checksum().equals(request.checksum());
                boolean sizeConflict=previous.expectedSize()!=null&&request.expectedSize()!=null&&!previous.expectedSize().equals(request.expectedSize());
                if(checksumConflict||sizeConflict)throw new IOException("Conflicting Minecraft downloads target the same file: "+key.getFileName());
            }
        }
        List<CompletableFuture<?>> futures=new ArrayList<>();
        for(DownloadRequest request:unique.values()) futures.add(downloads.submit(request,new DownloadListener(){@Override public void onProgress(DownloadProgress p){listener.onFileProgress(request.destination().getFileName().toString(),p.downloadedBytes(),p.totalBytes());}}).completion());
        try{CompletableFuture.allOf(futures.toArray(CompletableFuture[]::new)).get();}catch(ExecutionException e){Throwable c=e.getCause();if(c instanceof IOException io)throw io;if(c instanceof RuntimeException r)throw r;throw new IOException(c);}
    }
    private void fetch(DownloadRequest request,MinecraftInstallListener l,String name)throws IOException,InterruptedException{l.onStage("Baixando "+name);downloads.downloadBlocking(request,null);}
    private void add(List<DownloadRequest> list,DownloadInfo info,Path path){if(info==null||info.uri()==null)return;Checksum checksum=info.sha1()==null?null:new Checksum(ChecksumAlgorithm.SHA1,info.sha1());list.add(new DownloadRequest(info.uri(),path,info.size(),checksum,Duration.ofSeconds(45)));}
    private Path libraryPath(String relative)throws IOException{Path root=directories.libraries().toAbsolutePath().normalize();Path target=root.resolve(relative).normalize();if(!target.startsWith(root))throw new IOException("Library path escaped root");return target;}
    private DownloadInfo fallbackArtifact(MinecraftLibrary lib){try{String path=MavenCoordinate.parse(lib.name()).path();URI base=lib.repository()==null?URI.create("https://libraries.minecraft.net/"):lib.repository();URI uri=URI.create(base.toString().replaceAll("/+$","")+"/"+path);return new DownloadInfo(path,null,null,uri);}catch(Exception e){return null;}}
    private String nativePathFromCoordinate(String coordinate,String classifier){MavenCoordinate base=MavenCoordinate.parse(coordinate);return new MavenCoordinate(base.group(),base.artifact(),base.version(),classifier,"jar").path();}
    private void materializeLegacyAssets(MinecraftInstance instance, MinecraftVersionMetadata metadata, AssetIndex index) throws IOException {
        boolean virtual = index.virtual() || "legacy".equalsIgnoreCase(metadata.assets()) || (metadata.assets() != null && metadata.assets().startsWith("pre-"));
        boolean resources = index.mapToResources();
        if (!virtual && !resources) return;

        Path virtualRoot = directories.assets().resolve("virtual").resolve(metadata.assets() == null || metadata.assets().isBlank() ? "legacy" : metadata.assets()).toAbsolutePath().normalize();
        Path resourcesRoot = directories.instances().resolve(instance.id()).resolve("game").resolve("resources").toAbsolutePath().normalize();
        if (virtual) Files.createDirectories(virtualRoot);
        if (resources) Files.createDirectories(resourcesRoot);

        for (AssetObject asset : index.objects()) {
            Path source = directories.assets().resolve("objects").resolve(asset.sha1().substring(0, 2)).resolve(asset.sha1()).toAbsolutePath().normalize();
            if (!Files.isRegularFile(source)) throw new IOException("Legacy asset is missing: " + asset.logicalName());
            if (virtual) materializeAsset(source, virtualRoot, asset.logicalName());
            if (resources) materializeAsset(source, resourcesRoot, asset.logicalName());
        }
    }

    private void materializeAsset(Path source, Path root, String logicalName) throws IOException {
        String safeName = logicalName.replace('\\', '/');
        if (safeName.startsWith("/") || safeName.contains("../") || safeName.equals("..")) {
            throw new IOException("Unsafe legacy asset path: " + logicalName);
        }
        Path target = root.resolve(safeName).normalize();
        if (!target.startsWith(root)) throw new IOException("Legacy asset escaped target: " + logicalName);
        Files.createDirectories(target.getParent());
        if (Files.isRegularFile(target) && Files.size(target) == Files.size(source)) return;
        Files.deleteIfExists(target);
        try {
            Files.createLink(target, source);
        } catch (IOException | UnsupportedOperationException linkFailure) {
            Files.copy(source, target, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        }
    }

    private void clearDirectory(Path directory)throws IOException{if(!Files.exists(directory))return;try(var stream=Files.walk(directory)){for(Path p:stream.sorted(java.util.Comparator.reverseOrder()).toList())Files.deleteIfExists(p);}}
    private record NativeArtifact(Path archive,Set<String> excludes){}
}
