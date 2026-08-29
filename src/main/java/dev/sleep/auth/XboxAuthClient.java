package dev.sleep.auth;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import dev.sleep.storage.JsonSupport;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;

public final class XboxAuthClient {
    private static final URI USER=URI.create("https://user.auth.xboxlive.com/user/authenticate");
    private static final URI XSTS=URI.create("https://xsts.auth.xboxlive.com/xsts/authorize");
    private final HttpClient http=HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(15)).followRedirects(HttpClient.Redirect.NEVER).build();
    private final ObjectMapper mapper=JsonSupport.mapper();
    public XboxUserToken userToken(String microsoftAccess)throws IOException,InterruptedException{
        ObjectNode props=mapper.createObjectNode();props.put("AuthMethod","RPS");props.put("SiteName","user.auth.xboxlive.com");props.put("RpsTicket","d="+microsoftAccess);ObjectNode root=mapper.createObjectNode();root.set("Properties",props);root.put("RelyingParty","http://auth.xboxlive.com");root.put("TokenType","JWT");JsonNode response=post(USER,root);return new XboxUserToken(required(response,"Token"),claim(response,"uhs"),claim(response,"xid"),parseExpiry(response));
    }
    public XstsToken xsts(XboxUserToken user)throws IOException,InterruptedException{
        ObjectNode props=mapper.createObjectNode();props.put("SandboxId","RETAIL");ArrayNode tokens=mapper.createArrayNode();tokens.add(user.token());props.set("UserTokens",tokens);ObjectNode root=mapper.createObjectNode();root.set("Properties",props);root.put("RelyingParty","rp://api.minecraftservices.com/");root.put("TokenType","JWT");
        HttpResponse<String> raw=postRaw(XSTS,root);JsonNode response=mapper.readTree(raw.body());if(raw.statusCode()!=200){long xerr=response.path("XErr").asLong(0);throw new IOException(xstsMessage(xerr));}return new XstsToken(required(response,"Token"),claim(response,"uhs"),claim(response,"xid"),parseExpiry(response));
    }
    private JsonNode post(URI uri,JsonNode body)throws IOException,InterruptedException{HttpResponse<String> raw=postRaw(uri,body);if(raw.statusCode()!=200)throw new IOException("Xbox authentication HTTP "+raw.statusCode());return mapper.readTree(raw.body());}
    private HttpResponse<String> postRaw(URI uri,JsonNode body)throws IOException,InterruptedException{HttpRequest req=HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(30)).header("Content-Type","application/json").header("Accept","application/json").header("x-xbl-contract-version","1").POST(HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(body))).build();return http.send(req,HttpResponse.BodyHandlers.ofString());}
    private String claim(JsonNode root,String field){return root.path("DisplayClaims").path("xui").path(0).path(field).asText(null);}
    private String required(JsonNode node,String field)throws IOException{String value=node.path(field).asText(null);if(value==null||value.isBlank())throw new IOException("Xbox response missing "+field);return value;}
    private Instant parseExpiry(JsonNode root){try{return Instant.parse(root.path("NotAfter").asText());}catch(Exception e){return Instant.now().plusSeconds(3600);}}
    private String xstsMessage(long xerr){return switch((int)xerr){default->"Xbox/XSTS authentication failed (XErr "+xerr+")";};}
}
