# Universal Connect: feasibility analysis

Reviewed 2026-11-28 against the concept in [CONCEPT.md](CONCEPT.md). Platform policies change often, so check anything marked *(verify)* against the platform's current developer terms before building on it.

## Bottom line

The mod itself (UI, widgets, notification engine, multi-loader/multi-version builds) is straightforward. The hard parts are the platforms' API rules:

1. **Shared app identity doesn't scale.** A public mod can't embed secrets. Several platforms also tie quotas or user caps to one registered app (YouTube quota, Spotify development mode, Reddit approval). Those caps get shared by every player who installs the mod.
2. **Two integrations can't do what the concept describes using a normal account:**
   - Discord can't read or send a user's personal messages.
   - Telegram's Bot API can't see a user's chats.

   Both need a different design (see below).
3. **Paid-message overlays (Twitch bits, YouTube Super Chats) mostly matter to streamers watching their own channel.** That's who these features should be built for.

The biggest architecture decision, which you still need to make, is:

> **Client-only with "bring your own credentials"** (no server costs; more setup for players), **or a small hosted backend** (token exchange, Discord relay bot, quota pooling; costs money and must be secured and run).

**Decided: client-only.** Every integration still sits behind an `AuthProvider` interface, so a backend could be added later without touching UI code.

## Per-integration

| Integration | Client-only feasible? | Auth flow (no secret shipped) | Main blocker | Recommendation |
|---|---|---|---|---|
| **Twitch** | ✅ Yes | OAuth **Device Code** (player enters a code at twitch.tv/activate) | Bits and subscription events need the **broadcaster's own** authorization | Build first. Cleanest fit. |
| **Spotify** | ⚠️ Partly | Authorization Code + **PKCE** | Playback control needs **Premium**. New apps are held in development mode with a small user allowlist *(verify current quota policy)* | "Bring your own client ID" wizard, plus an OS media-session fallback |
| **YouTube** | ⚠️ Partly | Google installed-app **PKCE / loopback**, or the TV device flow | 10,000 quota units/day **per Cloud project**. Polling live chat burns it fast. Sensitive scopes need Google app verification | Bring your own Cloud project (streamers), RSS for live detection |
| **Reddit** | ⚠️ Gated | Installed-app OAuth (no secret) | New API access needs Reddit approval *(verify)*. ~100 requests/min per client | Apply early. Read-only browsing first |
| **Discord** | ❌ Not as specced | OAuth2 identifies the user but can't read or send messages | Self-bots break Discord's ToS and get accounts banned. Bot tokens can't ship in a mod | Rich Presence first, then a relay bot (needs a backend), and evaluate the Discord Social SDK |
| **Telegram** | ⚠️ Heavy | MTProto login (phone, code, 2FA) | Bot API sees only the bot's chats. Full access needs **TDLib**, a native library per OS/arch | Optional add-on jar or a later phase |

### Twitch
- **EventSub over WebSocket** connects straight from the game client, with no server needed.
  - `stream.online`/`stream.offline` work for any channel.
  - `channel.chat.message` needs `user:read:chat`.
  - `channel.cheer` (`bits:read`) and `channel.subscribe` / `channel.subscription.message` only work on the authorizing user's own channel.
- The "paid message ₹500" overlay therefore only works for the player's **own** stream. Bits aren't currency, so convert them for display (100 bits ≈ US$1) or show them as bits.
- Use `Get Followed Streams` (`user:read:follows`) for the "followed streamers live" list.

### Spotify
- Free accounts can read "now playing". Play, pause, skip, seek, volume and playlist control all require Premium.
- A new Spotify app stays in development mode, limited to manually allowlisted users. Extended quota is now reserved for established organizations *(verify)*. One shared client ID in a public mod will hit that wall.
- Plan:
  - **Baseline widget:** OS media session (Windows SMTC, Linux MPRIS; macOS is restricted *(verify)*). It works with any player and needs no login.
  - **Enhanced mode:** each player pastes their own Spotify client ID (PKCE, no secret) to unlock search, playlists and library.
- For album art: download on a network thread, then upload to a `DynamicTexture` on the render thread.

### YouTube
- Quota math:
  - `liveChatMessages.list` costs ~5 units per call. Polling every 5 s uses ~3,600 units/hour, so one viewer drains a 10k project in about 3 hours, and with a shared key that cap covers every user of the mod.
  - `search.list` costs 100 units *(verify current costs and the newer streaming chat endpoint)*.
- **Live detection without quota:** each channel has an uploads RSS feed (`/feeds/videos.xml?channel_id=`), and `videos.list` (1 unit for up to 50 IDs) checks `liveBroadcastContent`.
- Super Chats and Super Stickers arrive in the live-chat stream as `superChatEvent` and `superStickerEvent`, with a localized `amountDisplayString` (₹200 and so on), so no currency conversion is needed.
- `youtube.readonly` is a sensitive scope. Unverified Google apps are capped at 100 users and show a warning screen.

### Reddit
- Reddit has tightened API access, and new apps may need approval *(verify current process)*. Apply before building.
- Installed-app OAuth works without a secret.
- Reddit video is DASH, with audio and video in separate streams, so in-game video playback is out of scope. Images and GIFs are fine.

### Discord
- Reading or sending personal messages and DMs is **not possible** through legitimate APIs. Don't build it.
- What works:
  1. **Rich Presence** through the local Discord client's IPC. Easy, no backend, a quick early win.
  2. **Relay bot.** A bot you host sits in servers that invite it, and the mod talks to your backend. Covers server channels and DMs with the bot. Needs a backend.
  3. **Discord Social SDK.** Aimed at games (friends, presence, in-game DMs, linked channels). It's a native C++ SDK, so it needs FFM/JNI bindings per platform. Some features need approval *(verify availability and terms)*.

