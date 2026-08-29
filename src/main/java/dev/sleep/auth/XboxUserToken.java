package dev.sleep.auth;
import java.time.Instant;
public final class XboxUserToken { private final String token,userHash,xuid;private final Instant expiresAt;public XboxUserToken(String token,String userHash,String xuid,Instant expiresAt){this.token=token;this.userHash=userHash;this.xuid=xuid;this.expiresAt=expiresAt;}public String token(){return token;}public String userHash(){return userHash;}public String xuid(){return xuid;}public Instant expiresAt(){return expiresAt;}@Override public String toString(){return "XboxUserToken[REDACTED]";} }
