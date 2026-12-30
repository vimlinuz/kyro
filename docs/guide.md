# Customize Kyro

Kyro uses the system wallpaper’s primary color and
wallpaper dimming to choose light or dark text. If Android supplies no color,
Kyro keeps light text. **Home screen → Immersive home** hides both system
bars on Home. Swipe from the screen edge to reveal them temporarily.
**App drawer → Row height → Auto** adapts spacing to the screen and icon size.

Long-press empty space on Home to open settings. Search for an option by name,
then tap the result to open its group. If a feature is off, search can take you to the switch or picker that enables it. Tap an option to choose a value in a
bottom sheet. Sliders preview changes as you drag and save on release. Use the
reset arrow beside a changed preference to restore its default.

**Home screen** previews the clock over the current wallpaper as you change the content position and wallpaper dimming.

**Clock and date** has separate **Home** and **Widgets** tabs. Open **Clock style** to select a stacked or inline clock and set its size, typeface and alignment. Under **Date style**, choose a date preset or enter a pattern such as `EEE, MMM d`. Each tab has its own switches for the clock, date and next alarm. The preview uses an example alarm. The launcher only shows an alarm when Android reports one.

In **Clock and date** and **Music**, open **Widgets → Use Home settings** to link that component. This is off by default. Visibility stays separate. Switch sharing off to recover your saved Widgets settings.

On Home or Widgets, tap the clock
to open alarms, hold it for timers or tap the date to open today in your calendar. Tap **Next alarm** to open the scheduled alarm when its app supports it. Kyro needs no calendar permission.

Under **Home screen → Charging animation**, choose a pulsing **Bolt**, expanding **Ripple** arcs, rising **Flow** dots, a **Breathe** line that expands and contracts or **Rise** chevrons that drift upward. **Charge ring** pulses at the current battery level on the circle. Tap **Preview charging animation** for a short sample. The effect loops just above the navigation area while Home is in focus and Android reports active charging. It stops when charging pauses or finishes, when you leave Home or when system animations are disabled. Choose **Off** (the default) to disable it. Samsung and other manufacturers may still show their own plug-in animation.

**App drawer** previews two visible apps. Each screen
can import its own local TTF or OTF file (up to 16 MB). A new import replaces
that section's previous font.

**Search and history** lets you enable and reorder apps, Android settings, contacts and app actions. Go opens the first visible result. Queries of four or more characters
also match a word or alias with one missing, extra, replaced or swapped letter.
Clear usage history removes Kyro's launch counts and dates, including hidden
apps. Search text is never written to disk.

Open **Setup and permissions** from Kyro settings to revisit first-run setup.
All access is optional. Change the six home gestures in settings. If you
reassign long press, a single tap on empty space opens settings. The alphabet
rail supports either edge, both, or neither. Under **Settings → App drawer → Alphabet rail height**, choose 50–100%. The shorter rail stays centered. At 50%, the same swipe crosses twice as many letters within the rail. Reset to 100% for the original spacing.

Change **Settings → Gestures → Swipe up** to Apps if you prefer the drawer. Android handles swipes starting on the navigation bar itself.

- Change clock size, typeface and alignment, wallpaper dimming, status bar,
  list size and spacing, and haptic feedback (off by default). System colors require Android 12. Android 13 can use themed icon masks. Other icons use grayscale.
- Enable **System settings** (off by default) to include Android settings after two characters.
  Enable contact search to include local contact names. Results are never
  stored. Disable it in setup or revoke Contacts access in Android settings.
- On the widget page, tap **Edit → Add widget** or use **Settings → Widgets → Add widget**.
  Search by app or widget name, then tap a preview row. Android may ask for
  approval or open the app's configuration screen. Kyro reveals the saved widget.
- When Kyro is your default launcher, you can also use **Add widget** from apps that support pinning. Review the preview and provider, then tap **Add widget** to place it on the Widgets page. Android may ask for permission to bind it. Cancel or dismiss the sheet to leave your layout unchanged. If widgets are paused, resume them in **Settings → Widgets** and retry from the app.
- In **Edit**, drag a widget's heading to move it. Drag the corner grip to resize
  along supported axes. For step-by-step adjustments with TalkBack, use the
  actions on the move or resize grip. Use the three-dot menu for
  alignment of narrow widgets, provider settings and removal.
  Tap **Done** or press Back to finish editing.
  Next to the menu, **Stack above** groups a widget with its neighbor. Use Previous and Next to switch
  widgets and Unstack to separate the visible one. Settings → Widgets controls
  spacing, corner radius and opacity for widgets with separate backgrounds.
  Edit mode shows live dimensions and offers provider settings where supported.
  Kyro retries missing providers and keeps widget slots when Android restores IDs.
  You can pause widgets without losing the layout. On Android 11 and
  newer, Kyro offers to pause widgets after a crash or unresponsive session.
- Tap the artwork, title or artist to open the music app for the current session.
  Swipe the artwork or song text left for next or right for previous. Drag the seek bar when
  supported. With multiple sessions, long-press the track to switch players
  or return to Automatic. Music settings can tint
  controls from artwork and hide a paused player after a delay. Both are off
  by default.

## Search prefixes

Start a query with a symbol to search one category. Delete the symbol to return to ordinary search. Under **Search and history**, turn off **Search prefixes** or expand **Choose prefixes** to change individual switches. Disabled symbols are ordinary text. The master switch remembers your choices.

