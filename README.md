<p align="center">
  <img src="docs/media/app-icon.png" width="80" alt="OpenCode Mobile icon">
</p>

<h1 align="center">OpenCode Mobile</h1>

<p align="center">
  <strong>Step away from your desk. Stay with your agent.</strong><br>
  A native Android and iOS client for <a href="https://opencode.ai">OpenCode</a>.<br>
  Follow live sessions, send prompts, review changes and approve the next step from your phone.
</p>

<p align="center">
  <a href="https://github.com/beppe2880/opencode-mobile/releases/latest"><img src="https://img.shields.io/github/v/release/beppe2880/opencode-mobile?style=flat-square&amp;color=5865f2" alt="Latest release"></a>
  <a href="#get-the-app"><img src="https://img.shields.io/badge/Android-8.0%2B-3ddc84?style=flat-square&amp;logo=android&amp;logoColor=white" alt="Android 8.0 or newer"></a>
  <a href="https://apps.apple.com/app/id6835207636"><img src="https://img.shields.io/badge/App_Store-iOS_15%2B-111111?style=flat-square&amp;logo=apple&amp;logoColor=white" alt="App Store, iOS 15 or newer"></a>
  <a href="https://github.com/beppe2880/opencode-mobile/actions/workflows/ci.yml"><img src="https://github.com/beppe2880/opencode-mobile/actions/workflows/ci.yml/badge.svg" alt="CI"></a>
  <a href="LICENSE"><img src="https://img.shields.io/badge/License-MIT-blue?style=flat-square" alt="MIT license"></a>
</p>

<p align="center">
  <a href="https://apps.apple.com/app/id6835207636"><strong>Get it on the App Store</strong></a>
  &nbsp; · &nbsp;
  <a href="#google-play-beta"><strong>Join the Google Play beta</strong></a>
  &nbsp; · &nbsp;
  <a href="https://github.com/beppe2880/opencode-mobile/releases/latest"><strong>Download Android APK</strong></a>
  &nbsp; · &nbsp;
  <a href="#connect-in-two-steps"><strong>Quick start</strong></a>
</p>

<p align="center">
  <img src="docs/media/android-and-ios.webp" width="1000" alt="OpenCode Mobile running side by side: on Android an agent asks a question and edits three files with their diffs; on iPhone the session list is filtered by project, a chat opens with its changes and model picker; Android is available as an APK on GitHub and as a Google Play beta, iOS on the App Store and as a TestFlight beta">
</p>

<p align="center">
  On the App Store as <strong>OpenCode Community</strong> · Android APK and Google Play beta<br>
  No account, no tracking: the app talks only to your own OpenCode server.<br>
  <sub>Independent community project. Not affiliated with or endorsed by the OpenCode team.</sub>
</p>

<p align="center">
  <a href="#see-it-in-action">Demo</a> ·
  <a href="#what-you-can-do">Features</a> ·
  <a href="#make-it-yours">Settings</a> ·
  <a href="#get-the-app">Install</a> ·
  <a href="#build-from-source">Build</a> ·
  <a href="https://github.com/beppe2880/opencode-mobile/issues">Feedback</a>
</p>

## Your workspace, within reach

| Follow the work | Keep it moving | Check the result |
| --- | --- | --- |
| Read streaming responses, reasoning, tool output and subagent conversations. | Send a prompt, answer a question or approve a permission without returning to your desk. | Review file diffs, open source files and use the server's terminal from the same app. |

Your projects and agents run on **your OpenCode server**. The app connects to your existing
sessions, so you can pick up a conversation on your phone while the work stays on your computer.

## See it in action

<p align="center">
  <img src="docs/media/agent-run.gif" width="32%" alt="Android demo: filter sessions with a project card, pick a project, then follow an agent run and open its file changes as diffs">
  <img src="docs/media/subagents.gif" width="32%" alt="Android demo: subagents run in parallel and their results come back to the main conversation">
  <img src="docs/media/usage-and-settings.gif" width="32%" alt="Android demo: daily usage statistics, model costs and appearance settings">
</p>

<p align="center">
  <strong>1.</strong> Pick a project, follow the run, review the edits ·
  <strong>2.</strong> Watch subagents work in parallel ·
  <strong>3.</strong> Track usage and make it yours
</p>

*Recorded on Android with disposable demo sessions. The opening image shows Android and iOS app recordings.*

<details>
<summary><strong>More screenshots: sessions, light theme and model selection</strong></summary>

