package dev.sleep.auth;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

public final class LoopbackCallbackServer implements AutoCloseable {
    public static final String PATH = "/";
    private final String expectedState;
    private final HttpServer server;
    private final ExecutorService callbackExecutor = Executors.newVirtualThreadPerTaskExecutor();
    private final ScheduledExecutorService timeoutExecutor = Executors.newSingleThreadScheduledExecutor(Thread.ofPlatform().daemon(true).factory());
    private final CompletableFuture<OAuthCallbackResult> completion = new CompletableFuture<>();

    public LoopbackCallbackServer(String expectedState, Duration timeout) throws IOException {
        this.expectedState=expectedState;
        server=HttpServer.create(new InetSocketAddress("localhost",0),0);
        server.createContext(PATH,this::handle);server.setExecutor(callbackExecutor);
        timeoutExecutor.schedule(() -> { if(completion.complete(new OAuthCallbackResult.Timeout())) close(); }, timeout.toMillis(), TimeUnit.MILLISECONDS);
    }
    public void start(){server.start();}
    public URI redirectUri(){return URI.create("http://localhost:"+server.getAddress().getPort()+PATH);}
    public CompletableFuture<OAuthCallbackResult> completion(){return completion;}
    private void handle(HttpExchange exchange)throws IOException{
        if(!"GET".equalsIgnoreCase(exchange.getRequestMethod())){respond(exchange,405,"Método não permitido.");return;}
        if(exchange.getRemoteAddress().getAddress()!=null&&!exchange.getRemoteAddress().getAddress().isLoopbackAddress()){respond(exchange,403,"Requisição recusada.");return;}
        Map<String,String> query=parse(exchange.getRequestURI().getRawQuery());String state=query.get("state");
        if(state==null||!MessageDigest.isEqual(expectedState.getBytes(StandardCharsets.UTF_8),state.getBytes(StandardCharsets.UTF_8))){respond(exchange,400,"Não foi possível validar o login.");return;}
        if(query.containsKey("error")){completion.complete(new OAuthCallbackResult.Error(query.get("error"),query.get("error_description")));respond(exchange,200,"Login cancelado. Você pode fechar esta janela.");close();return;}
        String code=query.get("code");if(code==null||code.isBlank()){respond(exchange,400,"Código de login ausente.");return;}
        if(completion.complete(new OAuthCallbackResult.Success(code))){respond(exchange,200,"Login concluído. Você pode voltar ao Sleep Launcher.");close();}
    }
    private Map<String,String> parse(String raw){Map<String,String> result=new HashMap<>();if(raw==null)return result;for(String pair:raw.split("&")){int i=pair.indexOf('=');String k=i<0?pair:pair.substring(0,i);String v=i<0?"":pair.substring(i+1);result.put(URLDecoder.decode(k,StandardCharsets.UTF_8),URLDecoder.decode(v,StandardCharsets.UTF_8));}return result;}
    private void respond(HttpExchange exchange,int status,String text)throws IOException{byte[] body=text.getBytes(StandardCharsets.UTF_8);exchange.getResponseHeaders().set("Content-Type","text/plain; charset=utf-8");exchange.sendResponseHeaders(status,body.length);try(var out=exchange.getResponseBody()){out.write(body);}}
    @Override public void close(){server.stop(0);callbackExecutor.shutdownNow();timeoutExecutor.shutdownNow();}
}
