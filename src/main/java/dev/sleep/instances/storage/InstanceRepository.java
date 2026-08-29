package dev.sleep.instances.storage;

import dev.sleep.instances.model.MinecraftInstance;

import java.io.IOException;
import java.util.List;
import java.util.Optional;

public interface InstanceRepository {
    List<MinecraftInstance> findAll() throws IOException;
    Optional<MinecraftInstance> findById(String id) throws IOException;
    void save(MinecraftInstance instance) throws IOException;
    void delete(String id) throws IOException;
}
