package dev.sleep.download;

import java.io.Closeable;
import java.io.IOException;
import java.util.concurrent.CancellationException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

final class DownloadControl {
    private final AtomicBoolean cancelled = new AtomicBoolean();
    private final AtomicReference<Thread> thread = new AtomicReference<>();
    private final AtomicReference<Closeable> activeResource = new AtomicReference<>();

    void attachThread() { thread.set(Thread.currentThread()); }
    void detachThread() { thread.compareAndSet(Thread.currentThread(), null); }

    void attachResource(Closeable resource) {
        activeResource.set(resource);
        if (cancelled.get()) closeResource();
    }

    void detachResource(Closeable resource) { activeResource.compareAndSet(resource, null); }

    void cancel() {
        if (!cancelled.compareAndSet(false, true)) return;
        closeResource();
        Thread running = thread.get();
        if (running != null) running.interrupt();
    }

    void checkCancelled() {
        if (cancelled.get()) throw new CancellationException("Download cancelled");
    }

    private void closeResource() {
        Closeable resource = activeResource.get();
        if (resource == null) return;
        try { resource.close(); } catch (IOException ignored) { }
    }
}
