package dev.sleep.settings;

import java.io.IOException;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

public final class SettingsService {
    private final SettingsRepository repository;
    private final CopyOnWriteArrayList<Consumer<LauncherSettings>> listeners = new CopyOnWriteArrayList<>();
    private volatile LauncherSettings current;

    public SettingsService(SettingsRepository repository) throws IOException {
        this.repository = Objects.requireNonNull(repository);
        this.current = repository.load();
    }

    public LauncherSettings current() { return current; }

    public void selectInstance(String id) throws IOException { update(current.withSelectedInstance(id)); }
    public void selectAccount(String id) throws IOException { update(current.withSelectedAccount(id)); }

    public void update(LauncherSettings settings) throws IOException {
        synchronized (this) {
            repository.save(settings);
            current = settings;
        }
        listeners.forEach(listener -> listener.accept(settings));
    }

    public void addListener(Consumer<LauncherSettings> listener) { listeners.add(listener); }
    public void removeListener(Consumer<LauncherSettings> listener) { listeners.remove(listener); }
}
