# Changelog

Release notes for eOr, newest first. APK downloads live on the [GitHub Releases](https://github.com/keweis2/eOr/releases) page.

Both `full` and `lite` APKs are signed with the same key across releases, so you can always update in place without losing anything. The `lite` build is for low-power handhelds / weak chipsets (RG DS RK3568 and similar); `full` is for everything else.

---

## 4.0.0 — New Year, New eOr

**eOr 4.0 gives Home and Settings a softer, friendlier look, adds search across your whole library, and makes Save Sync more dependable.**

### A new look

- **New Home tabs and system cards.** Both are soft and rounded, and take their color from your background. System cards show a large icon, and only the selected tab shows its name. On two-screen devices the tabs sit beside the top buttons ([#185](https://github.com/keweis2/eOr/pull/185), [#192](https://github.com/keweis2/eOr/pull/192), [#193](https://github.com/keweis2/eOr/pull/193), [#195](https://github.com/keweis2/eOr/pull/195)).
- **41 better system icons,** so eOr's own icons and the icon pack now share one style ([#196](https://github.com/keweis2/eOr/pull/196)).
- **Game pages match the box art.** The page and its Play button take their colors from the cover ([#183](https://github.com/keweis2/eOr/pull/183)).
- **Sounds, vibration and a welcome back.** eOr now has soft menu sounds, a small buzz on Play and Favorite, and a card with your play time when you return from a game. Each has its own switch in Settings ([#183](https://github.com/keweis2/eOr/pull/183)).
- **Artwork that floats.** On two-screen devices, the pictures on the artwork screen are smaller, and in the full build they float gently in 3D. The lite build and the **Reduce effects** setting keep them still ([#201](https://github.com/keweis2/eOr/pull/201)).
- **A matching artwork screen.** On two-screen devices, Favorites, Recent, Apps, Achievements and Friends now have pictures in the same style as the new Settings ([#217](https://github.com/keweis2/eOr/pull/217)).
- **Colors that fade in.** On two-screen devices, opening a game fades its colors in on the artwork screen, and they fade out when you go back ([#223](https://github.com/keweis2/eOr/pull/223)).
- **Readable titles in dark mode.** On two-screen devices, the game title under the covers on the artwork screen is no longer black on a dark background ([#224](https://github.com/keweis2/eOr/pull/224)).
- **Now Playing fits every cover.** On two-screen devices, wide and square covers no longer sit on top of the title and timer ([#221](https://github.com/keweis2/eOr/pull/221)).
- **One card color everywhere.** The cards in Apps, Achievements and Friends now share one color that matches the background. The theme editor therefore no longer has a card color choice. Your saved themes keep working ([#218](https://github.com/keweis2/eOr/pull/218), [#219](https://github.com/keweis2/eOr/pull/219), [#222](https://github.com/keweis2/eOr/pull/222)).
- **A tidier Apps tab.** All app cards have the same size. On two-screen devices, the app list shows only on the Home screen ([#218](https://github.com/keweis2/eOr/pull/218)).
- **Apps open where your games do.** On two-screen devices, the setting for the games' screen now covers apps too and is called **Open games and apps on**. Unless you chose the menu screen, apps now open on the artwork screen ([#226](https://github.com/keweis2/eOr/pull/226)).

### Easier to use

- **Search all your games.** Press **X** on Home or in a game list, or tap the magnifier. Typing needs the touch screen or a keyboard ([#185](https://github.com/keweis2/eOr/pull/185)).
- **Home remembers where you were.** Coming back from a game or a system, by button or by touch, returns you to the system you came from. The system list also loops: after the last system comes the first ([#200](https://github.com/keweis2/eOr/pull/200)).
- **Simpler Settings.** Eight big cards on one screen lead to short pages, and all of it works with a controller. No option was removed, and your choices are kept ([#197](https://github.com/keweis2/eOr/pull/197)).
- **Smooth grid scrolling.** Holding a direction now glides instead of stopping at every row. Titles show only on the selected cover; to bring them all back, turn on **Titles on every cover** in Settings › Home ([#187](https://github.com/keweis2/eOr/pull/187)).
- **Only games in your game list.** Firmware, arcade system files, emulator patches, save backups, graphics drivers and empty files no longer show up as games. The files stay on your device ([#202](https://github.com/keweis2/eOr/pull/202), [#204](https://github.com/keweis2/eOr/pull/204), [#207](https://github.com/keweis2/eOr/pull/207)).
- **Artwork is there after a restart.** If eOr opens before your SD card is ready, covers now appear by themselves instead of staying blank ([#227](https://github.com/keweis2/eOr/pull/227)).
- **Less work in the background.** eOr looks for new games when you open it or come back to it, not every 30 seconds. A library rescan that could repeat endlessly is fixed too. To look for new games right away, rescan in Settings ([#228](https://github.com/keweis2/eOr/pull/228)).
- **Artwork scraping goes on in the background.** Leave the screen, play a game or open another app, and it keeps going. Tap the progress on Home to reopen it. If the connection drops, it waits and goes on by itself; if Android closes eOr, it goes on the next time you open it ([#206](https://github.com/keweis2/eOr/pull/206)).
- **More PS2 games.** PS2 games stored as `.bin` and `.cue` files now show up, each listed once ([#210](https://github.com/keweis2/eOr/pull/210)).
- **Replace a system's artwork.** If covers are wrong or outdated, choose **Replace artwork** in that system's **Select** menu, and eOr looks them all up again. Pictures it finds nothing new for stay as they are ([#205](https://github.com/keweis2/eOr/pull/205)).
- **Better 3DS covers.** 3DS games that only showed their small built-in icon now get a real cover when you scrape ([#205](https://github.com/keweis2/eOr/pull/205)).
- **Fewer blank covers.** With an ES-DE artwork folder, games kept in their own folder could show a blank cover that scraping never filled in. Scrape that system once more and eOr finds the picture ([#216](https://github.com/keweis2/eOr/pull/216)).
- **Proper names for arcade games.** MAME, FBNeo, Neo Geo and CPS games now show names like "Altered Beast" instead of "altbeast". eOr corrects them the first time it starts after updating, with no new scrape. A few rare games may still need one ([#209](https://github.com/keweis2/eOr/pull/209)).
- **Proper names for PS3 games.** Unpacked PS3 games were all called "EBOOT", and some `.pkg` games showed a long random name. They now have their real names, also the ones already in your library ([#213](https://github.com/keweis2/eOr/pull/213)).
- **PS3 artwork.** Scraping never found PS3 games on ScreenScraper, because eOr looked in the wrong system's list. Now it does ([#215](https://github.com/keweis2/eOr/pull/215)).
- **No more odd titles after scraping.** Test programs and other files that aren't games keep their own name instead of becoming "ZZZ(notgame)". Entries that were already renamed stay as they are ([#208](https://github.com/keweis2/eOr/pull/208)).
- **Button hints.** A slim row shows what the controller buttons do. It appears when you use a controller and hides when you touch the screen ([#183](https://github.com/keweis2/eOr/pull/183)).
- **Clearer help when a game won't start.** eOr says what's wrong in plain words and takes you to the fix ([#183](https://github.com/keweis2/eOr/pull/183)).

### Emulators and PC games

- **Many more emulators.** eOr now knows the emulators and PC launchers in the [Obtainium Emulation Pack](https://github.com/RJNY/Obtainium-Emulation-Pack), such as ARMSX2, WatermelonDS, Azahar RF, Eden Duo and aPS3e. Most start your game directly, and a few only open the app. We haven't tried them all, so please [tell us](https://github.com/keweis2/eOr/issues) if one doesn't work. Your current choices stay; to switch, go to Settings › Emulators › Emulator for each system ([#211](https://github.com/keweis2/eOr/pull/211), [#212](https://github.com/keweis2/eOr/pull/212)).
- **PC games in DroidDeck.** eOr can start your PC games directly in DroidDeck. Settings › Games › PC games explains the setup ([#188](https://github.com/keweis2/eOr/pull/188)).
- **Artwork straight from Steam.** Scraping now finds covers, logos, screenshots and details for your Steam games, with no account or key. Games from other stores, such as Epic and GOG, still need SteamGridDB ([#203](https://github.com/keweis2/eOr/pull/203)).
- **Shorter emulator lists.** Each system lists only the emulators that fit it, with **Show all emulators** for unusual setups ([#189](https://github.com/keweis2/eOr/pull/189)).
- **Your emulator choices stay put.** Uninstalling one system's emulator no longer resets your picks for other systems ([#190](https://github.com/keweis2/eOr/pull/190)).

### Save Sync

- **Already use Syncthing?** eOr can now leave syncing to your own Syncthing-Fork app and ask it to run when you open eOr or come back from a game. Look for **I already use Syncthing** in Settings › Save Sync ([#186](https://github.com/keweis2/eOr/pull/186)).
- **Wi-Fi-only and charging-only now always apply.** Before, saves could keep syncing after Wi-Fi dropped or you unplugged the charger ([#194](https://github.com/keweis2/eOr/pull/194)).
- **PSP saves get a safety copy.** The backup eOr makes before the first sync used to skip saves kept in subfolders. Open the Save Sync page once after updating to back them up ([#184](https://github.com/keweis2/eOr/pull/184)).
- **More fixes.** Opening the Save Sync page no longer stops sharing with your linked devices, saves arrive properly on Android 7, and save conflicts show up within seconds while the page is open ([#186](https://github.com/keweis2/eOr/pull/186), [#198](https://github.com/keweis2/eOr/pull/198)).

### Good to know

- **Setup creates only a `ROMs` folder,** not one for every console. Add a folder per console yourself, such as `SNES` or `PS1`. Folders you already have stay as they are ([#181](https://github.com/keweis2/eOr/pull/181)).
- **Custom themes:** your card colors no longer apply to the system cards on Home, which now follow the background ([#185](https://github.com/keweis2/eOr/pull/185)).
- **Android 6 and 7** now show the eOr app icon ([#181](https://github.com/keweis2/eOr/pull/181)).

### Thank you for an amazing 2026

To everyone who already uses eOr: thank you for an amazing 2026. We're looking forward to 2027 with you. Happy New Year! 🎉

### Monthly releases start now

With this release, eOr moves to the **monthly schedule** we mentioned in 3.4. You can expect one release a month, with more time for testing in between. If something serious breaks, we'll still fix it sooner.

### Updating

Update in place as usual — your library, favourites and settings carry over. Most devices should download the full build; the lite build is for low-power devices like the RG DS.

---

## 3.4.2

**A quick fix for a crash when leaving Settings.**

- **Leaving Settings no longer closes eOr.** On devices with one screen, going back from Settings could crash the app, or make it look like eOr was reloading. This started in 3.4.0. If you use a single-screen device, please update.

### Updating

Update in place as usual — your library, favourites and settings carry over.

---

## 3.4.1

**A follow-up to 3.4 that polishes the dual-screen experience.**

- **Now Playing.** While a game runs, the other screen shows its box art, logo, a live session timer and your total playtime, instead of going dark. Its position shifts slightly each minute to protect the display ([#175](https://github.com/keweis2/eOr/pull/175)).
- **Pick a screen per game.** Press **Select** on a game's details page to choose whether it launches on the top screen, the bottom screen, or follows your default ([#175](https://github.com/keweis2/eOr/pull/175), [#179](https://github.com/keweis2/eOr/pull/179)).
- **Swap screens from Home.** A new button in the Home header swaps the menu and artwork screens in one press ([#175](https://github.com/keweis2/eOr/pull/175), [#178](https://github.com/keweis2/eOr/pull/178)).
- **Preview themes on the artwork screen** while you browse Appearance settings, and a new **Turn off artwork screen** option under Home layout ([#175](https://github.com/keweis2/eOr/pull/175)).
- **Choose your screens during setup.** Onboarding now asks which screen the menu goes on ([#175](https://github.com/keweis2/eOr/pull/175)).
- **A friendlier game fan.** The fan now starts on its centre card, which stays in front until you move. On the controller, Up or Down reaches the fan depending on which screen it's on ([#176](https://github.com/keweis2/eOr/pull/176)).
- **Anbernic RG DDS layout fix.** The RG DDS now puts the menu on the bottom screen out of the box. If you'd already swapped your screens, they stay exactly where they are ([#177](https://github.com/keweis2/eOr/pull/177)).
- **Pill tabs everywhere.** The Home tabs use the pill style on dual-screen devices too ([#174](https://github.com/keweis2/eOr/pull/174)).

### Updating

Update in place as usual — your library, favourites and settings carry over.

---

## 3.4.0

**eOr 3.4 brings a complete dual-screen experience to handhelds with two displays.**

A huge thank-you to **[@picodspi](https://github.com/picodspi)**, who designed and built the new dual-screen experience at the heart of this release 🙏

- **A real dual-screen launcher.** On devices with two screens, eOr now has its own dual-screen home: browse your library on one panel while game artwork, box art fans and details fill the other. Single-screen devices keep the interface they already know ([#172](https://github.com/keweis2/eOr/pull/172)).
- **Choose your screens.** New dual-screen settings let you pick which panel shows the launcher, and which apps can open on the top screen. Apps, DS and 3DS games launch on the screen you've configured, and eOr puts both screens back the way you left them when you return ([#172](https://github.com/keweis2/eOr/pull/172)).
- **Tap to play.** Tapping a game now launches it straight away; long-press to open its details. The game fan on the artwork screen is interactive too ([#172](https://github.com/keweis2/eOr/pull/172)).
- **Settings on the second display**, with on-screen keyboards that dismiss properly across both panels ([#172](https://github.com/keweis2/eOr/pull/172)).
- RetroAchievements labels now read **Achievements**.

### Thank you for your patience

Thank you all for bearing with us during the longer gap between releases. Starting in the new year, eOr will move to a **monthly release schedule**: a steadier rhythm that gives each release more time for testing, so we can improve stability while building out a robust feature set.

### Updating

Update in place as usual — your library, favourites and settings carry over.

---

## 3.3.1

A big thank-you to **[@picodspi](https://github.com/picodspi)**, who contributed everything in this release 🙏

- **Azahar launches 3DS games directly.** Picking a 3DS game with Azahar as its emulator used to just open Azahar's game list; it now boots the game straight from eOr ([#170](https://github.com/keweis2/eOr/pull/170)).
- **Leaner, faster-building app.** eOr's build tools are updated and unused resources are now trimmed from the release APKs, and setting up eOr's development environment is now a single setup script ([#169](https://github.com/keweis2/eOr/pull/169)).

### Updating

Update in place as usual — your library, favourites and settings carry over.

---

## 3.3.0

**eOr 3.3 brings the original Xbox to your library, and gives 3DS games artwork straight from the game files.**

### Original Xbox support (hakuX)

eOr now has an **Xbox** system, powered by the [hakuX](https://github.com/rfandango/hakuX) emulator. Put your games in a `xbox` folder (`.iso`, `.xiso`, `.cso`), install hakuX, and launch them straight from eOr — with box art, screenshots and videos like any other system, and the classic "Duke" controller as its icon.

> **One-time setup:** open hakuX once and choose its games folder. After that, eOr launches games directly into hakuX.

### 3DS artwork from the games themselves — thanks @picodspi 🙏

- **Offline 3DS icons:** 3DS games now get artwork from the icon built into the game file, no internet needed. Works with decrypted `.3ds`/`.cci` images and CIA files. Games without artwork are filled in on the next launch or rescan; existing covers are kept.
- **3DS banners:** the animated-style banner from each game is rendered on your device and shown on the game's page (screenshots and videos still come first). Needs Android 7+ and Vulkan; otherwise the icon is used.
- **No more update/DLC clutter:** 3DS updates and DLC no longer show up as separate games. A rescan tidies up any that were listed before — your files aren't touched.

### Artwork

- **Prefer 3D Boxes** now lives with the other scrape options (Settings › Media & Artwork › ScreenScraper), right under Box Art — and with it on, ScreenScraper downloads 3D box art too, not just ES-DE's.

### Updating

Your library, favourites and settings carry over as usual. This version updates eOr's database for 3DS banners, so the first launch after updating may take a moment longer.

---

## 3.2.0

**eOr 3.2 brings your old Android boxes along, puts your device status on the home screen, and gets even more out of an ES-DE library.**

Thank you to everyone who sent feedback after 3.1 — the 3DS and 3D box fixes below come straight from those reports 🙏

### Android 6 and 7 support

eOr now runs on **Android 6.0 and newer** (it used to need Android 8). Lots of older Android TV boxes are great for retro gaming, and they're welcome now.

- On Android 6.0–7.0, eOr includes the security certificates those versions are missing, so downloading artwork, the online system list and the theme gallery all work.
- **Fixed on Android 6–10:** saving downloaded artwork to your storage (or creating a games folder) could quietly fail because eOr never asked for permission to write files. It now asks together with the read permission — one prompt.

### Status icons on the home screen

eOr hides Android's status bar, so the home screen now shows the essentials next to the Settings button: **battery** (with charging), **Wi-Fi / Ethernet** signal, **Bluetooth** (and when a controller or headset is connected), **external display** (HDMI / USB-C), and the **time**. Turn them off in Settings › Home & Layout if you prefer a cleaner look.

### More of your ES-DE artwork

- **Nintendo 3DS art from ES-DE now shows up.** ES-DE keeps 3DS media in a folder called `n3ds`, which eOr didn't look in — so 3DS games found their ROMs but no box art, screenshots or videos. eOr now finds media wherever ES-DE put it, including regional folders like `famicom`, `sfc`, `megadrivejp` and `megacd`, and any custom ES-DE systems.
- **3D box art support.** If your library was scraped with "3D box images", eOr now uses them whenever a game has no regular cover. Prefer them? Turn on **Prefer 3D boxes** in Settings › Media & Artwork. 3D boxes are shown whole, never cropped.

### Smoother with a controller

- **One press of A launches a game** from its page — it used to take two.
- The update banners at the top of the screen can no longer grab the controller, so pressing A never opens Obtainium by accident.

### Updating

Your library, favourites and settings carry over as usual. If you use an ES-DE artwork folder, open **Settings › Media & Artwork** and tap **Rescan Folder** once after updating to pick up your 3DS, regional and 3D box art.

---

## 3.1.0

**eOr 3.1 is about getting set up right — and respecting the library you already have.** A rebuilt first-time setup, ES-DE artwork that's used instead of re-downloaded, a library scan that's up to 30× faster, and update notices that actually show up.

A big thank-you to **[@Rammst0ne](https://github.com/Rammst0ne)** for the detailed report on how setup and artwork were behaving with an existing ES-DE library. Every issue you raised is fixed in this release 🙏

### Your ES-DE artwork, respected

- **No more duplicate downloads.** eOr used to re-download box art a game already had from ES-DE whenever that game was missing anything else (a logo, a screenshot, a description), and quietly save the copy in its own folder. Now it only ever fetches what's actually missing and never replaces art you already have.
- **Deleted art comes back from ES-DE.** If you removed eOr's downloaded art, those games used to stay blank. eOr now notices the missing files and fills them back in from your ES-DE folder.
- **No more "ghost" covers.** A handful of games could keep showing art whose file had been deleted. Fixed.
- **Rescan Folder** in Settings › Media & Artwork re-reads your media folder whenever you add or remove art — no need to remove the folder and add it again. If your library is missing art after updating, tap it once.

### A brand-new first-time setup

- **Asks before downloading anything.** A new **Artwork** step lets you choose: use the artwork you already have, download artwork for eOr (with a rough size estimate), or skip for now.
- **Finds ES-DE automatically.** If ES-DE is on your device (internal storage or SD card, whatever the folder is called), eOr offers to use its artwork straight away — nothing to download.
- **Clearer permissions.** Android's file-access prompt no longer pops up before you've seen anything; setup explains why it's needed first, and carries on as soon as you allow it.
- **Better games-folder detection.** See how many games eOr found for each system, and pick a different folder from a list if it guessed wrong. eOr never creates folders unless you ask it to.
- **Works fully with a controller.** D-pad, A and B drive every step, with a clear focus outline.
- **Pick your theme** from all the built-in themes during setup, previewed live.
- **Progress you can follow.** Each setup step shows a real progress bar, how many items are done, and a time-remaining estimate. You can stop an artwork download at any time.
- **A useful summary** at the end: every system found, how many games, and which emulator will run them (or that one is still needed).
- **Change your mind.** Step back from the final screen to change folders.

### Library scan up to 30× faster

The first scan of a large library used to take a very long time — around 15 minutes for ~10,000 files on an SD card. It now takes about **30 seconds**. eOr no longer reads every ROM file during the scan; it only does that for games it's actually looking up online, once.

### Backup & Setup

New **Settings › Backup & Setup**:

- **Back Up** your settings to a file and **Restore** them on another device — or choose **Restore from my old device** right at the start of setup. Passwords, logins and your Locked Mode PIN are never included. Your chosen theme now travels with the backup too.
- **Run Setup Again** walks through first-time setup without touching your library, favourites or play history.

### Update notices that actually show up

The "new eOr version available" banner could fail to appear for a long time, especially with several devices on the same Wi-Fi. eOr now checks for new releases in a way that isn't affected by GitHub's request limits, and keeps checking while it stays open (handy when eOr is your home screen). Emulator update checks use far fewer requests as well. Update banners also no longer cover the first-time setup.

### Other changes

- **Settings work with a controller**: move around every settings screen with the d-pad, press A to select and B to go back. Text fields only open the keyboard when you select them.

### Updating

Your library, favourites and settings carry over as usual. If you use an ES-DE artwork folder, open **Settings › Media & Artwork** and tap **Rescan Folder** once after updating so any games pointing at removed art pick up your ES-DE covers again.

---

## 3.0.0

**eOr 3.0 is all about making it yours: themes are here.** Pick a built-in theme, grab one from the new online gallery, or build your own in the theme editor, with your own background photo, colours and focus outline.

![eOr 3.0 home screen with the Aurora theme](https://raw.githubusercontent.com/keweis2/eOr/main/docs/screenshots/3.0.0-themes-home.png)

### Themes

eOr now has a full theme engine. Pick from **8 built-in themes** (Default, OLED Black, Black & White, Ocean, Violet, Emerald, Sunset, Rose) in Settings → Appearance. Each theme sets the accent colours, backgrounds, home-tile colours and the focus outline, and every theme works in both light and dark mode. The old "Card colors" setting is now part of themes; if you'd picked B & W or a Monochrome colour, you get the closest matching theme automatically.

- **Theme editor**: tap **Customise** on any theme (or **Edit** on your own) to change its colours with a live preview of the home screen. It works with a controller: pickers open inline, sliders move with left/right, and text fields only open the keyboard when you select them.
- **Background photos**: give a theme a photo behind the home screen, right in the editor, with sliders to dim it (separately for dark and light mode) and blur it. The photo is saved inside the theme.
- **Theme gallery**: Appearance → **Get more themes** lists community themes with a preview of each, including three with background photos (Aurora, Retro Sunset, Pixel Hills). New gallery themes show up without an app update.
- **Import and export**: themes are `.eortheme` files. Export yours to share, import someone else's from a file, or drop one onto the new **Themes** tab in Web Transfer.
- **Readable tiles everywhere**: tile text now switches between dark and white automatically depending on how light the tile is, so bright focused tiles are always easy to read.

### Playtime tracking

eOr now records how long you play.

- Each game's page shows **Time played** and a **Last 7 days** chart.
- The **Recent** tab shows each game's playtime and your overall total.
- System tiles on the home screen show each system's total (e.g. "104 games · 3h"), and there's a new **Most played** option for ordering systems.
- Time with the screen off doesn't count, and very short launches are ignored.

### 108 systems, updated without an app release

The list of supported systems and emulators now loads from the eOr repository, so new systems, emulator forks and fixes can arrive without waiting for an app update. It's grown from 39 to **108 systems**, each with its own icon. If a system needs a RetroArch core you don't have, eOr tells you which one.

### SteamGridDB artwork

Add your own free SteamGridDB API key in Settings → Media & Artwork → **SteamGridDB**, and eOr fills in missing covers and logos from SteamGridDB. It's especially useful for Steam and Android games. It only fills gaps and never replaces art you already have.

### Settings, reorganised

- **Appearance** is now just **Theme** and **Graphics**.
- **Home & Layout** gains **Home Screen Sections** (the Favorites, Recently Played and RetroAchievements tabs) and **Library Layout** (Carousel / Grid / List and grid size).
- The old silhouette-style "Background" option has been removed; use a theme background photo instead. Web Transfer's Background tab is gone too.

### Other changes

- New installs start in the **Grid** view.
- Fixed a crash when opening **Select Games Manually** in settings.
- Fixed system names that wrap onto two lines cutting off the game count on home tiles.

### Updating

Your library carries over as usual. This version updates eOr's database to add playtime history, so the first launch after updating may take a moment longer.

---

## 2.8.0

### A fresh Material 3 look

eOr's screens have been redesigned with Material 3: cleaner cards, chips for the home tabs and filters, updated buttons, and refreshed colours throughout the home screen, game details, onboarding, scanning, friends, and settings. Everything works the way it did before, including full controller navigation.

Your **card colour** choice in Appearance settings (Rainbow, Black & White, or Monochrome) still applies to the system, app, and friend cards, and the focused card keeps its blue outline.

### Thank you

A huge thank-you to **[@aarvsn](https://github.com/aarvsn)** for contributing this redesign ([#121](https://github.com/keweis2/eOr/pull/121))! 🎉

---

## 2.7.1

### Update notifications you can actually rely on

The "update available" banner and notification now show up reliably when a new eOr release is out. Before, if your Wi‑Fi hadn't finished connecting the moment you opened eOr (or the check got briefly rate-limited), eOr would quietly skip it and stay silent for a while. Now a failed check simply retries the next time you come back to the home screen, so you'll hear about new versions promptly.

### Web Transfer, locked down tighter

Behind-the-scenes hardening for the Web Transfer server — nothing changes about how you use it:

- It now listens **only on your local-network address**, not every network interface.
- Requests that look like they're being redirected from another website are rejected.
- Repeated wrong PINs trigger a **lockout that grows each time**, and a paired browser session now **expires after 12 hours**.
- An upload can no longer fill up your storage — oversized transfers and ones that wouldn't fit are refused.

### Under the hood

- Replaced the broad "query all installed apps" permission with a narrowly-scoped one that still covers the app picker and Android game scan.

---

## 2.7.0

### Send games to your device from your computer's browser — no cable, no fuss

The big new thing this release is **Web Transfer**: eOr can now host a little web page on your device that you open from any computer on the same Wi-Fi. Drag files in from your browser and they land straight on the handheld.

**How it works:** go to **Settings → Web Transfer** and turn it on. The screen shows a web address and a QR code — open that address in your computer's browser (or scan the code), enter the PIN it shows to pair, and you're connected. From there you can send **games, BIOS files, artwork, background images, and even your settings** directly to the device. No USB cable, no pulling the SD card, no extra apps on your computer.

A few things worth knowing:
- Both devices have to be on the **same Wi-Fi network**.
- The **PIN changes every time** you turn Web Transfer on, so an old browser tab can't reconnect later.
- There's an **Activity** list on the settings screen so you can watch transfers come in.

### Also in this release
- **Manual game selection sticks now.** If you've hand-picked which game a box art / entry maps to, a background auto-scan will no longer come along and overwrite your choice.
- **Fixed a duplicate "Enable Friends" toggle** that was showing twice in settings.

---

## 2.6.4

### An apology, and the real fix for image loading

First, I'm sorry. Box art loading has been slow and flaky for a few versions now, and past attempts to fix it didn't get to the bottom of it. This is an emergency mid-week release because I finally found the actual cause — and fixed it properly.

**What was really wrong:** your box art is stored as large (0.5–1.3 MB) image files on your SD card, and the app was re-reading and decoding a full-size file *every single time* a cover scrolled into view — just to show it at thumbnail size. That's why systems took forever to fill in, and why covers you'd already seen would reload when you scrolled back. It was never your device being slow.

**The fix:** eOr now creates a tiny thumbnail of each cover the first time it sees it, and loads that afterward — around 50× less work. It also builds those thumbnails for your whole library quietly in the background after launch, so browsing is fast everywhere, not just where you've already been. Once you've seen a cover, it stays put and won't reload.

On my Retroid Pocket 4 Pro, screens that used to take ~9 seconds to fill now fill almost instantly, and scrolling to the bottom of a system and back no longer reloads a thing.

### Notes
- The first launch after updating does a one-time background pass to thumbnail your library. You can use the app normally while it runs — it's throttled to stay out of your way, and it only happens once (new games you add get handled automatically).
- Low-power (lite) build behavior is unchanged in this release.

---

## 2.6.3

A performance-and-polish release. Box art now loads in one sweep instead of trickling in card-by-card, Settings has been reorganized into a cleaner index-and-drill-in layout, and there's a round of under-the-hood security hardening. Happy gaming :)

### Performance
- **Box art loads together, not one-at-a-time** — the grid now brings artwork in as a batch instead of popping in card-by-card, so the home screen settles faster and looks steadier while scrolling.
- **Smoother focused-card motion** — the idle motion on the focused card now defers until box art has loaded, and its start delay was tuned, so artwork appears before the animation kicks in (matching the lite build's feel).

### Settings
- **Reorganized into an index + drill-in** — the old single long settings screen is now a tidy index that drills into per-category screens, so options are easier to find.

### Security & hardening
- **Hardened credential storage, file sharing, sync trust, and LAN discovery** — credentials are better protected at rest, file sharing is more tightly scoped, sync trust handling is stricter, and the nearby-device beacon is sanitized.

---

## 2.6.0

Your emulators finally get the same update love eOr gives itself. This release integrates **Obtainium** so eOr can surface available **emulator updates** right in Settings and help you install the ones you're missing. Plus **ChuckStation3 (PS3)** support from **@aarvsn**, live library syncing while eOr is running from **@picodspi**, and a nasty Steam-library scan loop squashed. Thanks to everyone sending PRs and feedback — happy gaming :)

### Emulator updates (new)
- **See when your emulators are out of date** — eOr now checks your installed, GitHub-tracked emulators and surfaces available updates in **Settings → Games → Emulators**, with a launch banner and (optional) notification when something's behind.
- **One tap to update** — the per-emulator **Update** button hands off to **Obtainium**, the community-standard updater for off-store emulators, so you update in place with the tool built for it. If Obtainium isn't installed, eOr points you to it.
- **Install what you're missing** — eOr can hand Obtainium the essential emulators you don't have yet, using the RJNY Obtainium Emulation Pack as the source-of-truth mapping (fetched latest, with a bundled fallback).
- **Update notifications toggle** — a new switch under *Check for updates* (default on) lets you silence the launch banner and system notification while keeping the manual check.
- **Gentler on GitHub's rate limit** — update checks now use cached ETags (unchanged releases cost nothing against the limit), fall back to the last-known version on a rate-limit hit instead of dropping the emulator, and the Settings card only hits the network on an explicit **Check for updates** tap.

### New system support
- **ChuckStation3 (PS3)** — thanks **@aarvsn** 🙏 — full platform support for the ChuckStation3 PS3 emulator: detection, launch, and save-location handling.

### Library scanning
- **Keeps up while eOr is running** — thanks **@picodspi** 🙏 — eOr now detects games added while it's open (e.g. an FTP upload) and refreshes the library instead of only scanning at startup.
- **Steam scan-loop fixed** — for anyone with a Steam library, that foreground refresh was re-running the full ROM scan every 30 seconds and deleting/re-adding Steam games on a loop. Steam entries are now correctly excluded from disk-change detection and from scan cleanup, so the loop is gone and a real scan can never wipe your Steam library. On lite builds the refresh now runs once per foreground entry instead of constant polling.
- **Steadier artwork & path handling** — embedded ROM artwork retries when it's missing, removed ROM paths are reconciled instead of lingering, and scans wait for in-progress ROM uploads to settle.

---

## 2.5.2

A short polish week focused on touch-first users and a friendlier first launch — a back button on the game grid, smarter onboarding nudges when your library comes up empty, and more Locked Mode navigation hardening from **@picodspi**. Thanks for the feedback — keep it coming. Happy gaming :)

### Home screen
- **Back button on the game grid** — eOr is controller-first, but touch users had no way back to the console list once inside a system (the back action lived only on the controller's B button). There's now a back button at the top-left of the grid header, matching the game detail screen, so a tap takes you back to your systems.

### First launch & onboarding
- **Empty-library nudges** — if you reach the end of first-run setup with **no games** or **no emulators** detected, Otto now shows a friendly tip on how to fix it: add ROM files and rescan, or install an emulator (RetroArch covers most systems) and eOr will auto-assign it. Nothing is blocked — it's just a pointer in the right direction.
- **Rewritten First Launch Setup guide** — the README now walks through the actual Otto-guided setup (Welcome → Find your games → Theme → Building your arcade), with a **Before you start** checklist (install emulators, gather ROMs, optional ScreenScraper account) and an **After setup** section (rescan/scrape new ROMs, fine-tune emulators, validate credentials).

### Locked Mode — thanks @picodspi 🙏
- **Warn before first system-navigation block** — Locked Mode now warns you before it blocks system navigation for the first time, so kiosk setup is less surprising.
- **Navigation-blocking is revealed only when developer options is active**, keeping the option out of the way until it's usable.

---

## 2.5.1

A polish-and-fixes week — sharper scraping, smarter library scanning, offline arcade names, dark-mode contrast fixes, and a big Locked Mode hardening from **@picodspi**. Thanks to everyone filing issues; keep the feedback coming. Happy gaming :)

### Scraping & artwork
- **Per-system artwork scrape** — the game grid's Select menu now has a "Scrape artwork" action that scrapes just the current system instead of the whole library.
- **Uses your ES-DE library before the network** — before hitting ScreenScraper, eOr now satisfies artwork and metadata from an existing ES-DE library, and it now imports **game descriptions from `gamelist.xml`** too, not just images.
- **Fixed an inflated "needs scraping" count** — the "needs scraping" gate used to key off an internal flag that only the online scraper ever set, so every ES-DE- or embedded-artwork game counted as un-scraped. It now judges each game purely on the art/description it actually has.
- **Faster ES-DE imports** — import writes run in a single transaction, and `gamelist.xml` is found via per-system lookups instead of walking the entire ROM tree.
- **"One moment please…" prep state** on the scrape screen while it works out what needs scraping.

### Library scanning
- **Scan on every launch** — a lightweight scan now runs each time you open eOr and picks up games added since last launch. Android/Steam refreshes are cheap; ROM folders are only fully re-scanned when a fast no-hash probe detects something new. A small **"Scanning for new games…"** indicator shows on Home while a ROM scan runs.
- **Offline arcade name resolution** — arcade ROMs are named after their MAME/FBNeo romset id (e.g. `afighter`), so they used to show cryptic codes until you scraped. eOr now bundles an offline romset-id → title table (FBNeo + MAME from the libretro-database DATs, ~18k entries, gzipped) and resolves real names **at scan time** for `mame`, `fbneo`, `neogeo`, and `cps1/2/3`, falling back to the cleaned filename. Existing library entries are backfilled on rescan — but only when the stored title is still the raw short name and the game isn't scraped or manually renamed, so scraped titles and hand edits are never clobbered.

### Home screen & layout
- **Scrollable home tab strip** — when you enable enough mode tabs to overflow the screen, the strip now scrolls horizontally instead of squashing/clipping, and the selected tab is kept in view so gamepad **L1/R1** cycling can still reach tabs that scrolled off-screen.
- **Master game-grid size** — a new overall grid-size slider under **Settings → Display → Library Layout** (shown only when the grid layout is active) sets the default tile size for every system. A system you've sized from its own grid still overrides it, and Recents/Favorites keep their own fixed sizing.
- **Home-card color schemes** — pick how tiles are colored under **Settings → Display → Appearance**: **Rainbow** (default), **Black & White**, or **Monochrome** (a single hue you choose, applied across all tiles). Persisted and applied system-wide.
- **Settings tabs reordered** to General → Games → Media → Locked Mode → RetroAchievements → Save Sync → Friends.

### Dark mode & dual screen
- **Dark-mode contrast fix** — text on colored glass tiles (the system game counter and the view-options panel) was low-contrast in dark mode; on-tile secondary text now uses a near-opaque light color instead of the dim gray.
- **Dual-screen tab icons** — non-game Home tabs (Favorites, Recent, Apps, RetroAchievements, Friends) now mirror their icon on the top panel, matching how the Settings gear already behaved.
- **Bottom-panel dim on launch** — on dual-screen devices, when a game opens on the top panel the bottom screen stays running but dims to ~18% brightness (animated, fading back on return) to push focus to the game.

### Locked Mode — thanks @picodspi 🙏
- **System-navigation blocking** — Locked Mode can now block system navigation using an embedded privilege broker and a Wireless ADB pairing flow, so kiosk mode is much harder to escape.
- Navigation-lock **setup and status are exposed in Settings**.
- System navigation is **restored when Locked Mode is unlocked**, and active Locked Mode state is **reset after a device reboot**.
- Adds security and navigation-lock test coverage, and documents Shizuku provenance and third-party licensing.

### Fixes
- **Grid selection could fall off-screen** — with tall arcade art at a large grid size, where barely one full row fits, the focus-scroll anchored the selected card to the second visible row and pushed it off the bottom edge. eOr now measures how many whole rows actually fit and pins the selected card's row to the top when fewer than two do.
