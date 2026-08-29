package dev.sleep.security;

import java.io.IOException;
import java.util.Arrays;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

public final class InMemoryCredentialStore implements CredentialStore {
    private final Map<String, byte[]> values = new ConcurrentHashMap<>();

    @Override
    public void store(String id, byte[] data) {
        byte[] previous = values.put(id, Arrays.copyOf(data, data.length));
        if (previous != null) Arrays.fill(previous, (byte) 0);
    }

    @Override
    public Optional<byte[]> load(String id) {
        byte[] value = values.get(id);
        return value == null ? Optional.empty() : Optional.of(Arrays.copyOf(value, value.length));
    }

    @Override
    public void remove(String id) {
        byte[] value = values.remove(id);
        if (value != null) Arrays.fill(value, (byte) 0);
    }
}
