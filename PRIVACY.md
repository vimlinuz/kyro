# Kyro privacy policy

Effective 30 December 2026

Kyro works offline. Its Android app has no Internet permission, analytics SDK, advertising SDK or remote crash reporter. Kyro does not operate an account service or transmit your data to the developer.

## What stays on the device

Kyro stores preferences, hidden app IDs, aliases, widget layout and bindings, imported fonts, and the count and last time of launches through Kyro. Clear launch history in **Search and history**. Manage hidden apps and aliases in **Manage apps**. Hiding an app filters Kyro’s lists and search, including app shortcuts. It does not lock or uninstall the app.

Search queries, contact results, notification contents, shortcuts and media metadata are used in memory. Kyro does not write them to its settings, files, analytics or logs. Android, your keyboard and other apps have their own data practices. The launcher reads Android’s recent process exit reasons on supported devices to offer local recovery.

## Optional access

- **Audio-reactive visualizer** is off by default. Android requires microphone permission and the install-time audio settings permission for the output mix. Kyro uses Android’s Visualizer effect to read low-resolution waveform or frequency data from device playback, which can include other apps. It does not open the microphone, store audio or transmit samples. Visualization stops when the widget is hidden or playback pauses. Previews use simulated data.
- **Contacts** allows local matching by name. Regular search and the `@` prefix have independent switches and share Android’s Contacts permission. Selecting a result opens the system contact viewer.
- **File search** reads names and metadata directly inside the folder you select. The provider may be a cloud service. Kyro saves the folder URI locally and grants the viewer read access to a selected file. Use **Forget folder** to release folder access.
- **Web search** is off by default. Only tapping a web result or pressing Go hands the query to another app. That app may send it online. Calculator results enter the system clipboard only when selected.
- **Notification access** lets Kyro control compatible media sessions. Android grants broad access to notifications. Indicators, previews, conversation shortcuts, actions and dismissal have separate controls and start off. Kyro excludes secret notifications, ongoing entries and group summaries. Private notifications may appear on an unlocked phone when previews are enabled. Actions run only when tapped, through the issuing app’s Android intent.
- **Kyro gestures** uses Android accessibility global actions for Recents, notifications and locking. The service does not request window content or accessibility events.
- **Default Home** allows Android to provide launcher shortcuts and accessible profiles. Kyro checks profile availability and ignores locked or paused profiles when discovering apps. Android and your administrator determine what is available.
- **Widget binding** allows the widgets you choose to appear on the widget page. Providers control their own data, network access and actions.

Kyro uses the install-time vibration permission for short touch pulses on phones without a working system tick. Turn feedback off in **Gestures → Haptic feedback** or in Android touch settings.

Revoke optional access in Android settings. Kyro also declares the install-time alarm permission for compatibility with alarm and timer screens. Clock gestures open those screens. Kyro queries launchable activities and uses Android’s wallpaper, calendar and media APIs. It does not request broad file access, calendar access, usage statistics or a list of every installed package.

## Backups and deletion

Kyro disables standard Android app backup. Manual settings exports are unencrypted and go to the document provider you choose, which can be a cloud service. Current exports omit app IDs, aliases, history, contacts, notifications, privacy opt-ins, folder access, widget IDs and fonts. Older exports may contain hidden apps and aliases. Delete old files yourself. Clearing app storage or uninstalling removes Kyro’s local settings and layout. It does not remove exported documents or data held by other apps.

Report privacy issues through the [project repository](https://github.com/vimlinuz/kyro). Avoid posting personal screenshots, notifications or exported preferences.
