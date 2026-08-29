package dev.sleep.auth;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import dev.sleep.network.FormEncoder;
import dev.sleep.storage.JsonSupport;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Clock;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;

public final class MicrosoftOAuthClient {
    public static final String DEFAULT_CLIENT_ID="2889331f-62b8-4fbc-8942-a7bfe02c4e9c";
    public static final String SCOPE="XboxLive.SignIn XboxLive.offline_access";
    private static final URI AUTHORIZE=URI.create("https://login.microsoftonline.com/consumers/oauth2/v2.0/authorize");
    private static final URI TOKEN=URI.create("https://login.microsoftonline.com/consumers/oauth2/v2.0/token");
    private final HttpClient http=HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(15)).followRedirects(HttpClient.Redirect.NEVER).build();
    private final ObjectMapper mapper=JsonSupport.mapper(); private final Clock clock=Clock.systemUTC();
    private final String clientId;

    public MicrosoftOAuthClient(){
        String configured=System.getProperty("sleep.microsoft.clientId");
        if(configured==null||configured.isBlank()) configured=System.getenv("SLEEP_MICROSOFT_CLIENT_ID");
        this.clientId=(configured==null||configured.isBlank()?DEFAULT_CLIENT_ID:configured.trim());
    }

    public String clientId(){return clientId;}

    public URI authorizationUri(URI redirect,String state,PkcePair pkce){
        Map<String,String> q=new LinkedHashMap<>();q.put("client_id",clientId);q.put("response_type","code");q.put("redirect_uri",redirect.toString());q.put("response_mode","query");q.put("scope",SCOPE);q.put("state",state);q.put("code_challenge",pkce.challenge());q.put("code_challenge_method","S256");q.put("prompt","select_account");
        return URI.create(AUTHORIZE+"?"+FormEncoder.encode(q));
    }
    public MicrosoftTokenSet exchange(String code,String verifier,URI redirect)throws IOException,InterruptedException{
        Map<String,String> form=new LinkedHashMap<>();form.put("client_id",clientId);form.put("code",code);form.put("redirect_uri",redirect.toString());form.put("grant_type","authorization_code");form.put("code_verifier",verifier);form.put("scope",SCOPE);return token(form);
    }
    public MicrosoftTokenSet refresh(String refreshToken)throws IOException,InterruptedException{
        Map<String,String> form=new LinkedHashMap<>();form.put("client_id",clientId);form.put("refresh_token",refreshToken);form.put("grant_type","refresh_token");form.put("scope",SCOPE);return token(form);
    }
    private MicrosoftTokenSet token(Map<String,String> form)throws IOException,InterruptedException{
        HttpRequest req=HttpRequest.newBuilder(TOKEN).timeout(Duration.ofSeconds(30)).header("Content-Type","application/x-www-form-urlencoded").POST(HttpRequest.BodyPublishers.ofString(FormEncoder.encode(form))).build();
        HttpResponse<String> res=http.send(req,HttpResponse.BodyHandlers.ofString());JsonNode root=mapper.readTree(res.body());if(res.statusCode()!=200)throw new IOException("Microsoft OAuth failed: "+root.path("error").asText("HTTP "+res.statusCode()));
        String access=required(root,"access_token");String refresh=root.path("refresh_token").asText(form.get("refresh_token"));long seconds=root.path("expires_in").asLong(3600);return new MicrosoftTokenSet(access,refresh,clock.instant().plusSeconds(seconds));
    }
    private String required(JsonNode node,String field)throws IOException{String value=node.path(field).asText(null);if(value==null||value.isBlank())throw new IOException("Microsoft response missing "+field);return value;}
}
