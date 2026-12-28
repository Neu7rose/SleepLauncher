package dev.sleep.auth;

import dev.sleep.security.CredentialStore;
import dev.sleep.storage.SleepDirectories;
import java.awt.Desktop;
import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class AuthenticationService {
    private final MicrosoftOAuthClient microsoft=new MicrosoftOAuthClient();private final XboxAuthClient xbox=new XboxAuthClient();private final MinecraftServicesClient minecraft=new MinecraftServicesClient();private final PkceGenerator pkce=new PkceGenerator();private final OAuthStateGenerator state=new OAuthStateGenerator();private final AccountRepository accounts;private final CredentialStore credentials;private final ConcurrentHashMap<String,AccountSession> sessionCache=new ConcurrentHashMap<>();
    public AuthenticationService(SleepDirectories dirs,CredentialStore credentials){this.accounts=new AccountRepository(dirs.config());this.credentials=credentials;}
    public List<Account> accounts()throws IOException{return accounts.load();}
    public String microsoftClientId(){return microsoft.clientId();}
    public AccountSession login()throws IOException,InterruptedException{
        PkcePair pair=pkce.generate();String expected=state.generate();
        try(LoopbackCallbackServer server=new LoopbackCallbackServer(expected,Duration.ofMinutes(3))){server.start();URI redirect=server.redirectUri();URI url=microsoft.authorizationUri(redirect,expected,pair);openBrowser(url);OAuthCallbackResult callback;try{callback=server.completion().get();}catch(java.util.concurrent.ExecutionException e){throw new IOException("OAuth callback failed",e.getCause());}
            catch(InterruptedException e){Thread.currentThread().interrupt();throw e;}
            if(callback instanceof OAuthCallbackResult.Timeout)throw new IOException("Microsoft login timed out");if(callback instanceof OAuthCallbackResult.Error error)throw new IOException("Microsoft login failed: "+error.error());String code=((OAuthCallbackResult.Success)callback).code();MicrosoftTokenSet ms=microsoft.exchange(code,pair.verifier(),redirect);return finish(ms,null);
        }
    }
    public AccountSession session(Account account)throws IOException,InterruptedException{
        if(account.offline()){
            throw new IOException("Entre com uma conta Microsoft que possua o Minecraft Java Edition.");
        }
        AccountSession cached=sessionCache.get(account.id());
        if(cached!=null&&cached.minecraftToken().expiresAt().isAfter(Instant.now().plusSeconds(120)))return cached;
        byte[] secret=credentials.load(account.id()).orElseThrow(()->new IOException("Stored credentials not found"));String refresh;try{refresh=new String(secret,StandardCharsets.UTF_8);}finally{Arrays.fill(secret,(byte)0);}MicrosoftTokenSet ms=microsoft.refresh(refresh);return finish(ms,account);
    }
    public synchronized void remove(Account account)throws IOException{List<Account> list=new ArrayList<>(accounts.load());list.removeIf(a->a.id().equals(account.id()));accounts.save(list);sessionCache.remove(account.id());if(!account.offline())credentials.remove(account.id());}

    // Retain the V1 settings-page API and saved profiles, but never issue an
    // unverified identity to the game, including for previously saved profiles.
    public boolean offlineTestEnabled() {
        return false;
    }

    public Account addOfflineTestAccount(String username) throws IOException {
        throw new IOException("É necessário entrar com uma conta Microsoft.");
    }

    private AccountSession finish(MicrosoftTokenSet ms, Account existing)
            throws IOException, InterruptedException {
        if (ms.refreshToken() == null || ms.refreshToken().isBlank()) {
            throw new IOException("A Microsoft não retornou uma sessão renovável. Entre novamente.");
        }
        XboxUserToken user = xbox.userToken(ms.accessToken());
        XstsToken xsts = xbox.xsts(user);
        MinecraftAccessToken mc = minecraft.login(xsts);
        if (!minecraft.ownsMinecraft(mc)) {
            throw new IOException("Esta conta não possui o Minecraft Java Edition.");
        }
        MinecraftProfile profile = minecraft.profile(mc);
        return saveSession(ms, existing, xsts, mc, profile);
    }

    private synchronized AccountSession saveSession(MicrosoftTokenSet ms, Account existing,
            XstsToken xsts, MinecraftAccessToken mc, MinecraftProfile profile) throws IOException {
        List<Account> list = new ArrayList<>(accounts.load());
        Account previous = list.stream()
                .filter(a -> !a.offline() && profile.id().equalsIgnoreCase(a.minecraftUuid()))
                .filter(a -> existing == null || existing.id().equals(a.id()))
                .findFirst().orElse(null);
        if (existing != null && previous == null) {
            throw new IOException("A conta foi removida ou mudou. Entre novamente.");
        }
        String id = previous == null ? UUID.randomUUID().toString() : previous.id();
        Instant now = Instant.now();
        Account account = new Account(id, profile.id(), profile.name(), xsts.xuid(),
                previous == null ? now : previous.addedAt(), now, false);
        byte[] refresh = ms.refreshToken().getBytes(StandardCharsets.UTF_8);
        try {
            credentials.store(id, refresh);
        } finally {
            Arrays.fill(refresh, (byte) 0);
        }
        list.removeIf(a -> a.id().equals(id));
        list.add(account);
        accounts.save(list);
        AccountSession session = new AccountSession(account, mc, microsoft.clientId());
        sessionCache.put(id, session);
        return session;
    }
    private void openBrowser(URI uri)throws IOException{if(!Desktop.isDesktopSupported()||!Desktop.getDesktop().isSupported(Desktop.Action.BROWSE))throw new IOException("System browser is unavailable");Desktop.getDesktop().browse(uri);}
}
