package dev.sleep.process;

import dev.sleep.BuildInfo;
import dev.sleep.instances.model.MinecraftInstance;
import dev.sleep.java.JavaInstallation;
import dev.sleep.minecraft.argument.ConditionalArgument;
import dev.sleep.minecraft.install.MinecraftInstallation;
import dev.sleep.minecraft.metadata.MinecraftVersionMetadata;
import dev.sleep.minecraft.rule.PlatformContext;
import dev.sleep.minecraft.rule.RuleEvaluator;

import java.io.File;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

public final class MinecraftCommandBuilder {
    private final RuleEvaluator rules=new RuleEvaluator();private final PlaceholderResolver placeholders=new PlaceholderResolver();private final LegacyArgumentTokenizer legacy=new LegacyArgumentTokenizer();
    public List<String> build(MinecraftInstance instance,MinecraftInstallation installation,JavaInstallation javaInstallation,LaunchIdentity identity,Path gameDirectory){
        MinecraftVersionMetadata meta=installation.metadata();String classpath=java.util.stream.Stream.concat(installation.classpath().stream(),java.util.stream.Stream.of(installation.clientJar())).map(p->p.toAbsolutePath().normalize().toString()).collect(Collectors.joining(File.pathSeparator));
        Map<String,String> vars=new HashMap<>();String uuid=identity.uuid().replace("-","");if(!uuid.matches("[0-9a-fA-F]{32}"))throw new IllegalArgumentException("Invalid Minecraft profile UUID");vars.put("auth_player_name",identity.username());vars.put("auth_uuid",uuid);vars.put("auth_access_token",identity.accessToken());vars.put("auth_session","token:"+identity.accessToken()+":"+uuid);vars.put("user_type",identity.userType());vars.put("user_properties","{}");vars.put("version_name",meta.id());vars.put("version_type",meta.type());vars.put("game_directory",gameDirectory.toString());Path assetsRoot=installation.assetIndex()==null?gameDirectory:installation.assetIndex().getParent().getParent();vars.put("assets_root",assetsRoot.toString());vars.put("assets_index_name",meta.assetIndex()==null?meta.assets():meta.assetIndex().id());String assetSet=meta.assets()==null||meta.assets().isBlank()?"legacy":meta.assets();boolean legacyAssets="legacy".equalsIgnoreCase(assetSet)||assetSet.startsWith("pre-");vars.put("game_assets",legacyAssets?assetsRoot.resolve("virtual").resolve(assetSet).toString():assetsRoot.toString());vars.put("natives_directory",installation.nativesDirectory().toString());vars.put("launcher_name","SleepLauncher");vars.put("launcher_version",BuildInfo.VERSION);vars.put("classpath",classpath);vars.put("classpath_separator",File.pathSeparator);vars.put("auth_xuid",identity.xuid()==null?"":identity.xuid());vars.put("clientid",identity.clientId()==null?"":identity.clientId());
        PlatformContext platform=PlatformContext.current();Map<String,Boolean> features=Map.of("has_custom_resolution",false,"is_demo_user",false,"has_quick_plays_support",false);
        List<String> command=new ArrayList<>();command.add(javaInstallation.executable().toString());command.add("-Xms"+instance.minimumMemoryMb()+"M");command.add("-Xmx"+instance.maximumMemoryMb()+"M");
        if(!meta.jvmArguments().isEmpty()){for(ConditionalArgument arg:meta.jvmArguments())if(rules.allowed(arg.rules(),platform,features))for(String value:arg.values())command.add(placeholders.resolve(value,vars));}else{command.add("-Djava.library.path="+installation.nativesDirectory());command.add("-cp");command.add(classpath);}
        if(meta.logging()!=null&&meta.logging().argument()!=null&&installation.loggingConfig()!=null)command.add(meta.logging().argument().replace("${path}",installation.loggingConfig().toString()));
        for(String custom:instance.jvmArguments()) {
            if(custom==null||custom.isBlank()) continue;
            String trimmed=custom.trim();
            if(trimmed.equals("-cp")||trimmed.equals("-classpath")||trimmed.equals("--class-path")||trimmed.startsWith("-Djava.library.path="))
                throw new IllegalArgumentException("Custom JVM arguments cannot override classpath or native path");
            command.add(trimmed);
        }
        command.add(meta.mainClass());
        if(!meta.gameArguments().isEmpty()){for(ConditionalArgument arg:meta.gameArguments())if(rules.allowed(arg.rules(),platform,features))for(String value:arg.values())command.add(placeholders.resolve(value,vars));}
        else if(meta.legacyMinecraftArguments()!=null){for(String value:legacy.tokenize(meta.legacyMinecraftArguments()))command.add(placeholders.resolve(value,vars));}
        for(String custom:instance.gameArguments()) if(custom!=null&&!custom.isBlank()) command.add(custom.trim());
        return List.copyOf(command);
    }
}
