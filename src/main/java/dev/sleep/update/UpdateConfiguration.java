package dev.sleep.update;

import java.net.URI;

public record UpdateConfiguration(boolean enabled, URI manifestUri, URI signatureUri) {
    static final String RELEASES = "https://github.com/Neu7rose/SleepLauncher/releases/";
    static final String KEY = "/update-public-key.txt";

    public static UpdateConfiguration disabled() {
        return new UpdateConfiguration(false, null, null);
    }

    public static UpdateConfiguration stable() {
        if (UpdateConfiguration.class.getResource(KEY) == null) return disabled();
        String base = RELEASES + "latest/download/update.json";
        return new UpdateConfiguration(true, URI.create(base), URI.create(base + ".sig"));
    }
}
