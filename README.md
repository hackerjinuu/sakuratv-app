<div align="center">

<img src="docs/assets/banner.png" alt="SakuraTV — native Android anime streaming" width="100%" />

<br/>

<img src="docs/assets/logo.png" alt="SakuraTV logo" width="96" />

# SakuraTV for Android

**A fully native Android app for [SakuraTV](https://sakuratv-mu.vercel.app): no web wrapper, built with Kotlin and Jetpack Compose for a calm, cinematic, 120 Hz-smooth feel.**

<p>
  <a href="https://github.com/hackerjinuu/sakuratv-app/releases/latest/download/SakuraTV.apk"><img alt="Download APK" src="https://img.shields.io/badge/Download-APK-E50914?style=for-the-badge&logo=android&logoColor=white" /></a>
  <a href="https://github.com/hackerjinuu/sakuratv-app/releases/latest"><img alt="Latest release" src="https://img.shields.io/github/v/release/hackerjinuu/sakuratv-app?style=for-the-badge&color=1f1f23&label=latest" /></a>
  <a href="https://sakuratv-mu.vercel.app/app"><img alt="Download page" src="https://img.shields.io/badge/Get%20it%20on-sakuraTV.app-1f1f23?style=for-the-badge" /></a>
</p>

<p>
  <img alt="Kotlin" src="https://img.shields.io/badge/Kotlin-2.4.21-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white" />
  <img alt="Jetpack Compose" src="https://img.shields.io/badge/Jetpack%20Compose-BOM%202026.08-4285F4?style=for-the-badge&logo=jetpackcompose&logoColor=white" />
  <img alt="Material 3" src="https://img.shields.io/badge/Material%203-UI-E50914?style=for-the-badge&logo=materialdesign&logoColor=white" />
</p>
<p>
  <img alt="Android" src="https://img.shields.io/badge/Android-8.0%2B%20(API%2026)-3DDC84?style=flat-square&logo=android&logoColor=white" />
  <img alt="Target SDK" src="https://img.shields.io/badge/targetSdk-36-3DDC84?style=flat-square" />
  <img alt="AGP" src="https://img.shields.io/badge/AGP-9.4.1-02303A?style=flat-square&logo=gradle&logoColor=white" />
  <img alt="Version" src="https://img.shields.io/badge/version-1.0.0-E50914?style=flat-square" />
  <img alt="Native" src="https://img.shields.io/badge/100%25-native-111111?style=flat-square" />
  <img alt="Baseline Profile" src="https://img.shields.io/badge/Baseline%20Profile-on-111111?style=flat-square" />
  <img alt="Tests" src="https://img.shields.io/badge/unit%20tests-29%20passing-2EA043?style=flat-square" />
</p>
<p>
  <img alt="Last commit" src="https://img.shields.io/github/last-commit/hackerjinuu/sakuratv-app?style=flat-square&color=E50914" />
  <img alt="Repo size" src="https://img.shields.io/github/repo-size/hackerjinuu/sakuratv-app?style=flat-square&color=555" />
  <img alt="Stars" src="https://img.shields.io/github/stars/hackerjinuu/sakuratv-app?style=flat-square&color=F5C518" />
</p>

[Screenshots](#-screenshots) · [Features](#-features) · [Architecture](#-architecture) · [Design system](#-design-system) · [Performance](#-performance) · [Build](#-build--run)

</div>

---

## 📱 Screenshots

<table>
  <tr>
    <td align="center"><img src="docs/screenshots/home.png" width="200" alt="Home" /><br/><sub><b>Home</b></sub></td>
    <td align="center"><img src="docs/screenshots/detail.png" width="200" alt="Anime page" /><br/><sub><b>Anime page</b></sub></td>
    <td align="center"><img src="docs/screenshots/detail2.png" width="200" alt="Episodes and info strip" /><br/><sub><b>Info strip &amp; episodes</b></sub></td>
    <td align="center"><img src="docs/screenshots/watch.png" width="200" alt="Watch page" /><br/><sub><b>Watch</b></sub></td>
    <td align="center"><img src="docs/screenshots/explore.png" width="200" alt="Explore" /><br/><sub><b>Explore</b></sub></td>
  </tr>
</table>

## ✨ Features

| | |
|---|---|
| 🌸 **Spinning-logo intro** | The sakura blossom spins in from the splash screen, "SakuraTV" reveals letter by letter, then fades into Home. Home data and the first posters load during the intro. |
| 🏠 **Home** | Logo bar, pill tabs (Featured · Trending · Latest · Top Rated · Popular · My List), a Trending lead card, Continue Watching with progress, and star-rated rows. |
| 🎬 **Anime page** | Crisp wide **AniList banner** art, with the tapped poster flying into a sharp poster card (shared element). Then **Continue EP n** with a progress bar, the next episode's air time, My List / Like / Share, an info strip, and Episodes (with watched progress) · More Like This · Details. **Pull down to close.** |
| 🔔 **New-episode alerts** | Every few hours a background job checks AniList for new episodes of shows in My List and posts a notification that opens the episode. |
| 🧩 **Home-screen widget** | "Airing today": the day's popular episodes with covers, episode numbers and air times. |
| 📐 **Tablets & landscape** | Two columns on wide screens: artwork and actions beside the episode list, and the player beside the watch details. |
| ▶️ **Watch** | 16:9 player with fullscreen and picture-in-picture, Previous / Next / Share / Playback actions, Dub · Sub · Hindi audio, a server picker that marks failed servers, episode reactions, comments in a sheet, and the episode list with "Now playing". |
| 🔎 **Explore** | Search with filters and sorting, plus coloured genre tiles to browse by. |
| 💬 **Community** | News, a top comment, Coming Soon and Latest News. |
| 👤 **Accounts** | Login, register, forgot/reset password, profile with lists, history and security, and public profiles. |
| 🔄 **Logo refresh** | Pull to refresh turns the blossom with your finger, then spins it while loading. Loading spinners use the blossom too. |
| 🔐 **Secure sessions** | httpOnly cookie sessions stored with Android Keystore encryption, CSRF headers, and one automatic token refresh. |

## 🧱 Architecture

Single-activity Compose app with type-safe Navigation, ViewModels with `StateFlow`, and manual dependency injection through one `AppContainer`.

```mermaid
flowchart LR
    subgraph UI["🎨 UI · Jetpack Compose"]
        S[Screens<br/>Home · Detail · Watch · Explore · …]
        C[Sakura UI components<br/>cards · tabs · loaders]
    end
    subgraph State["🧠 State"]
        VM[ViewModels<br/>StateFlow]
        SM[SessionManager]
    end
    subgraph Data["📦 Data · AppContainer"]
        R[Retrofit + kotlinx.serialization]
        OK[OkHttp<br/>cookie jar · CSRF · refresh]
        COIL[Coil 3<br/>image cache]
    end
    subgraph Net["🌐 Network"]
        API[(SakuraTV API<br/>/api/*)]
        CDN[(Poster CDN)]
        EMB[(Allow-listed<br/>embed players)]
    end
    S --> VM --> R --> OK --> API
    S --> C
    VM --> SM --> OK
    C --> COIL --> CDN
    S -. locked WebView .-> EMB
```

**Session refresh**: an expired 15-minute access token is refreshed once and the request is retried, with no user action.

```mermaid
sequenceDiagram
    autonumber
    participant App as Screen / ViewModel
    participant I as SessionInterceptor
    participant API as SakuraTV API
    App->>I: request
    I->>I: add X-CSRF-Token from cookie
    I->>API: request
    API-->>I: 401 TOKEN_EXPIRED
    I->>API: POST /api/auth/refresh
    API-->>I: 200 + new session cookie
    I->>API: retry original request
    API-->>App: 200 data
```

**Navigation**

```mermaid
flowchart TD
    Intro([🌸 Intro]) --> Home
    subgraph Tabs[Bottom tabs]
        Home[🏠 Home] --- Explore[🔎 Explore] --- Community[💬 Community] --- Profile[👤 Profile]
    end
    Home --> Detail[🎬 Anime page]
    Explore --> Detail
    Detail -->|Play / episode| Watch[▶️ Watch]
    Detail -->|More Like This| Detail
    Watch --> Voice[🎙️ Voice artist]
    Watch --> User[Public profile]
    Profile --> Auth[🔐 Login · Register · Reset]
```

**Where the code lives** (lines of Kotlin, about 10k in total)

```mermaid
pie title Kotlin lines by area
    "Watch and comments" : 2003
    "UI kit and theme" : 1712
    "Core network and data" : 1652
    "Profile and account" : 856
    "Home" : 711
    "Anime page" : 634
    "Explore and search" : 515
    "Navigation" : 476
    "Auth" : 410
    "Other screens" : 821
```

## 🎨 Design system

The app has its own design system, **Sakura UI**, written down in [`docs/DESIGN.md`](docs/DESIGN.md). It's based on research into how Netflix, Apple TV, Disney+, Spotify and Crunchyroll build clean, calm interfaces.

| Token | Values |
|---|---|
| **Colour** | Canvas `#0A0A0B` → surfaces `#121214` `#18181B` `#202024` `#2A2A2F` · one accent, Sakura red `#E50914` · gold `#FACC15` for ratings only |
| **Type** | **Sakura Display**, our own drawn display font (built with [`tools/font/build_display_font.py`](tools/font/build_display_font.py)), for the logo and headings · **Geist** for body text |
| **Spacing** | 4 dp grid · 20 dp screen margin |
| **Radius** | 8 chips · 12 buttons · 16 cards · 24–28 sheets |
| **Motion** | `spatialCalm` spring (no bounce, ~500 ms) for pages and shared elements · `effects` 250 ms ease-out for fades · press feedback under 150 ms · respects *Remove animations* |

<p align="center"><img src="tools/font/specimen.png" alt="Sakura Display specimen" width="720" /></p>

## ⚡ Performance

- **Full refresh rate:** the activity asks for the display's highest mode. Measured at **120 Hz** while scrolling on a OnePlus.
- **Baseline Profile:** the `:baselineprofile` module records startup, Home and Explore scrolling, and opening an anime page, then ships the profile in the release build.
- **No idle redraws:** cheap "blur" by loading a 24×36 image and scaling it up, scroll effects read state in `graphicsLayer {}` lambdas, and models are stable (`@Immutable`).
- **R8 release build:** about 3.5 MB, starting in about 0.3 s on a Redmi Note 9 Pro. The intro holds 60 fps there.

```mermaid
xychart-beta
    title "APK size (MB)"
    x-axis ["Debug build", "Release build (R8)"]
    y-axis "MB" 0 --> 24
    bar [22, 3.5]
```

## 🗂️ Project structure

```text
sakuratv-android/
├── app/
│   └── src/main/java/tv/sakura/app/
│       ├── core/          # AppContainer, network (Retrofit, OkHttp, cookies, CSRF), data models, session
│       ├── feature/       # home, detail, watch, search, browse, community, profile, auth, help, …
│       ├── navigation/    # type-safe routes, AppRoot, floating tab bar
│       └── ui/            # Sakura UI: theme tokens, motion, cards, tabs, loaders, intro
├── baselineprofile/       # Macrobenchmark + Baseline Profile generator
├── docs/                  # DESIGN.md, README assets and screenshots
└── tools/font/            # Sakura Display font build script and specimen
```

## 🛠️ Build & run

**Requirements:** a recent Android Studio with AGP 9.4 support, JDK 17, and the Android SDK (compileSdk 37).

```bash
git clone https://github.com/hackerjinuu/sakuratv-app.git
cd sakuratv-app

./gradlew :app:assembleDebug            # debug APK
./gradlew :app:installDebug             # install on a connected device
./gradlew :app:testDebugUnitTest        # 29 unit tests
./gradlew :app:assembleRelease          # R8 release with the Baseline Profile
./gradlew :app:generateBaselineProfile  # re-record the profile (needs an emulator or device)
```

Or open the folder in Android Studio and press **Run**. The app talks to `https://sakuratv-mu.vercel.app`, set as `SITE_URL` in [`app/build.gradle.kts`](app/build.gradle.kts).

> **Note:** the release build is signed with the debug key so it can be sideloaded over a debug install. Set up your own signing config before publishing to a store.

## 🧰 Tech stack

| Area | Library |
|---|---|
| UI | Jetpack Compose (BOM 2026.08), Material 3, shared-element transitions, predictive back |
| Navigation | Navigation Compose 2.9 (type-safe routes) |
| State | Lifecycle ViewModel + `StateFlow`, Kotlin coroutines 1.10 |
| Network | Retrofit 2.12, OkHttp 4.12, kotlinx.serialization 1.11 |
| Images | Coil 3.4 |
| Player | AndroidX WebKit (locked-down embed view), picture-in-picture |
| Startup | SplashScreen API, ProfileInstaller, Baseline Profile |
| Background | WorkManager (episode alerts), Glance (home-screen widget), AniList GraphQL |
| Testing | JUnit 4, MockWebServer, Macrobenchmark, UiAutomator |

## 🔗 Related

- 🌐 Website: [hackerjinuu/sakuratv](https://github.com/hackerjinuu/sakuratv)
- 🗄️ Backend: [hackerjinuu/sakuratv-backend](https://github.com/hackerjinuu/sakuratv-backend)

## 📄 Credits

- **Geist** font by Vercel, under the SIL Open Font License ([`app/src/main/assets/licenses/Geist-OFL.txt`](app/src/main/assets/licenses/Geist-OFL.txt)).
- **Sakura Display** font and the sakura logo were made for this project.
- Anime artwork in the screenshots belongs to its respective owners.

<div align="center">
<br/>
<img src="docs/assets/logo.png" width="40" alt="" /><br/>
<sub>Made with 🌸 and Jetpack Compose</sub>
</div>
