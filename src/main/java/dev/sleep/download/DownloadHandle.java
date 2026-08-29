package dev.sleep.download;

import java.util.UUID;
import java.util.concurrent.CompletableFuture;

public final class DownloadHandle {
    private final UUID id = UUID.randomUUID();
    private final DownloadControl control;
    private final CompletableFuture<DownloadResult> completion;

    DownloadHandle(DownloadControl control, CompletableFuture<DownloadResult> completion) {
        this.control = control;
        this.completion = completion;
    }

    public UUID id() { return id; }
    public CompletableFuture<DownloadResult> completion() { return completion; }
    public void cancel() { control.cancel(); }
}
