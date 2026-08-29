package dev.sleep.loaders;

import dev.sleep.BuildInfo;
import com.fasterxml.jackson.databind.JsonNode;
import dev.sleep.storage.JsonSupport;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

public final class QuiltMetaClient {
    private static final String BASE="https://meta.quiltmc.org/v3/";private final HttpClient http=HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(15)).followRedirects(HttpClient.Redirect.NEVER).build();
    public List<LoaderVersion> versions(String minecraft)throws IOException,InterruptedException{JsonNode root=JsonSupport.mapper().readTree(get(URI.create(BASE+"versions/loader/"+minecraft)));List<LoaderVersion> result=new ArrayList<>();for(JsonNode item:root){JsonNode l=item.path("loader");String version=l.path("version").asText(null);if(version!=null)result.add(new LoaderVersion(version,true));}return List.copyOf(result);}
    public String profile(String minecraft,String loader)throws IOException,InterruptedException{return get(URI.create(BASE+"versions/loader/"+minecraft+"/"+loader+"/profile/json"));}
    private String get(URI uri)throws IOException,InterruptedException{HttpResponse<String> r=http.send(HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(25)).header("User-Agent","SleepLauncher/" + BuildInfo.VERSION).GET().build(),HttpResponse.BodyHandlers.ofString());if(r.statusCode()!=200)throw new IOException("Quilt Meta HTTP "+r.statusCode());return r.body();}
}