### Telegram
- TDLib is the supported way to build a real client. It needs:
  - natives for Windows x64, macOS arm64/x64 and Linux x64/arm64 (tens of MB)
  - your own `api_id`/`api_hash`
  - compliance with Telegram's API terms
- Logging in means entering a phone number, a code and a 2FA password inside Minecraft, so treat that UI as high-sensitivity.
- Ship it as a separate optional jar. Check Modrinth/CurseForge rules before downloading natives at runtime.

## Recording engine

- **Never buffer raw frames.** 1080p60 RGBA is about 500 MB/s, so 30 s is about 15 GB. Encode continuously into short segments (1–2 s fMP4/MPEG-TS) kept in a ring buffer. When the player clips, stream-copy the last N segments into one MP4. No re-encoding is needed.
- **Capture:** use asynchronous PBO readback (2–3 frames behind) so the render thread never stalls. Encode on GPU (NVENC / AMF / QSV / VideoToolbox) through FFmpeg.
- **FFmpeg distribution:**
  - roughly 70–100 MB per platform
  - LGPL vs GPL builds (x264 is GPL)
  - mod platforms restrict downloading executables at runtime *(verify Modrinth and CurseForge rules)*
  - Simplest compliant option: use a user-installed `ffmpeg` on PATH.
- **Game audio** is the hardest part. Minecraft outputs through OpenAL Soft, and capturing it needs either a loopback context (which replaces the sound engine's output) or OS-level capture (WASAPI loopback, ScreenCaptureKit, PipeWire). Microphone capture through `javax.sound` is easy.
- **Ship an OBS mode first.** OBS 28+ includes obs-websocket. Enabling the replay buffer and sending `SaveReplayBuffer` gives you best-in-class clips with zero load on the JVM, in about a day of work. Build the native recorder afterwards.
- **Privacy:** clips (and streams) will capture on-screen DMs and chat. Add a "streamer mode" (hide message bodies) and an option to exclude the overlay from recordings.

## Cross-cutting engineering

- **Multi-version cost is concentrated in rendering and input,** which is exactly what this UI-heavy mod uses most. Within the target range:
  - 1.21.2 changed rendering
  - 1.21.5 moved to render pipelines
  - 1.21.6 rewrote GUI rendering into deferred render states
  - 1.21.9 switched screens to input-event objects
  - 1.21.11 renamed `ResourceLocation` to `Identifier`
  - 26.1 dropped obfuscation and moved to Java 25

  **Design:** build the UI engine against your own small `RenderBackend` (rect, rounded rect, text, texture, scissor, transform stack) and your own input events. Implement one adapter per rendering era in `platform/`. Everything else stays free of conditionals.
- **No heavy dependencies needed.** `java.net.http` provides HTTP/2 and WebSocket, the JDK provides `com.sun.net.httpserver` for OAuth loopback redirects, and Gson ships with Minecraft. Anything else must be bundled with `include` (Fabric) / `jarJar` (NeoForge).
- **Threading:** all network I/O runs on a dedicated executor. Results go back to the game through `Minecraft.getInstance().execute(...)`. Never block the render thread.
- **Token storage:** use the OS keychain (Windows Credential Manager, macOS Keychain, libsecret) with an encrypted-file fallback. Never store tokens in the config JSON (players share configs in modpacks), and redact them from logs.
- **"Pause gameplay" notifications** can only pause singleplayer. Keep the setting off by default and hide it in multiplayer.
- **Client-only mod:** declared with `environment: client` (Fabric) and `@Mod(dist = Dist.CLIENT)` (NeoForge). Installing it on a server is harmless.

## Revised roadmap

The original roadmap put the notification engine in phase 6, but every integration depends on it, so it moves up. Integrations are ordered by API friendliness.

| Phase | Scope | Why here |
|---|---|---|
| 0 ✅ | Multi-version / multi-loader build, CI, branch flow | Done |
| 1 | Platform layer: `RenderBackend` + input adapters across all 20 nodes, config, keybinds, dashboard shell | Proves the hardest multi-version part early |
| 2 | Notification engine + HUD widget system (drag, resize, persisted layout) | Every integration needs it |
| 3 | Auth framework: PKCE loopback, device code, secure token store | Shared by everything |
| 4 | **Twitch** (live list, chat window, own-channel bits/subs overlay) | Cleanest API, fully client-side |
| 5 | **Spotify** widget (OS media baseline + bring-your-own client ID enhanced mode) | Flagship visual feature |
| 6 | **Clips via OBS** replay buffer | High value, low effort |
| 7 | **YouTube** live detection + Super Chats (bring-your-own Cloud project) | Quota constraints known up front |
| 8 | **Reddit** (after API approval) | Approval lead time |
| 9 | **Discord** (Rich Presence → relay bot), **Telegram** (TDLib add-on) | Need a backend or natives |
| 10 | Native recorder (FFmpeg, PBO capture, audio) | Largest, most platform-specific |
| 11 | Polish, animations, performance | — |

## Decisions

| Question | Decision (2026-11-29) |
|---|---|
| Hosted backend? | **No.** Client-only: players bring their own API apps and credentials. Integrations needing a server (Discord relay bot) are out of scope unless this changes. |
| License | All rights reserved (placeholder in `LICENSE`). |
| Publishing | GitHub release on every push to beta/alpha/main. Alpha and main releases are published manually to Modrinth + CurseForge. See [RELEASING.md](RELEASING.md). |

## Still open

- Whether Telegram (TDLib natives) and the native recorder ship in the main jar or as separate add-ons.
