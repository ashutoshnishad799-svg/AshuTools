# Changelog

## 5.0.0 - fourth round (same version)
- **Clock: doodle, redrawn in the NeoGlass style.** Brush-drawn digits, the "HAY / TODAY is" sticker with the smiley, the weekday in a
  tilted pill, the month, and the date in a circle, with the colon as two dots. A widget can not use the app's own fonts (the launcher
  falls back to the system font), so the clock is drawn inside the app with the bundled brush fonts and shown as a picture, sized to the
  widget: resize the widget to make the clock bigger or smaller. The monitor service draws it again at every change of the minute while
  the screen is on, and it is also redrawn when the widget is resized and when the date, time or time zone changes. Light text gives the
  white digits and pale pill of the picture, dark text gives the same design inverted. There is a little room between the words and
  the digits, so nothing touches.
- **Liquid style.** Settings, Appearance, Style: Frost, Glass or Liquid. Liquid is bright, clear glass over a colourful, softly blurred
  glow that drifts: the accent and its two neighbours, a glossy sheen in the corner of every card, a bright rim, and bars that show
  more of the blurred page behind them. It is always dark, like Glass.
- **New tools** in System, Tools: **Logs** (app log and kernel log, filter by level, search, copy, clear), **Wakelocks** (what holds the
  phone awake right now and which app holds it) and **Wi-Fi passwords** (saved networks, shown only on that screen, copied as sensitive).
  They need root and only read from the system, except Clear in Logs, which empties the log buffer.
- **Search** in More and in the side menu: type a word (heat, wifi, volume, reboot) and open any screen at once.

## 5.0.0 - third round of fixes (same version)
- **Glass style, now like MeeTube.** Nearly black, a soft glow of your accent colour in the upper left, thin bright edges on every card,
  white icons on dark glass tiles, a quiet white selection in the bottom bar, the chips and the side menu. The pink and violet
  gradient is gone. Glass is the default look and is always dark. Frost is still there for a light look: Settings, Appearance, Style.
- **Volume panel:** the green tint is gone. It is neutral dark glass now, with thin edges on the sliders.
- **Weather widget:** the place is no longer cut off in a short widget. The cartoon sun, moon and clouds are replaced by clean line icons.
- **New widgets from the picture:** Clock: tilted (big tilted time, circled date) and Battery: glass (percent, and how long until it is
  full or how long it will last). Clock: doodle now has the tilted "Hay, today is" bubble.
- **Device health** (System, Device health): battery health in percent (reported by the battery on Android 14 and newer, else the full
  charge against the new capacity), cycles, capacity in mAh, temperature and voltage; storage life left for UFS and eMMC in steps of ten
  percent with the wear of both types and the status; free space; RAM; an overall number; and a button that copies the report.
  Storage life and some battery files need root, and some phones do not report them.

## 5.0.0 - second round of fixes (same version)
- **Visibility and Network cards** on the app page: the title no longer turns into a column of single letters. A long hint now goes under the title.
- **Widget picker:** Torch, Auto-rotate, Clean RAM and Screen off each show their own picture and name, not the Screen off one.
- **New widgets**
  - **Clock: glass.** Big time, a thin line, the day and the date, in clear glass.
  - **Clock: doodle.** Stacked hours over minutes, "Today is" with the day, the month and a circled date.
  - **Weather.** Temperature, a picture for the sky, the condition and the place. Off until you turn it on in Widgets and tiles.
    You pick a place by name (Open-Meteo, open source, no account) or with "Use my location" (the last known place, named by
    OpenStreetMap). Celsius or Fahrenheit. It refreshes about every half hour, only while it is on.
  - **Music player.** Cover, song, artist, a progress bar and play, back and next. Off until you turn it on. It follows your music app
    through notification access and reads nothing else. Play, back and next also work without it.
  - The Calendar widget was already there.
- **Glass style.** Settings, Appearance, Style: Frost (calm) or Glass (glassmorphism: clear frosted cards over a lively gradient,
  brighter edges, clearer bars and side menu).
