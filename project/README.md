# Koshka VPN

A 1-Tap Connect VPN app for Android with a Retro Pixel 2D Game UI, remote proxy
configuration, and system-wide tunneling via a sing-box (`libbox`) engine.

## Features

- **1-Tap Connect** — one chunky 8-bit `[ CONNECT ]` button. Android's VPN permission
  dialog is requested before the tunnel starts.
- **Retro Pixel UI** — full-screen Jetpack Compose `Canvas` scene: dark night sky
  (`#090A14`), twinkling pixel stars, pixel crescent moon, pixel grass horizon, and
  Koshka the pixel black cat. Sleeping (with floating `Zzz...`) when offline; awake
  with glowing emerald eyes (`#00FF88`) and a rotating 8-bit energy shield when secured.
- **Remote Config** — proxy settings are fetched at launch and before each connection
  from a JSON file on GitHub, cached in `SharedPreferences`, with hard-coded fallbacks.
- **System VPN Tunnel** — a TUN interface (172.19.0.1/30, DNS 8.8.8.8, MTU 1500) routes
  all device traffic into an HTTP/TLS outbound handled by `libbox`. The app's own
  package is excluded from the VPN so upstream proxy traffic cannot loop back.

## Building

The project builds automatically with GitHub Actions on every push to `main`
(`.github/workflows/build.yml`). The built debug APK is uploaded as the
`Koshka-VPN-APK` artifact.

To build locally, use Gradle 8.7 with JDK 17:

```
gradle assembleDebug
```

## Remote configuration

Edit `config.json` in this repository (host, port, server_name), then set the raw
GitHub URL in `app/src/main/java/com/yumm/koshkavpn/RemoteConfigManager.kt`
(`CONFIG_URL`) to point at your fork:

```
https://raw.githubusercontent.com/yummorpidpaw-lab/koshka-vpn/main/config.json
```

Remote values override the built-in defaults:

```json
{
  "host": "06h2vpug3kjf20hul8uc4mptlrg7lhkb99elvmclh5c1i0n3hlust69318.by-us-fmt-5-edge-0.bringyour.com",
  "port": 7173,
  "server_name": "US Edge Node"
}
```
