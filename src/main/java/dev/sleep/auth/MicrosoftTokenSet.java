package dev.sleep.auth;

import java.time.Clock;
import java.time.Instant;

public final class MicrosoftTokenSet {
    private final String accessToken; private final String refreshToken; private final Instant expiresAt;
    public MicrosoftTokenSet(String accessToken,String refreshToken,Instant expiresAt){this.accessToken=accessToken;this.refreshToken=refreshToken;this.expiresAt=expiresAt;}
    public String accessToken(){return accessToken;} public String refreshToken(){return refreshToken;} public Instant expiresAt(){return expiresAt;}
    public boolean expiresSoon(Clock clock){return expiresAt.isBefore(clock.instant().plusSeconds(120));}
    @Override public String toString(){return "MicrosoftTokenSet[REDACTED]";}
}