- **Volume panel**
  - Sliders answer the finger at once and move smoothly. The volume is set only when the step changes.
  - The full view covers the whole screen, status bar and navigation bar too, as a clear dark glass. The screen behind stays visible,
    blurred where the phone allows it.
  - A tap anywhere outside, or three quiet seconds, and it goes in. The sliders rise one after the other and sink the same way.
  - Medium remembers the view you used last (slider or all volumes). A small button in the corner goes back to the slider.
- The app can now use the internet and read the last known location, but only for the Weather widget and only after you turn it on.

## 5.0.0 - fixes after the first test (same version)
- **Bottom bar** is slim now: one low row, the place you are in is a pill with its name, the other four are plain icons.
  It takes about half the height it did, and the lists end above it.
- **Side menu** has a close button (the cross) and a visible close: the panel slides back out and the dim fades. It is narrower,
  so there is more room to tap outside, and the glass is stronger so the page behind it no longer shows through the text.
- **Quick tools** are no longer on Home by default and are gone from More. You can still add the card from Customize home.
- **Widgets:** the Tools, Tools bar, Screen off, Torch, Auto-rotate and Clean RAM widgets now come first in the Ashutool list of
  the launcher, with a picture each, and Tools and Tools bar can be added with one tap from Widgets and tiles.
- **Volume panel** redrawn like OxygenOS: a tall pill with the white level and the speaker inside, a round "more" button under it,
  and a frosted System volume screen with Media, Ring, Notification and Alarm and a Settings button. Tap the Ring icon to go
  ring, vibrate, silent.
- Cards that scroll under the top buttons fade out softly instead of being cut off.

## 5.0.0 - Frost: the whole interface, new
A new look and a new way around the app. Nothing that worked was taken away, it is only easier to find.
- **Frost design.** One calm surface, one accent colour that you choose, frosted glass. Colour is used only to mean something:
  the accent for what is on, green, amber and red for status. No more rainbow of themes.
- **Every job has its own screen.** Five places in the bottom bar: Home, Apps, System, Battery, More. Each opens a hub, and each
  line in the hub opens a screen of its own, with a back button. Nothing is piled onto one long page any more.
  - **Apps:** All apps (tap an app to get its own page with open, stop, clear cache, clear data, remove, lock, freeze or hide,
    and network), Remove and restore, Cache and data (see how big each cache is, clean one or all), App lock, Hidden apps,
    Firewall, Usage and limits.
  - **System:** CPU (load, every core, CPU on screen), Speed and governor, Heat, Memory, Swap and zRAM, Storage, Tasks, Display, Device.
  - **Battery:** the battery screens as before, plus links to the Power menu and the Live notification.
  - **More:** Games, Calls, Dynamic Island, Volume, Widgets and tiles, Customize home, Appearance, Settings.
- **Make it yours.** Appearance: light, dark or system, pure black for OLED, 8 accent colours (and Mono), glass strength, blur,
  sharp, soft or round corners, comfortable or compact spacing, soft glow or plain background, and a live preview.
  Customize home: choose which cards the home screen shows, put them in your order, and pick up to 8 shortcuts.
- **New: Screen off, Torch and Auto-rotate.** One-tap tools in the Quick tools card, as home screen widgets, as quick settings
  tiles (control center) and as buttons for the tools widgets and the live notification. A Boost widget too.
  Widgets and tiles can be added from the Widgets screen with one tap.
- **New: cache size per app** and a deep clean for every app cache.
- **Side menu** redone: frosted glass, the name has its own line (it no longer breaks into two), and every screen is listed.
- Smoother motion: cards rise in, buttons press, the bottom bar and the numbers move with springs.

## 4.2.3 - 19 widgets, liquid glass, side menu, calmer look
- **19 home screen widgets.** Clock bold, classic and wide (analog, with real numerals, an optional red seconds hand and an optional numbers
  switch), digital tall, stacked and serif, weekday, date card and compact, a month calendar with arrows and today marked, world clock, system stats,
  battery, CPU, RAM, tools grid and tools bar, a quote with your own words, and a photo frame with your own picture.
- **Liquid glass** for widgets: a soft body, a bright sheen, depth and a thin rim, in Clear, Smoke, Light and Teal. Glass is no longer dark and solid.
- **Tool buttons show their state.** Clean RAM says Clearing and then Cleared, Show touches and CPU light up while on, 5G / 4G shows which one.
  The CPU, RAM, battery and stats widgets open their own page in the app. CPU and RAM widgets have their own previews.
