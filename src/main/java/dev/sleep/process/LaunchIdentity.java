package dev.sleep.process;

import dev.sleep.auth.AccountSession;

public record LaunchIdentity(String username,String uuid,String accessToken,String xuid,String clientId,String userType) {
    public static LaunchIdentity from(AccountSession session){
        boolean offline=session.account().offline();
        return new LaunchIdentity(
                session.account().username(),
                session.account().minecraftUuid(),
                session.minecraftToken().token(),
                session.account().xuid(),
                session.clientId(),
                offline?"legacy":"msa"
        );
    }
}
