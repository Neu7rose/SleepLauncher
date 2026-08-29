package dev.sleep.update;

import java.net.URI;

public record UpdateConfiguration(boolean enabled, URI manifestUri, URI signatureUri) {
    public static UpdateConfiguration disabled(){return new UpdateConfiguration(false,null,null);}
}