- **CPU usage on the side of the screen:** every core with its speed, load and heat, in a see-through panel. It is its own window, so on and off are
  instant from the tile, the widget button and the Widgets page, and it comes back after a restart.
- **Side menu** (the button next to the name): every part of the app with a line about it, opens with a slide.
- **Bottom bar is glass:** on Android 12 and newer it shows a blurred copy of the page behind it. Pages end above it.
- **Inter** is the font of the whole app, subset to what the app uses. Quieter colors, cards rise in when a page opens.
- A widget tap can open the app on a page.
- Stays small: fonts are cut to the used letters, widgets are plain RemoteViews, nothing new runs in the background.

### Also in 4.2.3: CPU readout, fewer tabs, fixes
- **Widgets, now 11.** Five clocks (digital, analog, stacked, date, world with AM/PM), system stats, battery, CPU usage, RAM, a tools grid and a tools bar.
  Every widget asks for its look when you put it on the home screen (and again from Reconfigure): solid, glass, transparent (white or black text),
  gradient, or rainbow that changes color by itself. Hand drawn icons, no emojis. The widget picker now shows real previews.
- **CPU usage on screen.** See-through CPU and temperature text at the top of the screen. One tile, one tool button, one switch. It replaces the old
  CPU window that could crash the notification.
- **Tiles reduced to what a ROM does not have:** CPU usage, Clean RAM, Show touches (now instant), next to 5G / 4G, Sound and Volume. Torch, dark mode,
  refresh rate and animations are gone, every ROM has them.
- **Live notification:** no more rows of zeros while it starts, and a broken log can no longer stop the numbers. Buttons: Clean RAM, CPU, 5G / 4G.
  The CPU notification now has its own switch in Alerts and a Turn off button. (Before, it was switched on by the CPU load line by mistake.)
- **Alerts:** Screen on and off, and Deep sleep and awake, are two separate switches. Stats keep going when charging changes (switch and Reset button).
  Shorter texts.
- **Fewer tabs.** Apps, Lock, Hide and Network are one tab. Battery and Power, CPU and Thermal, Memory, Tasks and Storage, Settings, Display and Device too.
- **New volume panel:** solid, flat, no blur.
- **Removed what the ROM already does:** screen recording and screenshot in the game panel, speed in the status bar, the action log.
- **About:** thanks to Abhijeet (@AGABHIG).
- **Call speaker button** in the game panel uses the Android 12+ call route too.
- **Smaller APK:** only English library strings, no dependency blob, fewer metadata files.


## 4.2.2
- **Fix:** opening the game panel no longer turns the whole app black. Only the panel is dark on a light theme, the rest of the app keeps its theme.
- The game panel is more solid, so what is behind it no longer shows through the text.

## 4.2.1 - simple mode, a new game bar, instant lock question
- **Simple mode** (Settings, Appearance): no colours at all. Flat grey cards, plain icons, pure black or white. It follows dark or light, and the game panel and the island follow it.
- **Calmer icons.** The glossy gradient icons are now flat tiles with one colour and a thin rim.
- **Game bar:** a new default style, Grip (a slim dark glass pill with three dots). On a light theme the bar is black by default and the game panel opens black. Both can still be changed.
- **Instant lock asks.** When you lock an app and the accessibility service is off, a question appears with Turn on, and Ashutool tries to start it at once. The same question appears when the App lock page opens with locked apps and instant lock off.

## 4.2.0 - stays alive, a better notification, fingerprint lock, an optional island
- **Closing the app no longer stops it.** Many phones treat a swipe in the recent apps as a force stop, which ended the notification, the app lock and
  the island, and even took Ashutool out of the accessibility list. A tiny shell loop is now started through root, outside the app: one short check every
  15 seconds, nothing in deep sleep, almost no memory. It starts the monitor service again and puts the accessibility service back (unless you switched it
  off yourself). Switch: Notification > "Keep running after the app is closed". The app is also added to the background allow list at start.
