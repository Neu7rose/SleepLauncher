package dev.sleep.download;

import dev.sleep.BuildInfo;
import dev.sleep.storage.AtomicFiles;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Duration;
import java.util.Optional;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;

public final class DownloadManager implements AutoCloseable {
    private static final int BUFFER = 64 * 1024;
    private static final int MAX_ATTEMPTS = 3;
    private static final int MAX_REDIRECTS = 5;

    private final HttpClient http;
    private final ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();
    private final Semaphore concurrency;
    private final ChecksumVerifier verifier = new ChecksumVerifier();

    public DownloadManager(int maxConcurrent) {
        if (maxConcurrent < 1) throw new IllegalArgumentException("maxConcurrent");
        concurrency = new Semaphore(maxConcurrent, true);
        http = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(15))
                .followRedirects(HttpClient.Redirect.NEVER)
                .build();
    }

    public DownloadHandle submit(DownloadRequest request, DownloadListener listener) {
        DownloadListener safeListener = listener == null ? new DownloadListener() { } : listener;
        DownloadControl control = new DownloadControl();
        CompletableFuture<DownloadResult> future = CompletableFuture.supplyAsync(() -> {
            boolean acquired = false;
            control.attachThread();
            try {
                safeState(safeListener, DownloadState.QUEUED);
                concurrency.acquire();
                acquired = true;
                control.checkCancelled();
                return downloadWithRetries(request, safeListener, control);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                control.checkCancelled();
                throw new CancellationException("Download interrupted");
            } catch (IOException e) {
                throw new java.util.concurrent.CompletionException(e);
            } finally {
                control.detachThread();
                if (acquired) concurrency.release();
            }
        }, executor);
        return new DownloadHandle(control, future);
    }

    public DownloadResult downloadBlocking(DownloadRequest request, DownloadListener listener) throws IOException, InterruptedException {
        try {
            return submit(request, listener).completion().get();
        } catch (ExecutionException e) {
            Throwable cause = e.getCause();
            if (cause instanceof java.util.concurrent.CompletionException ce && ce.getCause() != null) cause = ce.getCause();
            if (cause instanceof IOException io) throw io;
            if (cause instanceof CancellationException cancellation) throw cancellation;
            if (cause instanceof RuntimeException runtime) throw runtime;
            throw new IOException(cause);
        }
    }

    private DownloadResult downloadWithRetries(DownloadRequest request, DownloadListener listener, DownloadControl control)
            throws IOException, InterruptedException {
        IOException failure = null;
        for (int attempt = 1; attempt <= MAX_ATTEMPTS; attempt++) {
            control.checkCancelled();
            try {
                return attempt(request, listener, control, 0, true);
            } catch (CancellationException e) {
                safeState(listener, DownloadState.CANCELLED);
                throw e;
            } catch (IOException e) {
                failure = e;
                if (attempt == MAX_ATTEMPTS || !isRetryable(e)) break;
                TimeUnit.MILLISECONDS.sleep(500L * attempt * attempt);
            }
        }
        safeState(listener, DownloadState.FAILED);
        throw failure == null ? new IOException("Download failed") : failure;
    }

    private DownloadResult attempt(DownloadRequest request, DownloadListener listener, DownloadControl control, int redirects, boolean allowResume)
            throws IOException, InterruptedException {
        control.checkCancelled();
        if (redirects > MAX_REDIRECTS) throw new IOException("Too many HTTP redirects");

        Path destination = request.destination().toAbsolutePath().normalize();
        if (destination.getParent() == null) throw new IOException("Download destination has no parent");
        Files.createDirectories(destination.getParent());

        if (Files.isRegularFile(destination)) {
            if (request.checksum() != null) {
                safeState(listener, DownloadState.VERIFYING);
                if (verifier.verify(destination, request.checksum())) {
                    if (request.expectedSize() == null || Files.size(destination) == request.expectedSize()) {
                        return new DownloadResult(destination, Files.size(destination), true);
                    }
                }
                Files.delete(destination);
            } else if (request.expectedSize() != null && Files.size(destination) == request.expectedSize()) {
                return new DownloadResult(destination, Files.size(destination), true);
            }
        }

        Path part = destination.resolveSibling(destination.getFileName() + ".part");
        long existing = allowResume && Files.isRegularFile(part) ? Files.size(part) : 0;
        if (request.expectedSize() != null && existing > request.expectedSize()) {
            Files.delete(part);
            existing = 0;
        }

        safeState(listener, DownloadState.CONNECTING);
        HttpRequest.Builder builder = HttpRequest.newBuilder(request.uri())
                .timeout(request.timeout())
                .header("User-Agent", "SleepLauncher/" + BuildInfo.VERSION)
                .GET();
        if (existing > 0) builder.header("Range", "bytes=" + existing + "-");

        HttpResponse<InputStream> response = http.send(builder.build(), HttpResponse.BodyHandlers.ofInputStream());
        int status = response.statusCode();

        if (isRedirect(status)) {
            try { response.body().close(); } catch (IOException ignored) { }
            URI next = resolveRedirect(request.uri(), response.headers().firstValue("Location"));
            DownloadRequest redirected = new DownloadRequest(next, destination, request.expectedSize(), request.checksum(), request.timeout());
            return attempt(redirected, listener, control, redirects + 1, allowResume);
        }

        if (status == 416 && existing > 0) {
            try { response.body().close(); } catch (IOException ignored) { }

            // A previous run may have downloaded the complete file but failed before the
            // atomic rename. In that case, verify the .part and promote it instead of
            // throwing away a valid download.
            if (partialIsComplete(request, part)) {
                safeState(listener, DownloadState.VERIFYING);
                AtomicFiles.force(part);
                AtomicFiles.replace(part, destination);
                safeState(listener, DownloadState.COMPLETED);
                return new DownloadResult(destination, Files.size(destination), true);
            }

            // Range is not satisfiable: discard only the partial cache and retry this
            // request once from byte zero. This avoids a permanent 416 loop.
            Files.deleteIfExists(part);
            return attempt(request, listener, control, redirects, false);
        }

        if (status < 200 || status >= 300) {
            try { response.body().close(); } catch (IOException ignored) { }
            throw new HttpDownloadException(status, request.uri());
        }

        boolean append = existing > 0 && status == 206;
        if (existing > 0 && status == 200) existing = 0;
        if (append) validateContentRange(response, existing);

        long contentLength = response.headers().firstValueAsLong("Content-Length").orElse(-1);
        long total = request.expectedSize() != null
                ? request.expectedSize()
                : contentLength < 0 ? -1 : contentLength + (append ? existing : 0);

        safeState(listener, DownloadState.DOWNLOADING);
        long downloaded = existing;
        long started = System.nanoTime();
        StandardOpenOption[] options = append
                ? new StandardOpenOption[]{StandardOpenOption.CREATE, StandardOpenOption.WRITE, StandardOpenOption.APPEND}
                : new StandardOpenOption[]{StandardOpenOption.CREATE, StandardOpenOption.WRITE, StandardOpenOption.TRUNCATE_EXISTING};

        InputStream raw = response.body();
        BufferedInputStream input = new BufferedInputStream(raw);
        control.attachResource(input);
        try (input; OutputStream output = new BufferedOutputStream(Files.newOutputStream(part, options))) {
            byte[] buffer = new byte[BUFFER];
            int read;
            while ((read = input.read(buffer)) != -1) {
                control.checkCancelled();
                output.write(buffer, 0, read);
                downloaded += read;
                if (total > 0 && downloaded > total) throw new IOException("Server sent more data than expected");
                long elapsed = System.nanoTime() - started;
                double speed = elapsed <= 0 ? 0 : (downloaded - existing) / (elapsed / 1_000_000_000.0);
                Duration eta = total > 0 && speed > 0 && downloaded < total
                        ? Duration.ofSeconds((long) Math.ceil((total - downloaded) / speed)) : null;
                safeProgress(listener, new DownloadProgress(downloaded, total > 0 ? total : null, speed, eta));
            }
        } catch (IOException e) {
            control.checkCancelled();
            throw e;
        } finally {
            control.detachResource(input);
        }

        if (request.expectedSize() != null && Files.size(part) != request.expectedSize()) {
            Files.deleteIfExists(part);
            throw new IOException("Downloaded size mismatch");
        }
        if (request.checksum() != null) {
            safeState(listener, DownloadState.VERIFYING);
            if (!verifier.verify(part, request.checksum())) {
                Files.deleteIfExists(part);
                throw new IOException("Checksum mismatch");
            }
        }

        AtomicFiles.force(part);
        AtomicFiles.replace(part, destination);
        safeState(listener, DownloadState.COMPLETED);
        return new DownloadResult(destination, Files.size(destination), false);
    }

    private boolean partialIsComplete(DownloadRequest request, Path part) throws IOException {
        if (!Files.isRegularFile(part)) return false;
        if (request.expectedSize() != null && Files.size(part) != request.expectedSize()) return false;
        return request.checksum() == null || verifier.verify(part, request.checksum());
    }

    private boolean isRetryable(IOException exception) {
        if (exception instanceof HttpDownloadException httpException) {
            int status = httpException.status();
            return status == 408 || status == 429 || status == 500 || status == 502 || status == 503 || status == 504;
        }
        return true;
    }

    private boolean isRedirect(int status) {
        return status == 301 || status == 302 || status == 303 || status == 307 || status == 308;
    }

    private URI resolveRedirect(URI previous, Optional<String> location) throws IOException {
        if (location.isEmpty()) throw new IOException("Redirect without Location");
        URI next = previous.resolve(location.get());
        if (!"https".equalsIgnoreCase(next.getScheme()) || next.getUserInfo() != null || next.getHost() == null) {
            throw new IOException("Unsafe redirect");
        }
        return next;
    }

    private void validateContentRange(HttpResponse<?> response, long expectedStart) throws IOException {
        String range = response.headers().firstValue("Content-Range")
                .orElseThrow(() -> new IOException("206 without Content-Range"));
        if (!range.startsWith("bytes " + expectedStart + "-")) {
            throw new IOException("Unexpected Content-Range: " + range);
        }
    }

    private void safeState(DownloadListener listener, DownloadState state) {
        try { listener.onState(state); } catch (RuntimeException ignored) { }
    }

    private void safeProgress(DownloadListener listener, DownloadProgress progress) {
        try { listener.onProgress(progress); } catch (RuntimeException ignored) { }
    }

    @Override
    public void close() {
        executor.shutdownNow();
    }

    private static final class HttpDownloadException extends IOException {
        private final int status;

        HttpDownloadException(int status, URI uri) {
            super("HTTP " + status + " for " + uri);
            this.status = status;
        }

        int status() { return status; }
    }
}
