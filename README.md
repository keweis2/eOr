<div align="center">

# 🎮 eOr

### Your retro library, beautifully organized.

**eOr** — short for *emulation, organized* — is a fast, gorgeous game launcher for Android handhelds and phones. Point it at your ROMs, let it find box art, screenshots and video previews, and launch straight into your games, all in a soft, friendly interface made for a controller.

[![Latest release](https://img.shields.io/github/v/release/keweis2/eOr?style=flat-square&color=4D7FFF)](https://github.com/keweis2/eOr/releases/latest)
[![Downloads](https://img.shields.io/github/downloads/keweis2/eOr/total?style=flat-square&color=8B5CF6&label=downloads)](https://github.com/keweis2/eOr/releases)
[![Platform](https://img.shields.io/badge/platform-Android%208.0%2B-3DDC84?style=flat-square&logo=android&logoColor=white)](#requirements)
[![License](https://img.shields.io/badge/license-MIT-blue?style=flat-square)](LICENSE)

<img src="docs/screenshots/carousel.png" width="82%" alt="eOr Home: a fan of box art above a row of systems" />

</div>

---

## ✨ Why eOr?

- 🎨 **Looks the part**: a fan of box art above soft, rounded system cards that take their color from your background. Game pages and their Play button match the cover. There are gentle menu sounds, a small buzz on Play, and a welcome-back card with your play time, and each can be turned off.
- 🖌️ **Make it yours**: choose light or dark, pick one of 8 built-in themes, get more from the online gallery, or build your own with a background photo.
- 🖼️ **Art that fills itself in**: covers, screenshots, logos and video previews from [ScreenScraper.fr](https://www.screenscraper.fr), with **libretro thumbnails** and **LaunchBox** as no-account options. Steam games get theirs straight from **Steam**, and **SteamGridDB** can fill gaps. It keeps going in the background while you play, and skips what's already there. Have an ES-DE library? eOr can use its artwork as it is. Wrong pictures in one system? Press **Select** in its game list and choose **Replace artwork**.
- 🎮 **Plays (almost) everything**: over **100 systems**, from the Atari 2600 to modern consoles. eOr finds your installed emulators, picks one for each system, and starts most games directly.
- 🔎 **Find any game**: press **X** or tap the magnifier to search your whole library.
- 🕹️ **Built for a controller**: every page works with the D-pad, a slim row shows what the buttons do, and eOr remembers your place as you move around. Touch works everywhere too.
- 📺 **Two screens**: on dual-screen handhelds, the menu goes on one screen and floating game artwork on the other. While you play, the free screen can show the game, a session timer and your total play time. It's detected automatically.
- ⏱️ **Play time**: see how long you've played each game and system, with a chart of the last 7 days.
- 🏆 **RetroAchievements**: sign in to see your points on Home. Add your free web API key to also see your rank and recent games.
- 🔄 **Save Sync**: keep your saves the same on all your devices, with direct syncing (powered by Syncthing) and QR code pairing. Sync only on Wi-Fi or only while charging if you like. Already use Syncthing? eOr can leave syncing to your own Syncthing-Fork app.
- 👥 **Friends**: see what your friends played last and their RetroAchievements points. Add friends with a code, or find each other on the same Wi-Fi. It's peer-to-peer, with **no account, no login, and nothing stored online**, and one switch turns it all off.
- 📱 **More than ROMs**: your Android games and PC games sit next to your retro collection. PC games can come from DroidDeck, GameNative, GameHub, Winlator or Steam.
- 🌐 **Web Transfer**: send games, BIOS files, box art, themes and settings from any computer's browser over Wi-Fi. No cable and nothing to install: open the address or scan the QR code, enter the one-time PIN, and drag your files in. It stays on your local network.
- 🔒 **Locked Mode**: a PIN-protected mode that shows only the games and apps you allow. Good for kids and guests.
- ⚡ **Fast and tidy**: a 512 MB artwork cache, smooth scrolling, and a scanner that keeps your library up to date and leaves out firmware, updates and other files that aren't games.
- 📅 **Monthly releases**: from January 2027, eOr gets one release a month, with more time for testing in between.

---

## 📸 Screenshots

<div align="center">

| Game library | Game page |
|:---:|:---:|
| <img src="docs/screenshots/grid.png" width="430" alt="Box-art grid for one system, with the title on the selected cover" /> | <img src="docs/screenshots/detail.png" width="430" alt="A game's page, with colors taken from its cover" /> |
| **Dark mode** | **Search** |
| <img src="docs/screenshots/dark.png" width="430" alt="Home in dark mode" /> | <img src="docs/screenshots/search.png" width="430" alt="Searching the whole library" /> |
| **RetroAchievements** | **Friends** |
| <img src="docs/screenshots/retroachievements.png" width="430" alt="RetroAchievements: points, rank and recently played games" /> | <img src="docs/screenshots/friends.png" width="430" alt="Friends: each friend's last game and points" /> |
| **Settings** | **Save Sync** |
| <img src="docs/screenshots/settings.png" width="430" alt="Settings: eight big cards" /> | <img src="docs/screenshots/savesync.png" width="430" alt="Save Sync settings" /> |

</div>

---

## Supported Systems

If you grew up with it, eOr probably supports it. It knows **over 100 systems**: 8-bit and 16-bit classics, handhelds, home computers, arcade boards and HD consoles. Put your games in a folder for each system, such as `SNES` or `PS1`, and eOr sorts them by itself.

The [list of systems and emulators](catalog/catalog.json) updates by itself, so new ones can arrive without an app update.

---

## Supported Emulators

eOr doesn't emulate anything itself. It starts your games in the emulators you already use: RetroArch, and standalone apps such as DuckStation, PPSSPP, Dolphin, ARMSX2, melonDS, Azahar and Eden. It also knows the emulators and PC launchers in the [Obtainium Emulation Pack](https://github.com/RJNY/Obtainium-Emulation-Pack).

Most emulators start your game directly, and a few only open the app. We haven't been able to try them all, so please [tell us](https://github.com/keweis2/eOr/issues) if one doesn't work.

---

## Download

Get the latest version from the **[Releases page](https://github.com/keweis2/eOr/releases/latest)**. There are two builds:

- **Full** is right for most devices.
- **Lite** has less movement and is made for low-power devices like the Anbernic RG DS.

You can install a new version over the old one, and switch between full and lite. Your library, favorites and settings stay.

### What you need

- An Android device with **Android 8.0 (Oreo)** or newer. eOr also installs on Android 6 and 7, but we can't promise that everything works there.
- Free storage for your games and artwork
- **Permission to install apps from unknown sources**, since eOr isn't in the Play Store
- The **emulator apps** you want to play in

---

## First Launch Setup

On first launch **Otto**, the eOr donkey, walks you through a short setup. Everything it asks for can be changed later in **Settings**, and all of it works with a controller.

### Before you start (optional, but nice to have)

None of these are required to get through setup, but having them ready means your library is playable the moment setup finishes:

- **Install the emulators you want to play in.** RetroArch covers most systems. Add standalone apps like Dolphin, PPSSPP or DuckStation for the systems you care about. You can also install them afterwards.
- **Gather your games.** Copy them to the device or its SD card, with one folder per system, such as `ROMs/SNES/` and `ROMs/PS1/`.
- **Create a free [ScreenScraper.fr](https://www.screenscraper.fr) account.** It gives the best box art and videos. Without one, eOr uses libretro thumbnails and LaunchBox.

### The guided walkthrough

1. **Welcome.** Otto says hi. Press **A** or tap **Let's go!** to begin. Moving from another device? Choose **Restore from my old device** to bring back a settings backup.

2. **File access.** Android asks whether eOr may look at your files, so it can find your games.

3. **Find your games.** eOr searches your storage and shows what it found. Confirm with **Yes, that's them!**, pick another folder, or let eOr create an empty `ROMs` folder. Inside it, add a folder for each system you play, like `SNES` or `PS1`.

4. **Artwork.** Use artwork you already have (eOr finds ES-DE by itself), let eOr download it, or skip this for now. You can add your ScreenScraper account here.

5. **Pick a look.** Choose light or dark and a theme, and see it right away. On two-screen devices, you also choose which screen gets the menu.

6. **Building your arcade.** eOr looks for your games and emulators and starts on the artwork, which can keep downloading in the background while you play. At the end you see each system, its number of games and the emulator that will start them.

> **No games** or **no emulators** found? Otto shows how to fix it. Nothing is blocked, and you can sort it out later.

### After setup

- **Added more games?** eOr looks for new ones when it starts. You can also go to **Settings › Games › Look for new games**, and then **Settings › Artwork › Get missing artwork**.
- **Want another emulator?** Go to **Settings › Emulators › Emulator for each system**. For RetroArch you can also set the core file there, such as `snes9x_libretro.so`.
- **Adding ScreenScraper later?** Sign in under **Settings › Artwork › ScreenScraper**.
- **Playing PC games?** **Settings › Games › PC games** explains the setup for DroidDeck, GameNative and others.

---

## Tech Stack

| Library | Purpose |
|---|---|
| Jetpack Compose | UI |
| Hilt | Dependency injection |
| Room | Local game database |
| Retrofit + OkHttp | ScreenScraper API |
| Media3 / ExoPlayer | Video preview playback |
| Coil | Image loading & caching |
| DataStore | Settings persistence |
| Navigation Compose | Screen routing |

---

## Want to Contribute?

Pull requests are welcome. For major changes, open an issue first to discuss what you'd like to change.

New systems and emulators go in the [catalog](catalog), which reaches everyone's eOr without an app update. Its [guide](catalog/README.md) explains how.

### Building from source

Start with the [contributor setup guide](CONTRIBUTING.md). After installing
Android Studio, Python 3.12+, and host compiler tools, run from the repository root:

```sh
python3 tools/setup.py --build
```

On Windows, use `py -3 tools/setup.py --build`. Setup installs missing Android
SDK packages and Rust targets, configures local paths, and builds a debug APK.

The build uses Gradle 9.8.2, Android Gradle Plugin 9.5.0, Kotlin/Compose compiler
2.4.21, KSP 2.3.12, Hilt 2.60.1, and Room 2.8.5. AGP provides built-in Kotlin support.
The app's Java/Kotlin bytecode target remains 17.

The committed `gradle/gradle-daemon-jvm.properties` makes Studio and terminal
builds use Java 25. Gradle reuses an installed JDK 25 or downloads the pinned
Azul Zulu JDK automatically for Windows, macOS, or Linux (x64 and ARM64).
You only need Java 17+ to launch Gradle initially; Android Studio's bundled JDK
works. For terminal builds, set `JAVA_HOME` to that JDK if Java is not on PATH.

Build a single development variant with `./gradlew :app:assembleFullDebug`
(or `gradlew.bat :app:assembleFullDebug` on Windows). Configuration and build
caches are enabled. Avoid `clean` during routine development so Gradle and
Cargo can reuse their incremental outputs. Native renderer prerequisites are
documented in [the renderer README](app/src/main/rust/three_ds_banner/README.md).

---

## Credits
### Open Source Buddies

- Most system icons are from **[retro-game-console-icons](https://github.com/KyleBing/retro-game-console-icons)** by [KyleBing](https://github.com/KyleBing), licensed under [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/). Some are trimmed, and Game Boy Color is recolored. Thank you! The icons the pack doesn't cover are [drawn for eOr](tools/system-icons) in the same style.
- eOr's lettering is **[Nunito](https://github.com/googlefonts/nunito)** by The Nunito Project Authors, licensed under the [SIL Open Font License 1.1](app/src/main/assets/licenses/Nunito-OFL.txt).

### Services & integrations

eOr builds on the work of these projects and communities:

- **[ScreenScraper](https://www.screenscraper.fr)** — the community-run game database that powers eOr's metadata and artwork scraping. Thanks to the ScreenScraper team and its contributors.
- **[Syncthing](https://syncthing.net)** — the open-source, continuous file-synchronization project behind eOr's Save Sync and Friends. Thanks to the Syncthing project and its maintainers.
- **[RetroAchievements](https://retroachievements.org)** — the achievement platform and API that eOr surfaces game progress from. Thanks to the RetroAchievements team and community.
- **[Obtainium](https://github.com/ImranR98/Obtainium)** — the open-source app updater that eOr hands off to for tracking and installing emulator updates, using the [RJNY Obtainium Emulation Pack](https://github.com/RJNY/Obtainium-Emulation-Pack) mapping. Thanks to [ImranR98](https://github.com/ImranR98) and the Obtainium community, and to [RJNY](https://github.com/RJNY) for maintaining the pack.

### Contributors

Thanks to everyone who has helped improve eOr:

- **[@aarvsn](https://github.com/aarvsn)** — database cleanup, emulator-mapping, and scanner fixes ([#41](https://github.com/keweis2/eOr/pull/41)); **Xbox 360 (Xenia) integration** ([#56](https://github.com/keweis2/eOr/pull/56))
- **[@picodspi](https://github.com/picodspi)** — **Eden support** — FileProvider content-URI launching plus update/DLC/firmware scan filtering ([#68](https://github.com/keweis2/eOr/pull/68)); **NSP artwork** — extract and import artwork embedded in Switch NSP files ([#72](https://github.com/keweis2/eOr/pull/72)); **Home-launcher mode** — run eOr as the device home app, with Home returning to the library ([#76](https://github.com/keweis2/eOr/pull/76)); **Locked Mode** — PIN-protected kiosk mode with an app allowlist and per-game availability ([#79](https://github.com/keweis2/eOr/pull/79)); **3DS icons and banners** from the game files ([#166](https://github.com/keweis2/eOr/pull/166)); **simpler builds and contributor setup** ([#169](https://github.com/keweis2/eOr/pull/169)); **Azahar support** ([#170](https://github.com/keweis2/eOr/pull/170)); the **dual-screen experience** ([#172](https://github.com/keweis2/eOr/pull/172))

### Supporters

- **Ban** at **[RetroHandhelds.gg](https://retrohandhelds.gg)** — for the write-up, [_eOr Launcher Aims to Be An Organized Frontend for Emulation_](https://retrohandhelds.gg/eor-launcher-aims-to-emulation-organized-all-in-one/). Thank you!

---

## AI Usage 
For those with questions about AI. I am a technologist, designer, engineer, and creator by trade. I work on MANY projects at once (luckily on this one I have wonderful contributors who help) and yes I use AI to do a lot of the work on my hobby projects, like this one. There simply isn't enough "human power" to work on everything at once. I use AI so I can offer quality experiences I love to the people I love completely free, completely open source, and with no ads or money making schemes ever. I will never ask for anything from any user, not even a coffee tip. I simply like retro gaming and wanted to make a launcher that showed my appreciation for that community. 

I am sorry if the use of AI turns you away but I will keep improving this app either way. Just for the love of the retro game!! <3

Thank you to all of our users, git contributors, and to gamers everywhere for not only helping to inspire and create this app but also this amazing community! All of the love to you all <3

---

## License

[MIT](LICENSE)
