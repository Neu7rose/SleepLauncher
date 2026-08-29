package dev.sleep.java;

import dev.sleep.download.Checksum;
import java.net.URI;

public record ManagedJavaPackage(int majorVersion, JavaArchitecture architecture, String fileName, URI uri, Long size, Checksum checksum) {}
