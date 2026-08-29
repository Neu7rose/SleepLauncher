package dev.sleep.minecraft.install;

public interface MinecraftInstallListener {
    default void onStage(String stage) {}
    default void onFileProgress(String name, long downloaded, Long total) {}
}
