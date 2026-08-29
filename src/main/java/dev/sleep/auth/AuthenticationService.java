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
import java.util.Optional;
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
            return new AccountSession(account,new MinecraftAccessToken("0",Instant.now().plusSeconds(3600)),"");
        }
        AccountSession cached=sessionCache.get(account.id());
        if(cached!=null&&cached.minecraftToken().expiresAt().isAfter(Instant.now().plusSeconds(120)))return cached;
        byte[] secret=credentials.load(account.id()).orElseThrow(()->new IOException("Stored credentials not found"));String refresh;try{refresh=new String(secret,StandardCharsets.UTF_8);}finally{Arrays.fill(secret,(byte)0);}MicrosoftTokenSet ms=microsoft.refresh(refresh);return finish(ms,account);
    }
    public void remove(Account account)throws IOException{List<Account> list=new ArrayList<>(accounts.load());list.removeIf(a->a.id().equals(account.id()));accounts.save(list);sessionCache.remove(account.id());if(!account.offline())credentials.remove(account.id());}

    public boolean offlineTestEnabled(){
        String value=System.getProperty("sleep.offlineTest");
        if(value==null||value.isBlank()) value=System.getenv("SLEEP_ENABLE_OFFLINE_TEST");
        // Offline/local profiles are enabled by default for development and local testing.
        // They can still be explicitly disabled with false.
        return value==null||value.isBlank()||Boolean.parseBoolean(value);
    }

    public Account addOfflineTestAccount(String username)throws IOException{
        if(!offlineTestEnabled()) throw new IOException("Offline test profiles are disabled");
        String normalized=username==null?"":username.trim();
        if(normalized.isBlank()||normalized.length()>16||!normalized.matches("[A-Za-z0-9_]+"))
            throw new IOException("Use 1-16 characters: letters, numbers or underscore");
        String uuid=UUID.nameUUIDFromBytes(("OfflinePlayer:"+normalized).getBytes(StandardCharsets.UTF_8)).toString();
        Account account=new Account("offline-"+uuid,uuid,normalized,null,Instant.now(),Instant.now(),true);
        List<Account> list=new ArrayList<>(accounts.load());
        list.removeIf(a->a.id().equals(account.id()));
        list.add(account);
        accounts.save(list);
        return account;
    }

    private AccountSession finish(MicrosoftTokenSet ms,Account existing)throws IOException,InterruptedException{
        XboxUserToken user=xbox.userToken(ms.accessToken());XstsToken xsts=xbox.xsts(user);MinecraftAccessToken mc=minecraft.login(xsts);if(!minecraft.ownsMinecraft(mc))throw new IOException("This Microsoft account does not own Minecraft: Java Edition");MinecraftProfile profile=minecraft.profile(mc);String id=existing==null?UUID.randomUUID().toString():existing.id();Account account=new Account(id,profile.id(),profile.name(),xsts.xuid(),existing==null?Instant.now():existing.addedAt(),Instant.now(),false);
        byte[] refresh=ms.refreshToken().getBytes(StandardCharsets.UTF_8);try{credentials.store(id,refresh);}finally{Arrays.fill(refresh,(byte)0);}List<Account> list=new ArrayList<>(accounts.load());list.removeIf(a->a.id().equals(id));list.add(account);accounts.save(list);AccountSession session=new AccountSession(account,mc,microsoft.clientId());sessionCache.put(id,session);return session;
    }
    private void openBrowser(URI uri)throws IOException{if(!Desktop.isDesktopSupported()||!Desktop.getDesktop().isSupported(Desktop.Action.BROWSE))throw new IOException("System browser is unavailable");Desktop.getDesktop().browse(uri);}
}
