package dev.sleep.download;

public interface DownloadListener {
    default void onState(DownloadState state) {}
    default void onProgress(DownloadProgress progress) {}
}