<p>
  <img src="docs/screenshots/sessions.png" width="240" alt="Android: sessions grouped by project">
  <img src="docs/screenshots/chat.png" width="240" alt="Android: chat in light theme">
  <img src="docs/screenshots/model-picker-dark.png" width="240" alt="Android: model picker in dark theme">
</p>

Screenshots and recordings may show earlier versions of the app.

</details>

## What you can do

### Follow the agent live

- **Streamed answers** with reasoning, tool calls and shell output as they happen; consecutive thoughts and tools can be grouped into one row.
- **Subagents and background commands** appear as chips above the message box: see the model of each agent, open any of them, or stop one or all from the Running sheet.
- **Answer from your phone:** approve or reject permission requests and fill in the agent's questions; the cards can collapse to a bar.
- **Images and files read by tools** show inline, with a full-screen viewer you can swipe through; GitHub links in tool rows open directly.
- **Sources of a reply:** the web pages it links to, with the icon of each site and the real title of GitHub pages.
- **Rich answers:** syntax-highlighted code, typeset math and Mermaid diagrams, drawn offline in your theme's colors.

### Steer and prompt

- **More than a message box:** `@` file mentions, `/` commands and `!` shell commands.
- **Attach photos and files,** or paste images from the clipboard and keyboard; they show as thumbnails before sending.
- **Steer an active run or queue prompts,** then send queued prompts now, edit or remove them.
- **Switch agent, model and reasoning level** per session, with recent models first; apply changes now or with the next message.
- **Connect model providers** with API keys or OAuth, without leaving the app.
- **Ask about a selected part of an answer,** or ask a quick `/btw` side question that stays out of the session.
- **Manage context:** stop, undo, redo, compact, start fresh with `/new`, or fork the whole session or from any message.
- **Voice input** with a live waveform: your phone's speech recognition or a cloud transcription provider and model of your choice; recording keeps going in the background.

### Review the work

- **Changes** for the whole session or the last turn, with file diffs one tap away; the chat header shows the folder, branch and changed files.
- **Browse the session's worktree** and read files with syntax highlighting, line numbers and image previews.
- **Manage worktrees** from the chat header and **MCP connections** for the current project.
- **Terminal** in the session's directory on the server: full screen, long-press text selection and a configurable key bar for Esc, Ctrl and arrows.
- **Search in a chat** and jump to any match from a list.
- **Export a session** as Markdown or JSON; copy and share images from the chat.

### Sessions and projects

- **Project cards** filter the session list in one tap; the Projects picker searches every project and opens any folder on the server.
- **Unread sessions first,** with Mark all as read; pin sessions to the top, filter, archive and search them.
- **Bulk actions** on many sessions at once: pin, mark read or unread, archive, mute or delete, from a toolbar you can customize.
- **Rename, archive, delete or mute** a session from the chat menu.
- **Swipe right for the chat list** (or between chats), with saved drafts and remembered reading positions.
- **Fast on big sessions:** cached transcripts, incremental sync and an on-disk media cache, so long chats open quickly and use little memory.

### Servers and connection

- **Pair with a QR code or link** from `opencode pair`, find servers on your Wi-Fi, or enter a URL and password.
- **Reach your server from anywhere** with `opencode pair --remote`: the app switches by itself between your network and an encrypted OpenTunnel address, no VPN needed.
- **Multiple saved servers,** switched with a swipe on the session list header.
- **Safer by default:** a warning before sending credentials over plain HTTP to a public address, credentials in encrypted storage or the Keychain, and an optional app lock with Face ID, a fingerprint or the device passcode.
- **Offline demo** with sample sessions and scripted replies, to try everything without a server.

### Stay in the loop

- **Notifications** for permission requests, questions and finished sessions, with replies and answers right from the notification; mute single sessions.
- **Home screen widgets** for running and recent sessions.
- **Share to OpenCode:** start a session from text, links and images shared by other apps.
- **Usage statistics** by day and model: cost, tokens and activity over 1, 7 or 30 days.
- **Tips & new features** page with live demos of every release, and a changelog sheet when the app updates.

### Looks and layout

- **33 OpenCode terminal themes** for the whole app, in light or dark, with the familiar OpenCode typography.
- **Foldables and tablets:** the list and the chat side by side, resizable, with configurable behavior when folding and unfolding.
- **11 languages:** English, Italian, Spanish, French, German, Brazilian Portuguese, Russian, Simplified Chinese, Japanese, Korean and Arabic (right-to-left).

### Platform-specific extras

