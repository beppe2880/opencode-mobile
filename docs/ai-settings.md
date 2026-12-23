# What Ask AI can and cannot configure

Ask AI (Settings and "Personalize with your AI" above the session list) changes the app's settings
from the user's words. It can only change what `SettingOption.access` offers, in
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

Depends on these: how the recording looks, hold to record and the language hint are offered only
while cloud voice is on; the kinds of notification only while notifications are on and allowed.

## Settings without an option

In `AppSettings`, but in `UNLISTED_FIELDS`:

| Property | What it is | Could be exposed |
|---|---|---|
| `developerMode` | Shows every setting | Yes |
| `settingsStyle` | Settings as a list or with previews | Yes |
| `showEditMarks` | Pencils on the previews | Yes |
| `settingsPreviewFraction` | Height of the previews | Yes |
| `betaFeatures` | Beta features, in the builds that have any | Only by hand: unfinished features |
| `notificationsIntroShown` | An explanation already seen | No, not a setting |

## Choices stored outside `AppSettings`

| Choice | Where | Could be exposed |
|---|---|---|
| Servers connected at once (1 to 5) | `ConnectedServersRepository` | Yes |
| New session: order of the projects, temporary folders, worktrees | `FolderPreferences`, per server | Yes, if made one setting for every server |
| Ask AI: agent or API key, button above the sessions | `AssistantRepository` | Yes |
| Ask AI: provider, model, key | `AssistantRepository` | No: credentials |
| Favorite models | `RecentModelRepository`, per server | No: content of one server |
| Hidden projects; pinned, muted and unread sessions | their repositories, per server | No: content of one server |

## Choices that are not remembered

Each starts from the same value every time; exposing one means adding a setting for its default.

| Choice | Starts from |
|---|---|
| Prompt sent while the agent works: steer or queue | Steer |
| Quality of attached images | Optimized |
| Long lines in the file viewer | Wrapped |
| Usage statistics period | A week |
| Filters of the session list | None |
| Filter of the media gallery | Everything |

## Fixed in the code

Values a user could want to change, today constants:

| Value | Now |
|---|---|
| Lines of a diff before "Show more" (command output has its setting) | 60 |
| Project cards above the sessions | 10 at most |
| Time to undo archiving a session, or a voice transcript | 5 seconds |
| Time before the fast scroll handle hides | 1.5 seconds |
| Longest voice recording | 5 minutes |
| Recent models, and recent folders | 5 each |
| Sessions in the home screen widget | 12 at most |
| How often the app looks for updates | Every 3 hours |

Timeouts, caches, debounces, size limits that protect memory and animation times are left out:
they are not preferences.