| Example       | Behavior                                                                                                                                                         |
| ------------- | ---------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `@alex`       | Find contacts by name after two characters. Enable Contacts and grant access first.                                                                              |
| `#work`       | Find visible apps with aliases starting with `work`. Assign the same alias to several apps in **Manage apps**. Requires Apps.                                    |
| `/report`     | Choose a folder under **Choose prefixes** first. After two characters, match up to 20 filenames directly in that folder. Use **Forget folder** to revoke access. |
| `>timer 15m`  | Ask the clock app to set a timer. Use s, m or h for up to 24 hours. Also try `>alarm 6:30` (24-hour time) or `>camera`.                                          |
| `=1250 * 12%` | Calculate locally. Tap the answer or press Go to copy it. Supports arithmetic, parentheses and percentages.                                                      |
| `:wifi`       | Search Android settings. Turn on **System settings** first.                                                                                                      |
| `?weather`    | Hand a query to a compatible web search app only on tap or Go. Off by default.                                                                                   |

## Manage apps

In **Settings → Manage apps**, tap **Hide** or **Show**. Hidden apps appear first in this section. Hiding an app only affects Kyro. Tap its name to add comma-separated search aliases, or clear the field to remove them. Android app shortcuts require Kyro to be the default launcher.

With an empty query, search shows up to three recent apps and up to three other apps launched at least twice. Successful launches and shortcuts in Kyro count toward these suggestions.

## App actions

Make Kyro your default launcher and enable **Settings → Search and history → App actions**. Type at least two characters, such as `compose`, to find shortcuts published by visible apps. Tap a result to run it. Use **Move up** to give app actions priority when pressing **Go**. Apps can publish people and chats as shortcuts.

## Notifications

All options in **Settings → Notifications** start off, even if you already granted notification access for music. Tap **Manage notification access** to grant or revoke access. Revoking it also stops music controls.

- Choose **Off**, **Dot** or **Count** independently for the drawer and search. Counts reflect active notifications that Android allows to show badges. Group summaries and ongoing notifications are excluded. An app can combine several unread messages into one alert.
- Turn on **Notifications in app menus**, long-press an app and expand **Notifications**. Tap an alert to open it when the app provides a destination. Enable actions and dismissal separately. Actions requiring text input remain in the system shade.
- On Android 12 or later, enable **Conversation shortcuts** to open chats from supported active notifications. Android controls which shortcuts and profiles are available.

Kyro keeps notification content in memory only while needed. Notification text is excluded from settings backups.

## Backup and restore

Open **Settings → Backup and restore → Save backup** and save the file outside Kyro’s app storage. Keep the file private. It is unencrypted and includes your appearance, gestures, search preferences and widget styling.

Choose **Restore from file** and confirm to replace those preferences. A backup excludes hidden apps, aliases, notification controls, contact and shortcut opt-ins, widget bindings, permissions, usage history and imported font files. After a fresh install, add widgets, import fonts and grant optional permissions again.

## Music layout

Open **Settings → Music** and select **Home** or **Widgets**. Linking the Widgets tab to Home shares layout, colors and gestures. **Show music widget** and **Hide without a session** stay separate. The pause timeout applies to both pages. The preview uses a sample track and works without notification access. To control real playback, grant notification access in **Setup and permissions**.

Choose a **Layout** to start.

- **Minimal** puts the player icon, track details and controls in one row.
- **Compact** is the default. It places controls below album artwork and track details.
- **Standard** adds a seek bar. Drag it when the player supports seeking.
- **Detailed** also shows elapsed and total time.

Choose a **Layout** preset or open **Appearance** to customize artwork, text and colors. Under **Playback controls**, switch the buttons, seek bar and timestamps on or off independently. **Custom** means your combination differs from the four presets. Choosing another preset keeps your gesture, color and visibility preferences. Use **Reset Home music settings** or **Reset Widgets music settings** to restore that page’s defaults.

Under **Settings → Music**, choose **Home** or **Widgets** and open **Gestures**. Assign tap, long press, swipe left and swipe right separately. Each can open the app, switch players, play or pause, skip to either adjacent track or be turned off. Switching players requires multiple sessions. Unassigned swipes remain available for page navigation. The seek bar and transport buttons keep their usual controls.

By default the widget disappears when there’s no session. **Auto-hide → Hide after pause** applies to both pages. Turn off **Show music widget** on both pages to stop listening for playback sessions.

The bar updates roughly once per pixel during playback. Dragging follows your finger directly. With only the times visible, the display updates once per playback second. Hiding both stops periodic progress updates without pausing your music.

### Music visualizer

Open **Settings → Music → Home** or **Widgets** and open **Visualizer → Visualizer style**. It starts off. Choose Equalizer, Waveform, Spectrum, Circular, Dots, Mirror or Minimal. Automatic placement puts Circular around the artwork and Minimal beside the song text. Other styles appear above the controls. If the chosen artwork or text is missing, the visualizer uses a separate row. **Replace seek bar** temporarily hides the seek bar and preserves its setting. Adjust height, sensitivity, intensity and artwork color in the live preview.

Motion is simulated by default. **Audio-reactive mode** uses the device output mix, including other apps, and requests microphone access. Previews always use simulated data. If Android denies access or cannot start the effect, simulated motion continues. Some players may supply silent data. Animation stops on pause, when hidden, in Battery Saver and with system animations disabled. The audio opt-in stays on this device.

## Widgets page

In **Settings → Widgets**, turn off **Show Edit button** to remove the toolbar and reclaim its space. You can still add widgets from Settings. Turn the button back on to move, resize or remove widgets.

Under **Clock and date → Widgets**, the typeface, time format and date format each have a **Follow Home** option. Use these to share just one or two choices while keeping your own clock layout, size and alignment. The next alarm uses the Widgets time format.
