# Kyro configuration guide

**Long-press empty space on Home to open Kyro settings.** If you assigned long press to another action, tap empty space once instead. Swipe left or right to close settings and return Home. All paths below start in Kyro settings unless they mention Android.

See the [release history](../CHANGELOG.md) or [installation instructions](../README.md#install) to get started.

| I want to… | Where to start |
| --- | --- |
| Make Kyro my default launcher or grant access | [Setup and permissions](#setup-and-permissions) |
| Swipe up for apps or change a shortcut | [Gestures](#gestures) |
| Move the clock, dim the wallpaper or show a charging effect | [Home screen](#home-screen) |
| Change the time, date, font or alarm display | [Clock and date](#clock-and-date) |
| Adjust app rows or the alphabet rail | [App drawer](#app-drawer) |
| Hide an app or give it another search name | [Manage apps](#manage-apps) |
| Choose what appears first when I search | [Search and history](#search-and-history) |
| Search files, calculate or look up contacts on demand | [Search prefixes](#search-prefixes) |
| Add, resize or stack widgets | [Widgets page](#widgets-page) |
| Set up playback controls or a visualizer | [Music layout](#music-layout) |
| Show badges or read alerts in app menus | [Notifications](#notifications) |
| Move settings to another device | [Backup and restore](#backup-and-restore) |

Type an option name in the settings search field and tap a result to open its group. If the option depends on another setting, Kyro takes you to that control first. Sliders preview changes as you drag and save when you release. Tap the reset arrow next to a changed setting to restore its default.

## Setup and permissions

1. [Install Kyro](../README.md#install) and open it from your current launcher.
2. Open **Setup and permissions → Choose default launcher** and select **Kyro**. You can try Kyro before this step. Making it your default enables Android app shortcuts and widget pinning from other apps.
3. Press Home to check that Kyro opens. To switch back, select your previous launcher in Android’s default home app settings.

You can revisit **Setup and permissions** at any time. Each of these choices is optional.

| Control | When to use it |
| --- | --- |
| **Gesture access** | In Android Accessibility, select **Kyro gestures** under installed services and enable it for Recents, opening notifications and screen lock. |
| **Notification access** | Allow Kyro to control playback or display notification details. [Badges and previews](#notifications) have separate switches. |
| **Add contacts to regular search** | Grant Contacts access to include local names when typing without a prefix. For occasional lookups, use [`@` search](#search-prefixes) instead. |

Use Android settings to revoke permissions. Removing contacts from regular search leaves the separate `@` switch unchanged. See the [privacy policy](../PRIVACY.md) for details.

## Gestures

To open the drawer with a swipe, choose **Gestures → Swipe up → Apps**. Return Home and swipe up from above the navigation bar. Android handles swipes that start on the bar itself.

| Home gesture | Default action |
| --- | --- |
| Swipe up | Open Recents |
| Swipe down | Open notifications |
| Swipe left | Search |
| Swipe right | Open Widgets |
| Double tap empty space | Lock the screen |
| Long press empty space | Open settings |

Change any of these assignments under **Gestures**. You can also enable haptic feedback here. It starts off. If Recents, notifications or lock do nothing, check **Setup and permissions → Gesture access**.

## Home screen

Open **Home screen** and watch the wallpaper preview as you adjust these options.

- **Content position** moves the Home content vertically. Choose **Upper** to move it a little above center or **Top** to move it farther up.
- **Wallpaper dimming** starts at 64%. Increase it to darken a busy wallpaper. Kyro uses the wallpaper’s primary color and dimming to choose text contrast. Text stays light if Android supplies no color.
- Turn off **Show status bar** to hide the top bar. **Immersive home** hides both system bars on Home. Swipe from a screen edge to reveal them temporarily.
- On Android 12 or later, enable **System accent color** to use Android’s accent.

### Charging animation

1. Open **Home screen → Charging animation**. Choose **Bolt**, **Charge ring**, **Ripple**, **Flow**, **Breathe** or **Rise**. The ring pulses at your current battery level.
2. Adjust **Charging animation size** from 50% to 150% and tap **Preview charging animation**.
3. Return Home while the phone is actively charging. The effect loops above the navigation area until charging pauses or finishes, or you leave Home.

System animations must be enabled. Choose **Off** to restore the default. Your phone may still show its own plug-in animation.

## Clock and date

1. Open **Clock and date** and select **Home** or **Widgets**. Set **Show clock**, **Show date** and **Next alarm** independently for that page.
2. Open **Clock style → Clock layout**. Choose **Inline** for one line or **Stacked** for hours above minutes. Adjust size, typeface and alignment in the same group.
3. For time format, use **24-hour clock** on Home or **Time format** on Widgets. The next alarm uses that page’s format.
4. Open **Date style → Date format** to pick a preset, or open **Custom date format** to enter a pattern. For example, `EEE, MMM d` gives *Mon, Jan 5* in English. Use `yyyy-MM-dd` for *2026-01-05*.

The preview uses an example alarm. To check the real display, set an alarm in your clock app. Kyro shows it when Android reports it. Tap the clock for alarms, hold it for timers or tap the date to open today in your calendar. Tap the alarm to open it if its app supports that action.

### Match the two pages

Under **Clock and date → Widgets**, enable **Use Home settings** to share the clock style and formats. Visibility stays independent. Turn sharing off to recover your previous Widgets choices.

For a smaller Widgets clock with the same font, leave sharing off, select **Clock style → Clock typeface → Follow Home** and adjust **Clock size**. **Time format** and **Date format** also offer **Follow Home**.

### Import a font

Open **Clock and date → Home → Clock style**, **Clock and date → Widgets → Clock style** or **App drawer**. Tap **Import font** and select a local TTF or OTF file up to 16 MB. A new import replaces the previous font for that section. Turn off **Use Home settings** before styling the Widgets clock separately.

## App drawer

Drag along either side edge of Home to jump to a letter. Under **App drawer**, use the two-app preview to check **Icon size**, **App label size** and **App typeface**. **Row height → Auto** adapts to the screen and icon size. Choose a fixed height for consistent spacing. Android 13 and later also offer **Use themed icon masks**.

<p align="center">
  <img src="screenshots/app-selection-swipe.png" width="32%" alt="The letter M appears while dragging along the alphabet rail">
  <img src="screenshots/app-drawer.png" width="32%" alt="The app drawer shows YT Music under Y">
</p>

To reach more letters with a shorter swipe, set **Alphabet edge** to **Left**, **Right** or **Both**, then reduce **Alphabet rail height**. At 50%, the rail stays centered and the same drag covers twice as many letters as at 100%. If you turn the edge **Off**, assign [a gesture to Apps](#gestures) for drawer access.

## Manage apps

- Open **Manage apps** and tap **Hide** beside an app. To bring it back, find it at the top of the list and tap **Show**. Hiding only affects Kyro.
- Tap an app’s name and enter comma-separated aliases such as `mail, inbox`. Search for either name to find the app. Clear the field to remove its aliases.

## Search and history

Swipe left on Home with the default gestures. **Go** opens the first visible result. To change which matches come first, open **Search and history → Search providers**, enable the categories you want and tap the up arrow beside a provider to change their order.

- **Apps** matches names and aliases. From four characters onward, Kyro can match a word or alias with one missing, extra, replaced or swapped letter.
- **System settings** starts off. Turn it on and type at least two characters to find Android settings.
- **Contacts** includes local names with permission. Leave it off if you only want contacts when you type `@`.
- **App actions** finds [shortcuts published by apps](#app-actions).

Before you type, Kyro shows up to three recent apps and up to three other apps launched at least twice. Successful app and shortcut launches in Kyro count. Use **Search and history → Clear usage history** to erase launch counts and dates, including those for hidden apps. Kyro never saves search queries to disk.

### Search prefixes

Type a prefix or tap the icon at the start of the search bar to choose an enabled mode. Switching modes keeps your query. Choose **Regular search** or delete the prefix to go back.

Try typing `=12+34` to see the result. Tap **46 · Copy** to copy it.

Under **Search and history**, turn off **Search prefixes** or expand **Choose prefixes** to change individual switches. Disabled symbols are ordinary text. The master switch remembers your choices.

| Example       | Behavior                                                                                                                                                         |
| ------------- | ---------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `@alex`       | Find contacts after two characters. Grant access when prompted. Leave Contacts off under Search providers for `@` only.                                            |
| `/report`     | Choose a folder under **Choose prefixes** first. After two characters, match up to 20 filenames directly in that folder. Use **Forget folder** to revoke access. |
| `=1250 * 12%` | Calculate locally. Tap the answer or press Go to copy it. Supports arithmetic, parentheses and percentages.                                                      |
| `:wifi`       | Search Android settings even when **System settings** is off under Search providers.                                                                             |
| `?weather`    | Hand a query to a compatible web search app only on tap or Go. Off by default.                                                                                   |

### App actions

Make Kyro your default launcher and enable **Settings → Search and history → App actions**. Type at least two characters, such as `compose`, to find shortcuts published by visible apps. Tap a result to run it. Tap the up arrow beside **App actions** to give app actions priority when pressing **Go**. Apps can publish people and chats as shortcuts.

## Widgets page

Swipe right from Home to open Widgets and left to return. For the built-in clock or player, use the **Widgets** tab in [Clock and date](#clock-and-date) or [Music](#music-layout).

### Add an Android widget

1. Tap **Edit → Add widget** on the Widgets page or open **Widgets → Add widget** in settings.
2. Search by app or widget name and tap a preview row.
3. Approve the request or complete the app’s configuration if prompted. Kyro brings the saved widget into view.

If Kyro is your default launcher, you can also choose **Add widget** in apps that support pinning. Review the provider and preview, then tap **Add widget** to confirm. Dismiss the sheet to cancel.

### Arrange widgets

Tap **Edit** on the Widgets page. If the toolbar is missing, enable **Widgets → Show Edit button** in settings.

| Task | What to do in Edit mode |
| --- | --- |
| Move | Drag the widget heading to its new position. |
| Resize | Drag the corner grip and check the live dimensions. The app determines which directions are supported. With TalkBack, use the move or resize grip actions for small adjustments. |
| Stack | Move two widgets next to each other. Tap **Stack above** on the lower widget. Use **Previous** and **Next** to switch, or **Unstack** to separate the visible widget. |
| Align, configure or remove | Open the three-dot menu. Alignment is available for narrow widgets. Some providers also offer their own settings. |

Tap **Done** or press Back to finish. In **Widgets** settings, adjust **Widget spacing**, **Corner radius** and **Background opacity**. Opacity applies to widgets with separate backgrounds.

### Pause or resume widgets

Enable **Widgets → Pause Android widgets** to keep the layout while widgets are paused. On Android 11 and later, Kyro may offer this after a crash or unresponsive session. Turn the switch off to resume, then retry any pinning request from the original app.

## Music layout

1. Open **Setup and permissions → Notification access** and allow Kyro. You can preview a sample track without access.
2. Start playback in a music app. In **Music**, select **Home** or **Widgets** and enable **Show music widget**.
3. Choose a **Layout** and return to the selected page to test it.

- **Minimal** puts the player icon, track details and controls in one row.
- **Compact** is the default. It places controls below album artwork and track details.
- **Standard** adds a seek bar. Drag it when the player supports seeking.
- **Detailed** also shows elapsed and total time.

Open **Appearance** to customize artwork, text and colors. Under **Playback controls**, switch the buttons, seek bar and timestamps on or off independently. **Custom** means your combination differs from the four presets. Choosing another preset keeps your gesture, color and visibility preferences. Use **Reset Home music settings** or **Reset Widgets music settings** to restore that page’s defaults.

### Share settings or hide the player

- Enable **Music → Widgets → Use Home settings** to share layout, colors and gestures. Turn it off to recover your Widgets choices. Sharing starts off.
- **Show music widget** and **Hide without a session** apply separately to each page. By default the player disappears without a session. Disable **Show music widget** on both pages to stop listening for sessions.
- **Auto-hide → Hide after pause (both pages)** starts at **Never**. Choose a delay to hide paused playback.

### Change playback gestures

Tap the artwork, title or artist to open the player. Swipe left on artwork or song text for the next track, or right for the previous one. With multiple sessions, hold the track to choose a player or return to **Automatic**.

Under **Settings → Music**, choose **Home** or **Widgets** and open **Gestures**. Assign tap, long press, swipe left and swipe right separately. Each can open the app, switch players, play or pause, skip to either adjacent track or be turned off. Switching players requires multiple sessions. Unassigned swipes remain available for page navigation. The seek bar and transport buttons keep their usual controls.

### Music visualizer

In **Music**, select **Home** or **Widgets**, then open **Visualizer → Visualizer style**. It starts off. Choose Equalizer, Waveform, Spectrum, Circular, Dots, Mirror or Minimal. Automatic placement puts Circular around the artwork and Minimal beside the song text. Other styles appear above the controls. If the chosen artwork or text is missing, the visualizer uses a separate row. **Replace seek bar** temporarily hides the seek bar and preserves its setting. Adjust height, sensitivity, intensity and artwork color in the live preview.

Motion is simulated by default. **Audio-reactive mode** uses the device output mix, including other apps, and requests microphone access. Previews always use simulated data. If Android denies access or cannot start the effect, simulated motion continues. Some players may supply silent data. Animation stops on pause, when hidden, in Battery Saver and with system animations disabled. The audio opt-in stays on this device.

## Notifications

All options in **Settings → Notifications** start off, even if you already granted notification access for music. Tap **Manage notification access** to grant or revoke access. Revoking it also stops music controls.

- Choose **Off**, **Dot** or **Count** independently for the drawer and search. Counts reflect active notifications that Android allows to show badges. Group summaries and ongoing notifications are excluded. An app can combine several unread messages into one alert.
- Turn on **Notifications in app menus**, long-press an app and expand **Notifications**. Tap an alert to open it when the app provides a destination. Enable **Show notification actions** and **Allow dismissal** separately. Actions requiring text input remain in the system shade.
- On Android 12 or later, enable **Conversation shortcuts** to open chats from supported active notifications. Android controls which shortcuts and profiles are available.

Kyro keeps notification content in memory only while needed. Notification text is excluded from settings backups.

## Backup and restore

1. Open **Backup and restore → Save backup**. Save the file outside Kyro’s app storage and transfer it privately. **The file is unencrypted.**
2. On the destination device, open **Backup and restore → Restore from file**. Select the file and confirm. This replaces appearance, gesture, search and widget styling preferences. Save a backup of the destination settings first if you want to undo the change.
3. After a fresh install, add Android widgets again, import local fonts and grant optional permissions. Reconfigure hidden apps, aliases, notification controls, contact search and app actions.

Backups exclude widget bindings, imported font files, permissions, hidden apps, aliases, notification controls and content, contact and shortcut opt-ins, visualizer audio consent and usage history.
