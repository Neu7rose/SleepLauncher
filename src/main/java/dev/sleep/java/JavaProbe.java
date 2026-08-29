package dev.sleep.java;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;

public final class JavaProbe {
    public JavaInstallation probe(Path executable, boolean managed) throws IOException {
        Path target = executable.toAbsolutePath().normalize();
        if (!Files.isRegularFile(target)) throw new IOException("Java executable not found: " + target);
        Process process = new ProcessBuilder(target.toString(), "-XshowSettings:properties", "-version")
                .redirectErrorStream(true).start();
        var outputTask = new java.util.concurrent.FutureTask<byte[]>(() -> process.getInputStream().readAllBytes());
        Thread.ofVirtual().name("sleep-java-probe").start(outputTask);
        byte[] output;
        try {
            if (!process.waitFor(Duration.ofSeconds(8).toMillis(), TimeUnit.MILLISECONDS)) {
                process.destroyForcibly(); throw new IOException("Java probe timed out");
            }
            output = outputTask.get(2, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt(); process.destroyForcibly(); throw new IOException("Java probe interrupted", e);
        } catch (java.util.concurrent.ExecutionException | java.util.concurrent.TimeoutException e) {
            process.destroyForcibly(); throw new IOException("Unable to read Java probe output", e);
        }
        if (process.exitValue() != 0) throw new IOException("Java probe failed with exit code " + process.exitValue());
        Map<String,String> props = parse(new String(output, StandardCharsets.UTF_8));
        String version = require(props, "java.version");
        Path home = Path.of(require(props, "java.home"));
        return new JavaInstallation(target, home, JavaVersionParser.major(version), version,
                props.getOrDefault("java.vendor", "Unknown"), JavaArchitecture.parse(props.get("os.arch")), managed);
    }

    private Map<String,String> parse(String output) {
        Map<String,String> result = new HashMap<>();
        for (String line : output.lines().toList()) {
            String text = line.trim(); int index = text.indexOf('=');
            if (index > 0) result.put(text.substring(0,index).trim(), text.substring(index+1).trim());
        }
        return result;
    }
    private String require(Map<String,String> map, String key) throws IOException {
        String value = map.get(key); if (value == null || value.isBlank()) throw new IOException("Java property missing: " + key); return value;
    }
}
