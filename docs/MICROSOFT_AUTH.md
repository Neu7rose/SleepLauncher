# Microsoft authentication

Sleep Launcher uses a public Microsoft Entra application registration for desktop authentication.

## Application model

- Application type: public desktop client
- Redirect URI: `http://localhost`
- Authorization flow: OAuth 2.0 Authorization Code + PKCE (S256)
- Client secret: **not used**
- Microsoft/Xbox scopes: `XboxLive.SignIn XboxLive.offline_access`

The loopback HTTP listener binds to a dynamic local port. No external web server is required for the desktop callback.

## Authentication chain

```text
Microsoft authorization
        ↓
Microsoft token exchange
        ↓
Xbox Live user authentication
        ↓
XSTS for rp://api.minecraftservices.com/
        ↓
POST https://api.minecraftservices.com/launcher/login
        ↓
Minecraft entitlements
        ↓
Minecraft profile
```

The Minecraft Services launcher login request uses the XSTS token with `platform` set to `PC_LAUNCHER`.

## Credential handling

Sleep Launcher does not collect Microsoft account passwords. The user signs in through Microsoft's browser-hosted authentication page.

On Windows, persisted refresh-token material is protected using Windows DPAPI in the current implementation. Access tokens and refresh tokens must not be written to logs, diagnostics, source control, or crash reports.

## Application review

Minecraft Services may require the application's own Client ID to be approved for Java Edition game-service access. The project does not use Client IDs or secrets belonging to other launchers.
