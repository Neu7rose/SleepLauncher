package dev.sleep.download;

import java.util.Locale;
import java.util.Objects;

public record Checksum(ChecksumAlgorithm algorithm, String value) {
    public Checksum {
        Objects.requireNonNull(algorithm);
        Objects.requireNonNull(value);
        value = value.trim().toLowerCase(Locale.ROOT);
        if (value.length() != algorithm.hexLength() || !value.matches("[0-9a-f]+")) {
            throw new IllegalArgumentException("Invalid checksum");
        }
    }
}