| Feature | Android | iOS |
| --- | --- | --- |
| Live chat, permissions, diffs, files and terminal | Yes | Yes |
| Voice input, usage statistics and home screen widget | Yes | Yes |
| Background session notifications, with replies and permission answers from the notification | Yes | — |
| Start a session from another app's share menu | Yes | — |
| Download and install updates inside the app | GitHub APK | Through the App Store |
| Offline demo with sample sessions | Yes | Yes |
| Installation | Release APK or Google Play beta | App Store or TestFlight beta |

On Android, choose which notifications you receive: permission requests, questions and finished
sessions. On iOS, live updates resume when you return to the app.

## Make it yours

<p align="center">
  <img src="docs/media/settings.png" width="1000" alt="Android settings: every category in one list, a Preview style with a card per category, a chat page with a live preview of the setting being changed, and the picker of 33 OpenCode themes">
</p>

More than 60 settings decide how much the app shows and how it behaves. Browse them as a
**list** or as **previews** of the screens they change, search them by name, and watch a
**live preview** update as you change each one. On Android, **Customize in the demo** lets
you tap any part of the real screens, filled with sample data, to change it.

<p align="center">
  <img src="docs/media/themes.png" width="820" alt="The same chat in three OpenCode themes: catppuccin-macchiato in dark mode, tokyonight in light mode and gruvbox in dark mode">
</p>

<details>
<summary><strong>Every setting, by category</strong></summary>

| Category | What you can change |
| --- | --- |
| **Appearance** | System, light or dark theme · 33 OpenCode terminal themes for the whole app and the markdown in answers · chat text size |
| **Chat** | Reasoning on or off · grouped thoughts · grouped thinking and tools · expanded tool calls · tool details · full commands · size of images read by the agent and of attached images · cost per reply · header line under the chat title, its style and what tapping it opens · permission requests and questions shown collapsed · running work above the message box · swipe between chats or to the chat list, and its sensitivity |
| **Live activity** | Follow running work · which steps stay open while the agent works: thinking, shell commands, file changes, reads and searches, other tools · keep steps open · shell output refresh rate · output lines |
| **Message box** | Agent color outline · hide the keyboard after sending · apply agent and model changes now or with the next message · close the model picker after choosing · model for new chats: last used or the server default |
| **Voice input** | On or off · the phone's speech recognition or a cloud provider · provider, model and API key · send the app language · recording style · hold to record |
| **Sessions** | Running work in the session list · confirm before stopping commands |
| **Terminal** | Custom key bar · open the keyboard · full screen by default |
| **Updates** | New version notice as a window, a banner or off |
| **Notifications** *(Android)* | Permission requests · questions · finished sessions |
| **Sharing** *(Android)* | OpenCode in the share menu · sharing opens a new session or lets you choose |
| **Large screens** *(foldables and tablets)* | Chat beside the list · unfolded layout and list width · what happens when folding or unfolding with a chat open · divider handle · Back shows the hidden list · swipe to hide and show the list |

Servers, usage statistics and **About and reset** live in the same screen.

</details>

## Get the app

