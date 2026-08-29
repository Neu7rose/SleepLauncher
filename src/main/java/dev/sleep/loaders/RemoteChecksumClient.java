package dev.sleep.loaders;

import dev.sleep.BuildInfo;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

public final class RemoteChecksumClient {
    private final HttpClient http=HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(15)).followRedirects(HttpClient.Redirect.NEVER).build();
    public String read(URI uri,int expectedLength)throws IOException,InterruptedException{HttpResponse<String> r=http.send(HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(20)).header("User-Agent","SleepLauncher/" + BuildInfo.VERSION).GET().build(),HttpResponse.BodyHandlers.ofString());if(r.statusCode()!=200)throw new IOException("Checksum HTTP "+r.statusCode());String value=r.body().trim().split("\\s+")[0].toLowerCase();if(!value.matches("[0-9a-f]{"+expectedLength+"}"))throw new IOException("Invalid remote checksum");return value;}
}
