<div align="center">

<img src="docs/logo.svg" width="112" alt="Mizzle logo" />

# Mizzle

**Weather for the UK, in big letters.**<br/>
Tells you when it's about to rain, down to the minute, and doesn't waste your time with anything else.

[![Download](https://img.shields.io/github/v/release/manor7777/Mizzle?label=download&style=for-the-badge&color=1E88FF)](https://github.com/manor7777/Mizzle/releases/latest)
[![Build](https://img.shields.io/github/actions/workflow/status/manor7777/Mizzle/build.yml?branch=main&style=for-the-badge)](https://github.com/manor7777/Mizzle/actions/workflows/build.yml)
![Android 8.0+](https://img.shields.io/badge/Android-8.0%2B-3DDC84?style=for-the-badge&logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-Compose-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white)

<img src="docs/banner.svg" width="720" alt="Rain in 12 minutes. Plenty of time to get the washing in." />

</div>

---

## Why Mizzle?

*Mizzle* (n.): the British word for mist and drizzle at the same time. That fine wet stuff that doesn't look like much and soaks you anyway.

Most weather apps bury the one thing you actually want to know. Mizzle puts it front and centre: **is it going to rain, and when?** It's tuned for the UK, using the Met Office's own high-resolution model, and it's free: no ads, no account, no tracking.

## Screenshots

<p align="center">
  <img src="docs/screenshots/home.png" width="200" alt="Home screen: Dry for now. Rain in 18." />
  <img src="docs/screenshots/search.png" width="200" alt="Search with saved places" />
  <img src="docs/screenshots/appearance.png" width="200" alt="Appearance settings" />
  <img src="docs/screenshots/alerts.png" width="200" alt="Alert settings" />
</p>

## Features

### 🌧️ Rain, to the minute
- **"Rain in 12 minutes"** from the Met Office UKV 2 km model, in 15-minute steps. Free, with no sign-up.
- Add a free **Tomorrow.io** key for **minute-by-minute** rain over the next hour, blended into the Met Office data beyond that.
- Rain chart covering the next **1, 2, 3 or 6 hours**.
- Animated **rain radar**.

### 🔔 Alerts that are actually useful
| | |
|---|---|
| ☔ **Rain starting soon** | Heads-up before rain or snow starts |
| 🌅 **Daily forecast** | A morning summary at a time you choose |
| ⚠️ **Met Office warnings** | Yellow, amber and red warnings for your area |
| ⛈️ **Thunderstorms** | Storms forecast nearby |
| 🌂 **Take an umbrella** | When rain is likely during the day |
| 🥶 **Frost and freezing days** | Scrape-the-car warnings the evening before |
| 💨 **High winds** | Strong gusts in the next few hours |
| 🔥 **Hot days and heatwaves** | Including 3-days-in-a-row heatwave detection |
| 🧴 **Sunscreen** | When the UV index gets high |
| 😷 **Air quality** | European AQI forecasts |
| ❄️ **Snow day** | When snow will settle tomorrow |
| ✏️ **Your own alerts** | Any measure, above or below any value, any time |

Every alert has its own on/off switch, time and threshold.

Mizzle checks the weather about every 15 minutes, even while the phone is asleep. If a timed alert is missed (say the phone was off), it still arrives up to 4 hours late, even if that runs past midnight, and never twice.

**Rain countdown:** a silent notification that ticks down to rain starting or stopping. Swipe it away and it stays away for that spell.

### 🧺 Is it worth going out?
- **Washing line verdict**: when to hang it out and how long you've got, from rain, wind and humidity.
- **Best time to go out**: the driest, mildest two hours left today.
- **Compared with yesterday**: "4° colder than this time yesterday".

### 💬 Headlines with opinions
- Thousands of scrambled sayings that change every half hour.
- **Pull down to refresh** the weather and the words.
- **Press and hold** a headline to favourite it, ban it or share it as a picture.

### 📱 A widget that fits anywhere
- **Fully resizable**: from a tiny icon-and-temperature to a full dashboard with rain bars, hourly and daily forecasts.
- **Per-widget settings**: location, theme (including transparent and a starry nebula), opacity, text size and what to show.
- **Live icon widget**: a 1×1 widget that looks like an app icon and shows the weather and temperature.
- **Tap to open, or tap to refresh**: your choice.
- **Refreshes more often when rain is due**: every few minutes when it's about to start or stop.

### 🎨 Make it yours
- **Light, dark and pure black** (for AMOLED screens).
- Accent colours that **change with the weather**, or pick your own.
- Headline size and font.
- **Reorder or hide** every section of the main screen.
- **Details card**: humidity, UV, pressure, visibility, sunrise and sunset, air quality and more.

### 📍 Anywhere you like
- Uses your location automatically.
- **Search** any town or city and **bookmark** your favourites for one-tap switching.

### 💾 Back up and restore
Export all your settings to a file, including your API key, alerts and saved places, and restore them on a new phone.

## Install

1. On your phone, open the **[latest release](https://github.com/manor7777/Mizzle/releases/latest)** and download `Mizzle.apk`.
2. Open it. Android will ask to allow installs from your browser or files app: allow it.
3. Allow location (for local weather) and notifications (for alerts).

**Updating:** download the newer APK and install it over the top. Your settings are kept.

### Optional: minute-by-minute rain
1. Sign up for a free key at [tomorrow.io](https://www.tomorrow.io/weather-api/) (on a computer, or with *Desktop site* turned on in your phone's browser).
2. Copy your key from **Development → Keys**.
3. In Mizzle: **Settings → Tomorrow.io API key → Save**.

The key is stored only on your phone.

## Where the data comes from

| | Source | Cost |
|---|---|---|
| Forecasts and 15-minute rain | [Open-Meteo](https://open-meteo.com), using the **Met Office UKV** model | Free, no key |
| Minute-by-minute rain *(optional)* | [Tomorrow.io](https://www.tomorrow.io) | Free tier, your own key |
| Weather warnings | [Met Office](https://www.metoffice.gov.uk/weather/warnings-and-advice/uk-warnings) | Free |
| Air quality | [Open-Meteo Air Quality](https://open-meteo.com/en/docs/air-quality-api) | Free, no key |
| Radar | [RainViewer](https://www.rainviewer.com) | Free |
| Maps and place search | [OpenStreetMap](https://www.openstreetmap.org) and Open-Meteo Geocoding | Free |

## Privacy

- No ads, no analytics, no accounts.
- Your location goes only to the weather services above, to get your forecast.
- Settings stay on your phone. The backup file is yours; it contains your API key, so keep it private.

## Building it yourself

Every push to `main` builds a signed APK with GitHub Actions and publishes it as a release.

The build needs four repository secrets for signing: `MIZZLE_KEYSTORE_B64`, `MIZZLE_KEYSTORE_PASSWORD`, `MIZZLE_KEY_ALIAS` and `MIZZLE_KEY_PASSWORD`.

Built with Kotlin, Jetpack Compose, Glance (widgets), WorkManager and DataStore.

## Credits

Weather data by [Open-Meteo.com](https://open-meteo.com) (CC BY 4.0), including Met Office UKV.
Warnings © Met Office. Radar by RainViewer. Map data © OpenStreetMap contributors.
Optional nowcast powered by Tomorrow.io.

<div align="center">
<br/>
<sub>Made in the UK, where it's probably raining.</sub>
</div>
