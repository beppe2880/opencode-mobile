# What Ask AI can and cannot configure

Ask AI (Settings and "Personalize with your AI" above the session list) changes the app's settings
from the user's words. Requests open a chat with an agent on the active OpenCode server.
Without a server, including in the offline demo, requests cannot be sent.
The agent can only change what `SettingOption.access` offers, in
`android/feature/settings/.../assistant/SettingAccess.kt`. This page lists everything it cannot
change, and why. Update it when a setting or a remembered choice is added, exposed or removed.

## Exposing a setting

1. Add the property to `AppSettings` and store it in `PreferencesSettingsRepository`.
2. Add its `SettingOption`, with its title, description, search keywords, group and part.
3. Offer it in `SettingOption.access` with every value it can take, or exclude it with an
   `Exclusion` and add it to the first table below. The code does not compile without one of the two.

The list sent to the model, the validation, the preview and Undo follow from it.
`SettingAccessTest` and `SettingsCoverageTest` fail when a property is forgotten. They only know
`AppSettings`: a choice stored elsewhere, or only kept on a screen, is invisible to them and to the AI.

## Excluded on purpose

| Setting | Why |
|---|---|
| App lock: on or off, when it asks again, trusted Wi-Fi, trusted local server | Security: decided only by hand |
| Voice input: phone or cloud, provider and its address, model, API key | Credentials, and where the voice is sent |
| Session notifications (the main switch) | Turning it on asks for the system permission |
| App language | Kept by the system settings |
| Terminal key bar | A layout made by hand, not a value to pick |
| Default text sizes and fonts | A button; each size and font can be changed |

In the text selection menu it can choose and order every action, with those of other apps as one; which apps
are installed is not sent, so picking them one by one stays by hand.

Depends on these: how the recording looks, hold to record and the language hint are offered only
while cloud voice is on; the kinds of notification only while notifications are on and allowed.

## Not settings

| What | Why |
|---|---|
| `betaFeatures` (About, in the builds that have any) | Unfinished features are turned on by hand |
| How often the choices after "Hide all" were left unused (`SourcesVisibilityRepository`), and the chats that show or hide their sources | Counted by the app for the automatic time, which is a setting; a choice of one chat |
| `notificationsIntroShown` | An explanation already seen |
| The invitation to connect GitHub, closed (`GitHubNoticePreferences`) | An invitation already answered |
| Ask AI: consent to share settings with the server agent (`AssistantRepository`) | What the user agreed to |
| Favorite models, hidden projects; pinned, muted and unread sessions (per server) | Content of one server |
| Status and outcome picked in the filter sheet, a custom range of dates | For one visit; the filters the list starts with are settings |

Timeouts, caches, debounces, size limits that protect memory and animation times are left out:
they are not preferences.
