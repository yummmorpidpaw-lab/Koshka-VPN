# Project memory

## Product intent & audience

- **Koshka VPN** — a 1-Tap Connect Android VPN app with a retro pixel-game aesthetic.
- Package: `com.yumm.koshkavpn`; author namespace `com.yumm`.
- Targets everyday users wanting simple, visually playful privacy protection.

## Brand personality & voice

- Playful, retro-arcade, cat-themed ("Koshka" = cat, Slavic).
- 8-bit game UI framing: status as `OFFLINE` / `SECURED • ONLINE`, arcade-style `[ CONNECT ]` button labels.
- Protective/guardian tone conveyed via emerald glow and energy-shield motifs.

## Visual design & UX direction

- **Retro 8-bit pixel art** rendered on Jetpack Compose `Canvas`.
- Night scene palette: sky `#090A14`; glowing emerald accent `#00FF88`; pixel grass horizon.
- Pixel elements: twinkling stars, crescent moon, black cat "Koshka".
- Cat states: sleeping + floating pixel `Zzz...` when offline; awake with glowing eyes + rotating 8-bit energy shield when connected.
- Typography: monospace / pixel-style for `KOSHKA VPN` title and status.
- Chunky arcade button styling for connect/disconnect.
- Single primary action surface; 1-tap flow with VPN permission prompt.

## Decisions, constraints & rationale

- **Stack**: Kotlin + Jetpack Compose; AGP 8.4.0, Kotlin 1.9.24, compileSdk/targetSdk 34, minSdk 24.
- **VPN engine**: `net.clever-vpn:libbox-android:2.1.5` (sing-box); TUN `172.19.0.1/30`, DNS `8.8.8.8`, MTU `1500`; HTTP-over-TLS outbound.
- **Loop prevention**: `builder.addDisallowedApplication(packageName)` required so upstream proxy traffic doesn't re-enter the VPN.
- **Service**: `KoshkaVpnService` extends `VpnService`; foreground type `specialUse`; `BIND_VPN_SERVICE` permission; notification "Koshka VPN • Connected".
- **Remote config**: fetched from GitHub `config.json` at launch and pre-connect, cached in `SharedPreferences`; fallback host/port/server_name hardcoded.
- **Remote config URL**: `https://raw.githubusercontent.com/yummorpidpaw-lab/koshka-vpn/main/config.json` (placeholder replaced; updated in both config manager and README).
- **API fidelity**: libbox 2.1.5 API signatures were matched against the downloaded artifact; no speculative overrides.
- **CI**: GitHub Actions builds debug APK (no `gradlew` binary; `setup-gradle@v4` installs Gradle 8.7); artifact `Koshka-VPN-APK`; Java 17 temurin.
- **Build verification deferred to Actions** — no local Android SDK in authoring environment.

## Open questions & assumptions

- Remote config fetch only works once repo `yummorpidpaw-lab/koshka-vpn` is published on GitHub with `config.json` committed; until then, hardcoded fallback settings keep the app functional.
- First clean compile occurs in GitHub Actions; any build errors will surface there and need log-driven fixes.
- Remote config JSON schema assumed to carry `host`, `port`, `server_name` fields.