- **Screen on and screen off are right now.** The totals are saved every few seconds and loaded again after a restart, and the time the app was away is filled
  in from the screen events of Android, so a swipe no longer restarts them at zero (which is what showed "screen on 100%"). Each one now also shows the
  **percent of battery it used**, for example "Screen on: 18m 20s - 2%".
- **The new notification.** The title is "Now: 868mA . 38C . 1h 22m left". The state, the level and a clock with the time since you
  unplugged are in the small header ("Discharging . 27%"), and the names in the lines are bold. The processor comes first, then free memory ("Free RAM: 2.1 GB
  out of 6.0 GB"), the frequency and governor, the drain now with the **24 hour** average, active and idle drain, **Screen On and Screen Off with the battery each used**
  ("1h 53m 45s . 10.7% (483 mAh)"), deep sleep and awake. Three styles: **Standard**, **Minimal** (processor, drain, screen) and **Detailed** (every line explained, with
  since unplugged, voltage, power and capacity). A line limit hides the least important lines first, the frequency and governor first, so it fits on every phone.
  A card on the page explains every line.
- **More graphs** in Drain and history: battery used in each hour of the last 24 hours, screen on minutes per hour, CPU load, CPU temperature and RAM use, next to
  the ones that were there. New tiles for the battery used with the screen on and off.
- **App lock:** a plain cover goes up in a few milliseconds before the lock screen is drawn, so the app is never seen. **Fingerprint unlock** (Android 9 and newer)
  with two switches: show it automatically, or show a fingerprint button and ask only when tapped. The PIN or pattern always stays. A new switch decides whether Ashutool
  starts the accessibility service by itself.
- **Accessibility is optional.** "Start accessibility by itself" can be switched off in the Island tab and the lock settings, and a button turns it off at once. When
  you turn it off in the system settings, Ashutool notices and stops turning it back on.
- **The Dynamic Island is off by default** and asks before it is switched on, because an accessibility service that is always on can use more RAM and warm the phone.
  Switching it off stops everything it started and turns the accessibility service off too, when nothing else needs it.
- **Island:** the width can go down to 50. Every slider has a minus and a plus button for one step at a time (hold to keep going). The call bar was redone: a
  round badge with the first letter of the caller, "Incoming call" with a pulse, big Decline and Answer buttons with text, labelled Speaker, Mute and End call, and
  small answer, decline and end buttons right on the bar. New options: calls only in the island (the phone's own call screen stays away) and SMS and chat messages from the island.
- **Mark as game** lists only apps that look like games. **Restore** in the Removed tab works: an app you install is saved before it is removed and its data is kept, and
  when a restore cannot work the reason is shown, with a Forget button.
- **A calmer look.** Smaller corners on cards, chips and buttons, no gloss on buttons, a lighter title. A new Home header. The game panel got icons on its numbers,
  groups with headings and a heat colour.
- Only one launcher icon, Ashutool. The separate "Ashu Games" icon is gone.

## 4.1.0 - banking apps, a notification like the best kernel managers, a busier island
- **Google Pay and banking apps work again.** They refuse to run while any accessibility service is on. Ashutool now switches its own
  accessibility service off through root while Google Pay, PhonePe, Paytm, BHIM or a banking app is in front, and on again when you leave
  (switch: Island > Pause for payment apps). Other apps with an accessibility service, like MT Manager, still have to be switched off by hand.
- **The island starts by itself.** Root now makes sure the accessibility service really runs: it is switched on at start, and if the system
  lists it but never starts it, it is taken out and put back. The monitor checks once a minute and starts it again if the system dropped it.
- **A new live notification**, one line with the battery, the temperature and the current,
  then the drain while the screen is on and off in percent per hour, the screen on and off time with their share, deep sleep and awake, how much of the
  battery the screen used, the time left, and the processor and the memory. Plain text like theirs, so it shows on every ROM. Network speed is gone from it.
- **Notifications blocked?** The notification page says so and offers to allow them. Phones without root are asked for the permission at the first start.
- **Game mode** no longer shows the network speed. The speed in the status bar stays.
- **Island:** a card closes after 3 seconds by default (it was 7), and so do messages. A **glass look** (optional). **Two things at once**: a second thing,
  like music during a call, shows as a small bubble beside the island, tap it to bring it to the front.
- The island tab has switches for all of this.

## 4.0.0 - a smaller, smoother Dynamic Island
- **The APK is much smaller.** The big Dynamic Island that was copied into Ashutool is gone, with everything it needed (about 75,000 lines, nine
  fonts, Hilt, Shizuku). Ashutool has its own small island now, about 1,500 lines.
- **Smooth like Smart Island.** The window never changes size and only the area of the island can be touched (the touchable region of the window),
  so nothing is resized while it moves. The shape grows from one spring value in the layout step, the card has its full size from the first
  frame and is uncovered as the shape grows, the corners and the fades are read at draw time. The open card goes nearly edge to edge.
- **A light colourful edge** on the black shape: Off, Accent, Aurora, Rainbow, Flow, with a strength slider. Three kinds of motion: Bouncy, Smooth, Snappy.
- Shows calls, music and video, charging and low battery, a running recording, sound mode and notifications. Fewer features than Smart Island, by choice.
- The Island tab is Ashutool's own page: a live picture of the island, size and place, motion, what it shows, behaviour and a Try it row.
- The island is drawn by the accessibility service of Ashutool, above the status bar. If the phone does not allow the small touchable area, the
  window is resized to the island as a fallback.
- Credit for Smart Island is in the README and in the About page.

## 3.3.0 - a cleaner Ashutool
- **Home** was redesigned: one big battery card, three numbers (CPU, RAM, heat), a Boost button and a grid of doors to the main places. The quick
  controls card and the island card are gone from it.
- **Easier to use:** the bottom bar has five groups instead of six (Home, Island, Games, Phone, More). Battery, Power and the monitors are together in Phone.
- **Pure black and pure white:** following the system now gives pure black in dark mode and pure white in light mode.
- **Notification:** opened up, the live notification shows two clean columns (a small name over a bigger number) instead of lines of text.
- **Dynamic Island:** the screens of the island have no outside names, version, updates or support pages any more. The credit for the Dynamic Island
  is in the README and in Ashutool's About page.
- **Dynamic Island edge:** a light coloured rim on the island (Off, Accent, Aurora, Rainbow, Flow) with a strength slider, with a live preview in the Island tab.
- The Island tab got simpler: preview, power, status, the edge, eight doors and a few extras.

## 3.2.0 - the island screens in Ashutool style
- The Smart Island screens now wear the look of Ashutool: your theme colours, the frosted glass and the drifting glow behind the screens,
  live with your theme and light or dark mode. Smart Island's own settings and content are unchanged. A switch in the Island tab gives
  Smart Island's own theme back.
- New Island tab: a live picture of the island in your theme, the status of the service, notification access and overlay (tap a red one
  to fix it with root), the island power switch, and twelve doors that open the matching Smart Island page directly (Studio, Position,
  Demo, Colours, Idle widgets, Gestures, Notifications, Shortcuts, Timing, Permissions, Backup, All settings).
- Setup through root now also switches the island's master switch on, which Smart Island keeps off until you switch it on.
- Ashutool extras: "Hide the island in games" (switched off while a game runs, back on after, unless you had turned it off yourself)
  and "Match the island to Ashutool" (the island's music wave, notification dot and tint of the open cards take your accent).
- Changes inside the Smart Island module are listed in smartisland/UPSTREAM.md. The island itself is not changed.

## 3.1.0 - the full Smart Island inside
Made by Ashutosh Nishad, Telegram @ashutosh_07x. Dynamic Island: Smart Island 7.6.0 by Animesh Gupta (agupta07505),
https://github.com/agupta07505/SmartIsland, GNU GPL v3.0.

- The Dynamic Island of Ashutool is now **Smart Island**, the whole app, copied as the module `smartisland/` with its notices
  and a list of the changes (`smartisland/UPSTREAM.md`). It replaces the small island Ashutool had.
- The Island tab switches it on and off, shows its status (island, notification access, overlay permission), opens its full
  settings screen and sets it up through root: accessibility, notification access, overlay, sensitive notification text,
  Bluetooth, background running and the optional permissions. It is set up once by itself on the first start.
- The Island switch on the Home page and in the game panel switch the same island.
- Credit card for Smart Island in the Island tab and in About.
- Build: Android Gradle Plugin 9.1.1, Gradle 9.7.1, Kotlin 2.3.21, Compose 2026.02, Hilt 2.60.1, compileSdk 36 (the toolchain of Smart Island).
  Ashutool's own Application class is now the Hilt application.
- New permissions come with the module (internet for the weather widget and the update check of Smart Island, location, calendar, and others, see its manifest).

## 3.0.0 - redesign, Dynamic Island, sound controls
Made by Ashutosh Nishad, Telegram @ashutosh_07x

### New look
- The whole design system was redone: Nebula is the default theme (dark and light, following the system), larger and
  clearer glass cards with light on the top edge, a floating glass navigation bar whose current tab opens into a lit pill
  with a spring, bigger page titles, rounder buttons. Two new themes: Liquid and Gold. The animated background is on by
  default and only runs while the app is open.
- The bottom bar now has Home, Monitor, Island, Games, Power and More. Tools and Settings moved into More.
- Home: Quick controls (5G / 4G, Sound, Volume) and the Dynamic Island switch are at the top.

### Dynamic Island (new, Island tab)
- A shape at the top of the screen that works over every app, in games and over full screen video.
- Shows: calls (caller name, timer, Answer, Decline, Speaker, Mute, End), music and video from any player (YouTube,
  Spotify, browsers and so on, with cover, progress, previous, play, next), charging, fully charged and low battery,
  screen recording (timer, stop), sound mode changes, 5G / 4G changes, new notifications, and "Reels blocked".
- Two things at once: the more important one is the big shape and the other is a small bubble beside it. Tap the
  bubble and it opens while the old one becomes the bubble, with a spring animation. Tap the big shape to open it,
  swipe up to close, press and hold to open the app.
- Eight themes (Classic, Glass, Aurora, Neon, Sunset, Ocean, Mint, Light), edge effects (None, Glow, Pulse, Sweep,
  Rainbow), four shapes (Pill, Notch, Squircle, Tab), roundness, four animation feels (Bouncy, Smooth, Snappy, Elastic),
  overall size, width, height, distance from the top, left and right, opacity, how long it stays open, and a switch for
  each thing it shows. Everything applies live. Try buttons show a message, charging, 5G, and two at once.
- The window is always exactly as big as the island, so the empty space around it never blocks a touch. It grows before
  the island grows and shrinks after the island shrank.
- Nothing runs while the screen is off.

### Quick settings tiles
- Only three tiles now: 5G / 4G, Sound and Volume. The other tiles (Mobile data, Wi-Fi, Bluetooth, Airplane,
  Location, Dark mode, Show touches, No animations, Stay awake, Battery saver, Game bar, FPS, Screen record and
  Floating apps) were removed. Android has its own for most of them, and the game panel keeps the game ones.
- 5G / 4G is fast now. Before, every tap started a new Java process as root twice, once to read and once to write.
  Now one root process stays running and answers in a few milliseconds. The tile draws the new state the moment you tap,
  sends the change in order with any other taps, and never repaints an old answer over it. The state is remembered, so
  the tile is right as soon as the panel opens. The picture on the tile is now "5G" or "4G", not a signal icon.
- Sound: one tile for ring, vibrate and silent. One tap goes to the next. A bell for ring, a bell with a cross for
  silent, a vibrating phone for vibrate. It uses the audio service directly, so it is instant. Do Not Disturb access
  for silent is granted through root when the system asks.
- Volume: opens the Ashutool volume panel. It can be Small (one slider), Medium (media, ring, alarm) or Big
  (larger, more sliders), on the left or the right, with a ring mode button, and it closes by itself.

### Game sidebar
- Floating windows and the app shelf are removed completely, in games and outside, with their settings, their tile,
  the freeform system switches and the code behind them.
- The panel is new: glass that follows the theme, live numbers in chips, a profile switch, and more tools: 5G / 4G,
  Sound, Volume panel and Dynamic Island, next to DND, Popups, FPS, Clear RAM, Shot, Record and Touches.
  Panel size Small, Normal or Large. New handle style: Gradient. Optional real blur on Android 12 and newer.

### Reels and Shorts blocker
- It could block before the limit was really used. Fixed: a Reels view only counts when it is really on screen and
  large (pages the app loads in advance and the small Shorts shelf in the home feed no longer count), the window in
  front must be the app, time only counts from one look to the next while Reels stays open (the first look after
  you open it adds nothing, a gap over 4 seconds starts a new stretch), and a check every 2 seconds keeps the count
  and the limit exact even when the app sends no events. Blocking shows a short message on the island.

### Battery notification
- New lines: Idle drain (average milliamps while the screen is off, percent per hour and deep sleep), screen on and
  off time with the charge used since unplugging, active drain (optional), time left or time to full, and power in
  watts. Each has its own switch in Alerts.

## 2.1.0 - stability, tiles and battery pages
Made by Ashutosh Nishad, Telegram @ashutosh_07x

### Floating windows
- The reason an app opened full screen instead of in a window: the three system switches that allow floating
  windows were only turned on by a manual button. Ashutool now turns them on by itself when it starts (outside any
  game) and again before every window. If the first try gives a full screen task it tries once more.
- A window is only moved or resized when the system really made it floating. A task without a mode is no longer
  guessed to be floating (before Android 12 the old guess is kept).
- The screen rotation lock is only used inside a game, where it is needed. The orientation-request override that
  could restart the system UI layout was removed. A bar only gives back a lock it made itself.
- Full screen no longer slides under the status bar. The buttons and the window stay below it, and above the
  navigation buttons when those are used. The same limit applies to moving, sizes and snapping.
- Drag a window down over the round target at the bottom to close it. The target shows only while moving.
- A bar whose app was closed from recents is cleared and the window is made again on the next tap.
- Opening no longer makes the caller wait 1.5 seconds, and the window check is lighter on the system:
  every 6 seconds instead of 4, and the second and third activity manager views are only read when the first finds nothing.
- The default place is now really the right side, as the notes always said.
- If the system UI restarts after a window was opened, the crash part of the log is kept. Copy it from Windows and
  apps, or from About. It shows what a ROM dislikes.

### Quick settings tiles
- A tile is never greyed out because a read failed. An unknown state shows as off and a tap still tries.
- 5G / 4G: the answer "OK" is now found on any line, a warning line printed before it used to turn a success into
  a failure. What the phone said is in Copy debug info.
- New tiles: Mobile data, Wi-Fi, Bluetooth, Airplane, Location, Dark mode, Show touches, No animations,
  Stay awake, Battery saver, Game bar, FPS meter, Screen record. The Home cards use the same list.

### Background
- The call name listener is only enabled while a game is in front (or everywhere if call banners outside games are
  on). The rest of the time the system does not bind it at all.
- Background sampling is slower when nobody looks: 20 seconds, or 30 when nothing needs fresh numbers.
  The notification refreshes every 20 seconds unless the app or the game panel is open.
- Icon pictures are let go when the app goes out of sight.

### Battery
- Ongoing: time since unplug or plug, used percent and milliamp hours, screen on, screen off, deep sleep and held
  awake, a time split bar and an estimate of the time left.
- Electric current: live value, power and voltage, a chart for 1 minute up to 6 hours, average, lowest, highest.
- Temperature alarm: hot and cold limits of your choice, off by default.

### Look
- Six groups in the bottom bar (Home, Monitor, Games, Power, Tools, Settings) instead of nineteen tabs,
  with small tabs for the pages inside a group. The group remembers its last page.

## 2.0.0 - first stable open source release
Made by Ashutosh Nishad, Telegram @ashutosh_07x

### New
- Nebula, a new default look: deep violet and indigo with soft pink and blue light behind frosted glass,
  with a light version. The older themes are still there.
- Floating windows from the game panel open on the right side by default (left or centre can be chosen under
  Windows and apps) and come with a small control pill: drag it to move the window, full screen and back, close,
  and a More menu with Mini, Medium and Large sizes, snap to a side, sound off, lock position and screenshot.
  If a ROM does not allow moving windows the pill still shows the buttons that do not need it. The window is placed
  twice, a moment apart, because some apps put it back, and Android's launch bounds are tried as a last resort.
- Backup and restore of settings to a JSON file. Passwords, PINs and the vault code are never included.
- About page with the author, licence, open source libraries, copy debug info and copy last crash.
- Crash log that keeps the last crash so it can be sent with a bug report.
- Build integrity check: official, community or modified build.

### Floating windows, made steady
- One gate for every system command, so opening, moving, closing and minimising never run into each other.
- Each window has a state (open, bubble, closing) and every action checks it first. Opening an app twice quickly,
  closing while it opens, or dragging while it closes can no longer leave a bar behind.
- Open any time, in a game or not: the Floating apps tile in the quick settings panel, and the Floating apps card on Home.
- Minimise a window to a round bubble on the screen edge, tap it to bring the window back, drag it along the edge.
- Resize shows an outline and the window changes once when you let go. Moving is sent in small steps.
- A window opened again comes to the front, the window number is refreshed every few seconds, and a bar whose window
  is gone removes itself. Close all closes every window.
- An error inside the window code is written down and never closes the app.

### Added after the first tests
- Floating windows now look like a small desktop window: tiny red buttons on top (close, full screen, mini, more),
  a drag bar under the window and a size grip in the corner, all with animations. The window opens where you left
  it last time. More has sizes, snap left and right, centre, mute the app, lock the position and a screenshot.
- Game panel is smaller and tidier, with icon buttons and a three way profile: Standard, Performance, Battery saver.
- FPS meter: a small see-through FPS and speed readout in a corner while you play, switched on from the panel.
- Network speed in the status bar (optional, off by default), not in the notification panel.
- 5G / 4G toggle in the app and as a quick settings tile.
- Quick toggles on Home: mobile data, Wi-Fi, airplane, show touches, no animations, stay awake, battery saver, auto rotate.
- The call banner shows the name of the caller.
- Nothing in game mode switches on by itself any more. Do not disturb, popups and the profile are off until you choose them.
- Pure black is the default theme in dark mode, pure white in light mode. Nebula is still in the list.

### Fixes after the first tests
- The screen no longer turns while a floating window is open. A portrait app in a window over a landscape game made
  the system turn the screen back and forth and the whole screen broke. The screen is now locked in the direction it
  had before the app starts, and apps cannot decide the direction. When the last window closes, your own rotation
  settings are put back, and after a crash they are restored on the next start.
- Removed the rotation tile from the game panel, the auto rotate quick toggle and all rotation handling of windows.
- Resizing a window with the corner grip is sent to the system less often, because each size change makes some
  apps rebuild their screen. A window is never started a second time to place it.
- Floating windows could move the wrong task, even the launcher, because the task id was read from the first # number
  on a line, which can be a position in the recents list. The id is now read only after "Task{hash #", only floating
  tasks are ever moved, and home and recents tasks are never touched. Reset windows on the Windows page puts the
  home screen back in full screen.
- The game bar and the readout stay while a floating window is open over the game, and go when a launcher shows.
- Window places are kept per screen direction, and windows move to the right place when the screen turns.
- The FPS readout sits below the status bar, and FPS is read from the display driver on Qualcomm phones.
- 5G switch finds the phone service methods by name and says what the phone offers when it cannot change it.
- Reels blocker no longer blocks when its switch is off.
- App lock cover is fully hidden, nothing behind it shows through.
- The dark strips at the two ends of the bottom bar are gone.

### Games
- The game bar now shows in every game and stays: it comes back after a call, a store popup, screen off and on,
  and a rotation. It cannot be swiped away any more, only moved.
- Better game detection, a Game bar check card with a Test bar button, and one tap Mark as game.
- Call banner and floating call controls only appear while a game is open. Speaker, mute and end are also in
  the game panel during a call.
- The floating call controls no longer shake or disappear when dragged.

### Fixes
- Screen time and app limits are counted from the usage events, one day at a time. Today is only today.
- App limits hide built in system parts unless Show system apps is on.
- Thermal page: sensors that report in tenths of a degree, and zones that are not temperatures, no longer show
  values like 398 degrees. CPU temperature uses the hottest CPU sensor.
- Game mode restores the heads-up notification setting you had before.

### Battery use of Ashutool itself
- In the background the monitor samples every 10 seconds and reads only the CPU thermal sensors.
- The game watch sleeps completely outside games.

### Release
- Release builds are shrunk and renamed with R8.
- Licence: GNU GPL v3.0 or later with attribution terms, see LICENSE and NOTICE.
