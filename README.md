## Rethink DNS + Firewall + VPN for Android — **MAINTENANCE MODE / ON HOLD**

> **⚠️ NOTICE: This project is currently in maintenance mode / on hold indefinitely.**
> 
> There is **no definite date** for when active development will resume.
> 
> The repository remains available for reference and for anyone who wishes to fork and continue development independently.

---

## What This Project Is

A multi-hop [WireGuard](https://github.com/wireguard/wireguard-go) client, an [OpenSnitch](https://github.com/evilsocket/opensnitch)-inspired firewall and network monitor + a [pi-hole](https://github.com/pi-hole/pi-hole)-inspired DNS over HTTPS (DoH), Oblivious DoH, DNS over TLS (DoT), DNSCrypt client with blocklists.

<div align="center">
     
[<img src="https://fdroid.gitlab.io/artwork/badge/get-it-on.png"
     alt="Get it on F-Droid"
     height="70">](https://f-droid.org/packages/com.celzero.bravedns/)
[<img src="https://play.google.com/intl/en_us/badges/images/generic/en-play-badge.png"
     alt="Get it on Google Play"
     height="70">](https://play.google.com/store/apps/details?id=com.celzero.bravedns)
[<img src="https://raw.githubusercontent.com/ImranR98/Obtainium/b1c8ac6f2ab08497189721a788a5763e28ff64cd/assets/graphics/badge_obtainium.png"
     alt="Get it with Obtainium"
     height="70">](https://apps.obtainium.imranr.dev/redirect.html?r=obtainium://add/https://github.com/celzero/rethink-app)
</div>     

<sub>Release certificate SHA-256 digests:</sub><br>
<sub>*Prod flavour on the [Play Store](https://play.google.com/store/apps/details?id=com.celzero.bravedns) & [Website](https://rethinkdns.com/download)*: `1f32d432e81a1dc5c00aafeb0c6636cd7819965d174420e59db9675dff7a88e9`.</sub><br>
<sub>*Izzy flavour*: `80e15f1ed5a1ec512c51E14aa29b18c7befe13c1acb6cfec4b87bd31d171fe7f`.</sub><br>
<sub>*Alpha flavour on [GitHub](https://github.com/celzero/rethink-app/actions/workflows/nightly.yml)*: `014da2d3c66439105d1238f3bcf5705d63a7ce2da2f54005f72066cf8717bbbf`.</sub><br>


---

## Tor Integration — Technical Details

This fork/addition focuses on **native Tor integration** using the Guardian Project's `tor-android` library.

### Tor Implementation Details

**Library:** `info.guardianproject:tor-android:0.4.9.18.1` (latest from Guardian Project)

**What it provides:**
- Native Tor daemon (`libtor.so`) bundled in the APK
- Onion routing through the Tor network
- Built-in pluggable transports: obfs4, webtunnel, snowflake, meek, conjure
- Bridge support: built-in and custom bridges
- SOCKS5 proxy on port 9050, DNSPort on 5353, TransPort on 9040
- Control port on 9051 for Tor controller communication
- GeoIP files (geoip, geoip6) bundled

**Integration points in this fork:**
- `TorExtractor` — extracts Tor binary, geoip, geoip6 from AAR to app data dir
- `TorConfigGenerator` — generates `tor.conf` dynamically from user preferences
- `TorProcessManager` — manages Tor process lifecycle (start/stop/restart, PID tracking)
- `TorReconnector` — auto-reconnection with exponential backoff, network change detection
- `TorManager` — main coordinator, integrates with `GlobalProxyHandler` for VPN tunnel
- `TorConfigPatcher` — runtime config patching (RunAsDaemon, Schedulers Vanilla, IPv6 fix, obfs4 path)
- `BridgeFetcher` — fetches bridges from Tor Project API with local caching

**Tor configuration (tor.conf) generated dynamically:**
```
SocksPort 9050 IsolateDestAddr
DNSPort 5353
TransPort 9040
ControlPort 9051
RunAsDaemon 1
ClientOnly 1
Schedulers Vanilla
AvoidDiskWrites 1
DisableAllSwap 1
SafeLogging 1
Log notice stdout
GeoIPFile <path>/geoip
GeoIPv6File <path>/geoip6
```

**Bridge support:**
- obfs4 (built-in defaults + custom)
- webtunnel (built-in defaults + custom)
- snowflake (built-in defaults + custom)
- meek_lite (built-in defaults + custom)
- conjure (built-in defaults + custom)
- vanilla (no pluggable transport, with Fake SNI support)

**VPN Integration:**
- Tor SOCKS5 proxy registered via `GlobalProxyHandler` as `ID_TOR_BASE`
- Traffic routed through Tor when enabled in VPN mode
- Automatic reconnection with exponential backoff (`TorReconnector`)
- Tor state exposed via `PersistentState.torConnectionStatus` LiveData

**Requirements:**
- `minSdk 24` (Android 7.0) — required by `tor-android`
- `compileSdk 34` (Android 14) — satisfies tor-android requirements
- Native libraries: `libtor.so` extracted from AAR at runtime
- Pluggable transports loaded from native library directory

---

## Current Status

| Component | Status |
|-----------|--------|
| Tor binary extraction | ✅ Working |
| Tor config generation | ✅ Working |
| Tor process management | ✅ Working |
| Bridge support | ✅ Working |
| VPN integration | ✅ Working |
| AAR metadata check | Disabled (tor-android metadata bug) |
| Java toolchain | Disabled (uses system Java) |
| Configuration cache | Disabled |

---

## Build Configuration

```toml
# gradle/lib.toml
android-compileSdk = "34"   # Android 14
android-minSdk = "24"       # Required by tor-android
android-targetSdk = "34"
```

```kotlin
// app/build.gradle.kts
implementation("info.guardianproject:tor-android:0.4.9.18.1")

// Java toolchain disabled (commented out)
// java { toolchain { ... } }

// AAR metadata check disabled globally
// gradle.properties: android.checkAarMetadata=false

// Tor extraction task uses compileClasspath
tasks.register("extractTorLibraries", Copy::class) { ... }

// Directories use .asFile.absolutePath
jniLibs.directories.add(torExtractDir.get().dir("jniLibs").asFile.absolutePath)

// Java toolchain disabled (commented out)
// java { toolchain { ... } }
```

---

## Why Maintenance Mode?

The native Tor integration work has been completed and is functional. However, due to:

1. **Device limitations** — AIDE build environment constraints
2. **Resource constraints** — No active development capacity
3. **Upstream dependency** — Relies on Guardian Project's tor-android releases

Active development is paused. The codebase is in a working state for anyone who wishes to fork and continue.

---

## For Developers Who Want to Continue

### Key Files to Understand

| File | Purpose |
|------|---------|
| `app/src/main/java/com/celzero/bravedns/tor/TorManager.kt` | Main coordinator |
| `app/src/main/java/com/celzero/bravedns/tor/TorProcessManager.kt` | Process lifecycle |
| `app/src/main/java/com/celzero/bravedns/tor/TorConfigGenerator.kt` | tor.conf generation |
| `app/src/main/java/com/celzero/bravedns/tor/TorReconnector.kt` | Auto-reconnection |
| `app/src/main/java/com/celzero/bravedns/tor/TorExtractor.kt` | Binary extraction |
| `app/src/main/java/com/celzero/bravedns/tor/BridgeFetcher.kt` | Bridge fetching |
| `app/src/main/java/com/celzero/bravedns/tor/TorConfigPatcher.kt` | Config patching |
| `app/src/main/java/com/celzero/bravedns/tor/TorManager.kt` | Main coordinator |
| `app/src/main/res/values/strings.xml` | Tor UI strings |

### Build Requirements
- Android SDK 34 (compileSdk)
- minSdk 24, targetSdk 34
- Java 17 (AGP 9.6 requirement)
- NDK for native library extraction

---

## License

Apache-2.0 — See [LICENSE](LICENSE)

---

## Original Project

This is a fork of [celzero/rethink-app](https://github.com/celzero/rethink-app) with native Tor integration added.

Original project: [celzero/rethink-app](https://github.com/celzero/rethink-app)

---

*Last updated: December 2026 — Project in maintenance mode, no active development.*
