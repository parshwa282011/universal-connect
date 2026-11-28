# Mod Concept: Universal Connect

*Original concept. For feasibility notes and the revised roadmap, see [ANALYSIS.md](ANALYSIS.md).*

**Universal Connect** brings Discord, Spotify, Reddit, Telegram, Twitch and YouTube directly into Minecraft through one unified, customizable interface. Players can connect each account independently, enable or disable each integration, choose exactly which features they want, and decide where notifications and widgets appear on screen.

The goal is to make Minecraft feel like a connected social and entertainment platform without forcing players to leave the game.

## 1. Main interface and design

A central interface opens with a configurable keybind (for example `Right Shift`):

- Modern, dark, transparent UI with rounded panels and smooth animations
- Individual integration icons
- Draggable and resizable widgets with customizable opacity, position and size
- Individual notification settings
- Each integration can be enabled or disabled independently
- Account connection and authentication management

Each integration has its own settings page.

## 2. Discord integration

- View servers the player has authorized the integration to access
- View channels and conversations; send, receive and reply to messages
- Message and mention notifications, with custom sounds
- Display images, links and embeds
- View channel member lists and online members where supported
- DMs through supported bot or application-based conversations
- Switch servers without leaving Minecraft

*Limitation:* use official Discord OAuth and bot APIs. Server channels and bot-supported conversations are possible. Unrestricted personal DMs are not.

## 3. Spotify integration

**Collapsed widget**, permanently shown in a configurable screen corner:

- Circular album artwork with a small playback indicator
- Rotates or animates while music plays
- Hover shows the current track; click opens the expanded view

**Expanded view:**

- Artwork, song and artist
- Play/pause, previous/next, progress bar, volume where supported
- Search songs, albums and artists
- Browse and select playlists
- Save songs to the library
- Recently played tracks

**Extras:**

- Artwork updates when the song changes
- Optional notification when a new song starts
- Hide the widget when nothing is playing
- Customizable widget animations

Playback is controlled through the official API on the player's Spotify devices. No audio passes through Minecraft.

## 4. Reddit integration

- Browse subscribed subreddits and popular posts
- View posts and comments; upvote, downvote and save
- Submit comments
- Search subreddits
- Notifications for selected subreddit activity
- Open images and supported media in-game

Players choose which subreddits to show (for example an `/r/Minecraft` feed in a small floating window).

## 5. Telegram integration

- View chats and groups; send, receive and reply to messages
- Notifications with message previews and custom settings
- Images and supported files
- Group conversations
- Pin important conversations

Uses supported Telegram bot or client APIs. Available features depend on the connection method and its permissions.

## 6. Twitch integration

- Connect a Twitch account
- Followed streamers who are live, with stream titles and categories
- Live chat in a floating window
- Go-live notifications
- Selected stream information

**Paid message notifications** appear on screen (for example: *TWITCH · PAID MESSAGE · ₹500 · ExampleViewer: "Hey! Love the Minecraft world. Keep building!"*). Players can configure:

- Position and display duration
- Minimum amount and maximum simultaneous notifications
- Text size, background opacity and animation
- Sound
- Pause gameplay (off by default)

Amounts and messages are shown only when the platform exposes the event.

## 7. YouTube integration

- Connect a YouTube account
- Followed channels that are live, with livestream information
- New-livestream notifications
- Live chat
- Super Chats and Super Stickers
- Configurable appearance and duration, minimum amount, and which channels can notify

Example overlay: *YOUTUBE · SUPER CHAT · ₹200 · ExampleViewer: "Your Minecraft builds are amazing! Keep it up!"*

## 8. Universal clip system (major feature)

The mod keeps a rolling recording buffer. A clip keybind saves the previous N seconds to a video file.

| Setting | Default |
|---|---|
| Recording duration | 30 seconds (choose 15 / 30 / 60 / 120) |
| Video format | MP4 |
| Resolution | 1080p |
| Frame rate | 60 FPS |
| Audio | Configurable (game audio and/or microphone) |
| Save location | User-selected (optionally one folder per date) |
| Filename | Custom template, e.g. `UniversalConnect/Clips/2026-11-28_20-30-15.mp4` |

The recorder also shows a saved-clip notification and supports a second keybind. It records only the player's own gameplay and audio, and always shows clearly when recording is active.

Implementation options: FFmpeg with hardware encoding, or OBS integration.

## 9. Universal notification system

One shared engine with a queue, so notifications never overlap. Each notification type can be customized:

| Setting | Options |
|---|---|
| Position | Top, bottom, left, right, custom |
| Duration | 1–30 s |
| Animation | Slide, fade, pop, none |
| Background | Transparent or solid |
| Opacity | 0–100% |
| Sound | Custom or disabled |
| Size | Small, medium, large |
| Priority | Low, normal, high |

## 10. Integration settings menu

Six integration cards (Discord, Spotify, Reddit, Telegram, Twitch, YouTube). Each card shows connection status and account info, and has:

- Enable/disable switch and configure button
- Per-feature switches and notification settings
- Disconnect button

## 11. Technical architecture

| Component | Responsibility | Package |
|---|---|---|
| Core | Main UI, configuration, keybinds | `core` |
| Authentication | OAuth and account connections | `auth` |
| Discord / Spotify / Reddit / Telegram / Twitch / YouTube | Platform APIs | `integration.*` |
| Notification engine | All on-screen notifications | `notify` |
| Recording engine | Rolling buffer and clip saving | `record` |
| UI engine | Widgets, animations, layouts | `ui` |
| Platform layer | Loader and Minecraft-version adapters | `platform` |

**Principles:**

- Integrations are independent and can be disabled without affecting the others.
- Networking is asynchronous, so the game never freezes.
- Tokens are stored securely, and no API secrets ship in the mod.
- Data is cached sensibly, and permissions are clear per integration.

## 12. Original roadmap

1. Core UI, settings, authentication
2. Spotify widget and playback
3. Discord messaging and notifications
4. Telegram and Reddit
5. Twitch and YouTube notifications
6. Universal notification engine
7. 30-second recording and clipping
8. UI polish, animations, optimization

*(See [ANALYSIS.md § Revised roadmap](ANALYSIS.md#revised-roadmap) for the reordered plan.)*

## 13. Feature checklist

**Core**
- [ ] Central integration dashboard
- [ ] Independent integration toggles
- [ ] Custom keybinds
- [ ] Draggable widgets
- [ ] Customizable notifications
- [ ] Secure authentication

**Social**
- [ ] Discord messaging
- [ ] Discord server channels
- [ ] Telegram messaging
- [ ] Reddit browsing and commenting

**Entertainment**
- [ ] Spotify music widget
- [ ] Spotify playback controls
- [ ] Twitch live notifications
- [ ] Twitch paid messages
- [ ] YouTube live notifications
- [ ] YouTube Super Chats

**Recording**
- [ ] 30-second rolling buffer
- [ ] Instant clip keybind
- [ ] Custom recording duration
- [ ] Custom save directory
- [ ] Custom filename templates
- [ ] Audio and video settings
