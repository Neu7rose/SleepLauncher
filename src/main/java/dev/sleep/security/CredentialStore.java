package dev.sleep.security;

import java.io.IOException;
import java.util.Optional;

public interface CredentialStore {
    void store(String id, byte[] data) throws IOException;
    Optional<byte[]> load(String id) throws IOException;
    void remove(String id) throws IOException;
}
