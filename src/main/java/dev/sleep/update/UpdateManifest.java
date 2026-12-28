package dev.sleep.update;

import java.net.URI;
import java.time.Instant;

public record UpdateManifest(int schemaVersion,String channel,String version,String minimumLauncherVersion,Instant publishedAt,String changelog,PackageInfo packageInfo){public record PackageInfo(URI url,long size,String sha256){}}