| Android | iPhone / iPad |
| --- | --- |
| **Android 8.0+** | **iOS 15+** |
| [Download the latest APK](https://github.com/beppe2880/opencode-mobile/releases/latest) or [join the Google Play beta](#google-play-beta) | [Get **OpenCode Community** on the App Store](https://apps.apple.com/app/id6835207636) |
| Open the APK on your phone and allow installation from your browser or file manager when prompted. Release assets include SHA-256 checksums. The APK checks for new releases and can install them for you. | Want new versions before they reach the App Store? [Join the beta on TestFlight](https://testflight.apple.com/join/Z7wVBAn3) (places are limited), or [build the app from source](#ios). |

### Google Play beta

The Play Store version is a public beta while Google reviews new apps. It is the same app,
signed with the same key as the GitHub APK, so it updates a version you already installed.

1. Join the [tester group](https://groups.google.com/g/opencodecommunity-testers).
2. With the same Google account, open the [testing page](https://play.google.com/apps/testing/io.github.beppe2880.opencodemobile) and tap **Become a tester**.
3. Install the app from the Play Store.

### Android nightly builds

Each night with new changes on `main` that passed CI, a signed APK is published as the
[`nightly` pre-release](https://github.com/beppe2880/opencode-mobile/releases/tag/nightly), with
its checksums and the changes since the previous nightly. **OpenCode Mobile Nightly** is a
separate app (`io.github.beppe2880.opencodemobile.nightly`, violet icon): it installs beside the
stable app with its own data and updates itself to each new nightly build. Stable apps never
offer nightly builds. Nightlies may break.

### What else you need

An **[OpenCode 2.x](https://opencode.ai) server** that your phone can reach: on the same
Wi-Fi, through `opencode pair --remote`, or through a VPN such as WireGuard or Tailscale.

**Just looking around?** Tap **Try without a server** on the initial connection
screen to explore sample sessions and scripted replies. **Exit demo** returns to your real
servers; demo changes are discarded.

## Connect in two steps

**1. Get a pairing code on your computer**

With OpenCode running, use:

```bash
opencode pair
```

It prints one-time links and a QR code with your computer's addresses. To select a specific
address, such as a VPN IP, use `opencode pair --url http://<address>:4096`.

**Away from home?** Run `opencode pair --remote` once instead. The app learns an encrypted
OpenTunnel address and switches by itself between it and your local network, so you don't need
a VPN.

**Using OpenCode Desktop?** Open **Settings › Pairing** and choose **Pair device**: it shows the
QR code and the link. Pairing turns on remote access through the same encrypted OpenTunnel address,
and the first time it can take a few minutes.

**2. Scan it on your phone**

Tap **Scan QR code**, or paste the pairing link. The app tries the addresses in the code and
saves the one it can reach. You can also enter a server URL and password manually.

On the same Wi-Fi, nearby servers appear under **Found on this network**. Select one and enter
a pairing code or password. Pairing codes are single-use and expire after a few minutes;
credentials are stored securely on the device.

> OpenCode serves plain HTTP. Use a trusted network or VPN and never expose the server port
> to the internet. See [SECURITY.md](SECURITY.md).

## Build from source

```bash
git clone https://github.com/beppe2880/opencode-mobile.git
cd opencode-mobile
```

### Android

Requirements: JDK 21 and the Android SDK (compile SDK 37).

```bash
cd android
./gradlew :app:installDebug                  # connected device or emulator
./gradlew :app:installDebug -PfakeData=true  # open the offline demo on launch
```

The Android emulator discovers the host server at `http://10.0.2.2:4096`; pair with a code
from `opencode pair`. Release signing is configured through `android/keystore.properties`
or `OCM_KEYSTORE_*` environment variables; see
[`android/app/build.gradle.kts`](android/app/build.gradle.kts).

### iOS

Requirements: macOS, Xcode and JDK 21. Set `JAVA_HOME` to your JDK installation.

1. Open [`iosApp/iosApp.xcodeproj`](iosApp/iosApp.xcodeproj) in Xcode.
2. Select an Apple Silicon iOS simulator and run the `iosApp` target. Xcode builds the shared
   Kotlin framework automatically.
3. For a physical device, configure `TEAM_ID` in
   [`iosApp/Configuration/Config.xcconfig`](iosApp/Configuration/Config.xcconfig) and enable
   the configured App Group for the app and widget.

See [Contributing](CONTRIBUTING.md#build-and-run) and the
[iOS build notes](android/AGENTS.md#ios) for command-line builds and signing details.

## Under the hood

**Kotlin Multiplatform · Compose Multiplatform · Material 3 · MVI · Koin · Ktor · Room**

Android and iOS share the UI and core logic. The thin iOS host lives in `iosApp/`; the shared
Gradle modules live in `android/`. Platform integrations handle credentials, voice input,
widgets and other OS services.

The OpenCode HTTP client is **generated from the server's OpenAPI contract** and event
schemas. Live updates arrive through SSE; transcripts are cached locally in Room.

[Architecture](AGENTS.md) · [Module guide](android/AGENTS.md) ·
[Design system](docs/design-system.md) · [API generation](tools/api-gen)

## Feedback and contributions

Found a bug or have an idea? [Open an issue](https://github.com/beppe2880/opencode-mobile/issues).
Planned work lives in [feature issues](https://github.com/beppe2880/opencode-mobile/issues?q=is%3Aissue+is%3Aopen+label%3Afeature);
[`good first issue`](https://github.com/beppe2880/opencode-mobile/issues?q=is%3Aissue+is%3Aopen+label%3A%22good+first+issue%22)
is a good place to start contributing.

Pull requests are welcome. Read [CONTRIBUTING.md](CONTRIBUTING.md) for setup, verification
and Conventional Commit titles.

## License

[MIT](LICENSE). Inter, IBM Plex Mono and JetBrains Mono are licensed under the SIL Open Font License;
see [NOTICE](NOTICE).
