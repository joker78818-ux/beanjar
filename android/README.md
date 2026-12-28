# Beanjar for Android

A polished Android client for a [Beanjar](../README.md) host: browse your webOS TVs, start and
stop them, watch the live picture, and drive them with a faithful native **Magic Remote** drawn
from each TV's own `layout.json`.

> Beanjar itself — QEMU, KVM, virtio-gpu, real LG firmware — is a Linux desktop system and cannot
> run on Android (no KVM, no firmware, no keys, and none are shipped). This app is the other half
> of the product: the pocket-sized front-end that talks to a beanjar host over its existing
> `beanjar-web` HTTP + WebSocket API. It contains no LG firmware, keys or apps, and is not
> affiliated with LG Electronics. GPL-2.0-or-later, like Beanjar.

## Screens

- **Library** — a Material 3 card grid of every VM on the active host: live screenshot thumbnail
  (the server's cached `?thumbnail=1` picture), state pill, platform/firmware/display/memory/CPU,
  uptime, tags, MITM/touch/portrait badges, and Start / Open / Stop actions. Search, All/Running/Off
  filters, “running first” sorting, pull-to-refresh, and automatic refresh (operations are polled
  until a boot/shutdown settles).
- **Viewer** — the TV picture full-bleed: the host's own viewer page (noVNC over `/rfb`, H.264,
  audio — the exact page a browser gets) in a WebView with the session cookie synced from the app,
  a “Frames” fallback that polls `screenshot.png`, real fullscreen, a screenshot viewer, and the
  management actions (including graceful **Power off** vs **Unplug**). Off TVs show a friendly
  start screen instead of a black hole.
- **Magic Remote** — the showpiece. The remote is rendered **natively in Compose from the VM's
  `layout.json`**: body, D-pad well, every key's geometry, corner radii, face/ink/ring colours,
  glyph icons and printed labels, scaled to your screen. Press-and-hold sends `down CODE` /
  `up CODE` with haptics, exactly like the web remote; keys without an IR code are dimmed.
  Available full-screen, and as a one-swipe floating sheet over the viewer. Quick Power/Home/Back/Vol+
  taps sit on top; connection state, last-sent line and server errors are reported inline, with
  auto-reconnect and offline queueing.
- **Connections** — manage several `beanjar-web` servers, pick the active one, and set
  token / password / no-auth per host. Pasting the URL `beanjar-web status` prints (token included)
  is enough: the token is lifted out and the session cookie established the way a browser would.
  A **Test connection** button verifies reachability *before* you save.
- **Appearance** — System/Light/Dark plus Material You dynamic colour.

### Demo mode

With no host configured the app opens in a **demo library**: five simulated TVs (webOS 24/23,
NetCast, a portrait touch panel, an ARIB set) whose screens are drawn in Compose. The demo Magic
Remote — rendered from the *real* generated `layout.json` data for each remote kind — actually
drives the demo screen: POWER, D-pad focus over the launcher tiles, OK to open, BACK/HOME,
VOL±/MUTE and CH± overlays, media keys. Try it before you ever pair a host.

## Building

Requires JDK 17 and Android SDK 34 (Android Studio Ladybug+ works out of the box).

```sh
cd android
./gradlew assembleDebug        # APK at app/build/outputs/apk/debug/app-debug.apk
./gradlew installDebug         # if a device/emulator is attached
```

Or open the `android/` folder in Android Studio and press Run. The Gradle wrapper (8.9) is
committed; no `local.properties` should be committed (the `.gitignore` covers it).

**CI:** [`.github/workflows/android.yml`](../.github/workflows/android.yml) builds the debug and
release APKs on every push touching `android/` (and on demand via *Run workflow*). Download the
APKs from the run's **Artifacts** section — `beanjar-android-debug` / `beanjar-android-release` —
handy when you can't run Android Studio yourself. Compile errors are surfaced as check
annotations on the run. (The release APK is signed with the debug key: fine for sideloading and
testing, not for Play Store distribution.)

## Connecting to your host

On the PC running Beanjar:

1. `beanjar-web status` prints the URL to open — token included in token mode. Paste that whole
   URL into **Connections → Add connection** in the app. Done.
2. **Reaching the host from your phone:** `beanjar-web` binds loopback by default and refuses
   plain HTTP on non-loopback addresses. Either
   - tunnel it: e.g. Tailscale Serve, or `ssh -L 8059:127.0.0.1:8059 your-pc` and use
     `http://127.0.0.1:8059` via the tunnel (token auth), or
   - serve HTTPS: `beanjar-web serve --listen 0.0.0.0 --certificate cert.pem --key key.pem`
     and paste the `https://…?token=…` URL.
3. Password mode (`--auth password`): use the *Password* option and the contents of the host's
   `web.password` file. No-auth (`--auth none`) is loopback-only by design — only sensible
   through a tunnel.

## How it works

```
Android app ──HTTPS/WS (session cookie)──▶ beanjar-web ──▶ beanjar CLI / QEMU VMs
   │  GET  /api/vms, POST /vm/H/N/start|stop|vnc, GET …/layout.json, …/screenshot.png
   │  WS   /vm/H/N/remote   ("down CODE" / "up CODE")
   └  WebView: /vm/H/N/ (the host's noVNC/H.264 viewer page, cookies synced)
```

Kotlin + Jetpack Compose + Material 3, Navigation Compose, Retrofit + kotlinx.serialization for
REST, OkHttp (shared cookie jar + WebSocket) for the remote socket, Coil for thumbnails.
Min SDK 24, target/compile SDK 34.

| Path | What |
|---|---|
| `data/Models.kt` | Wire models mirroring `/api/vms` and `remote_layouts.as_json()` exactly |
| `data/Network.kt` | Cookie jar, session bootstrap (token/password), REST, live remote socket |
| `data/Repository.kt` | Live queries + the simulated demo TVs/remotes |
| `ui/components/MagicRemote.kt` | The `layout.json` → Compose remote renderer |
| `ui/components/DemoTv.kt` | The simulated webOS home screen (demo mode) |
| `ui/screens/*` | Library, Viewer (+ remote sheet), Remote, Connections/Settings |
| `assets/demo_layout_*.json` | Real layouts generated from `remote_layouts.py` for demo mode |

## Honest limitations

- The live picture is the host's web viewer inside a WebView (same noVNC/H.264 pipeline as the
  browser UI) rather than a native RFB/H.264 decoder; the Frames mode is the screenshot fallback.
- Portrait TVs: the thumbnail's rotation header isn't applied to Coil images yet (the WebView
  viewer handles it server-side).
- The traffic inspector (MITM origin) isn't in the app yet — the MITM badge just reports state.
- Tokens/passwords are kept in app-private SharedPreferences (sandboxed, not encrypted at rest).
  Prefer HTTPS or a tunnel so they never cross a LAN in clear text.
- No background notifications when a boot finishes; the library polls while open.

## License

GPL-2.0-or-later — same as Beanjar. See the repository root for the full text.
You supply your own firmware; no LG files ship with Beanjar.
