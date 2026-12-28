> **V2 em desenvolvimento** · [Instalação e distribuição](docs/V2.md)

<div align="center">
  <img src="branding/sleep-logo-source.png" alt="Sleep Launcher logo" width="150" />

# Sleep Launcher

**An open-source Minecraft: Java Edition launcher for Windows.**

Java 21 · JavaFX · Gradle · Microsoft OAuth · Modrinth
</div>

> **Status:** active development / alpha. Sleep Launcher is not yet a finished production release.

## About

Sleep Launcher is an independent desktop launcher for Minecraft: Java Edition. It focuses on a clean Windows experience, isolated game instances, modern mod-loader support, integrated content management, and legitimate Microsoft account authentication.

The project is open source and uses its **own Microsoft application registration**. It does not request or store Microsoft account passwords.

## Features

- Isolated Minecraft instances.
- Vanilla, Fabric, Quilt, Forge and NeoForge support.
- Release, snapshot and legacy Minecraft version catalogs.
- Java runtime detection and managed runtime support.
- Download manager with resume, retry, cancellation and checksum validation.
- Microsoft OAuth 2.0 Authorization Code + PKCE.
- Xbox Live, XSTS and Minecraft Services authentication flow.
- Per-instance mods, resource packs, shaders, worlds and screenshots.
- Modrinth browsing and direct installation for mods, resource packs and shaders.
- Required mod dependency resolution before installation.
- Discord Rich Presence.
- Windows packaging through `jpackage` and NSIS 3.

## Microsoft authentication

Sleep Launcher authenticates users through the system browser and follows this flow:

```text
Microsoft OAuth (PKCE)
        ↓
Xbox Live user token
        ↓
XSTS
        ↓
Minecraft Services /launcher/login
        ↓
Entitlements
        ↓
Minecraft profile
```

The desktop redirect URI is `http://localhost`, using a dynamic loopback port at runtime. The app is a public client and does **not** use a client secret.

More details: [docs/MICROSOFT_AUTH.md](docs/MICROSOFT_AUTH.md)

## Build on Windows

### Requirements

- Windows 10/11 x64
- JDK 21 x64
- PowerShell

### Build and run

```powershell
.\scripts\doctor.ps1
.\gradlew.bat clean test
.\gradlew.bat build
.\gradlew.bat run
```

The project bootstrap downloads Gradle 9.7.1 on first use and verifies its SHA-256 checksum before extraction.

## Create a Windows package

After validating the application locally:

```powershell
.\scripts\package-windows.ps1
```

Release artifacts are written under:

```text
build\releases\<version>\
```

## Project structure

```text
src/main/java/dev/sleep/   Launcher source code
src/main/resources/        JavaFX resources and styles
src/test/                  Automated tests
scripts/                   Windows build/package utilities
branding/                  Sleep Launcher artwork
config/                    Static-analysis configuration
docs/                      Public project documentation
```

## Security and privacy

- Microsoft passwords are never handled by Sleep Launcher.
- Refresh tokens are protected with Windows DPAPI in the current Windows implementation.
- Authentication tokens must never be committed to this repository or included in diagnostics.
- Minecraft launch arguments and logs are redacted where credentials could appear.

See [SECURITY.md](SECURITY.md) for reporting guidance.

## Português

O **Sleep Launcher** é um launcher open source para Minecraft Java Edition no Windows. O projeto oferece instâncias isoladas, suporte a loaders, gerenciamento de mods/resource packs/shaders, integração com Modrinth e autenticação oficial via Microsoft/Xbox/Minecraft Services.

O projeto ainda está em desenvolvimento ativo e não deve ser tratado como uma versão final de produção.

## Disclaimer

Sleep Launcher is an independent project and is not affiliated with, endorsed by, or sponsored by Microsoft, Mojang Studios, Xbox, Modrinth, Discord, or the maintainers of other Minecraft launchers.

Minecraft is a trademark of Microsoft Corporation and/or Mojang Studios. Third-party names and trademarks belong to their respective owners.

## License

Distributed under the [MIT License](LICENSE).
