# Mizzle

A no-nonsense weather app for the UK. Tells you, in big letters, whether it's about to rain.

- **Rain in X minutes.** Met Office UKV model via [Open-Meteo](https://open-meteo.com) in 15-minute steps, free and with no key.
  Add a free [Tomorrow.io](https://www.tomorrow.io/weather-api/) key in Settings for minute-by-minute rain over the next hour.
- Hourly and 7-day forecast, Met Office warnings, rain radar ([RainViewer](https://www.rainviewer.com)).
- Home-screen widget.
- Alerts (checked about every 15 minutes): rain or snow about to start, heat, frost, gales, Met Office warnings.

## Install

1. Open the [latest release](../../releases/latest) on your phone and download `Mizzle.apk`.
2. Open it. Android will ask you to allow installs from your browser or files app; allow it.
3. Updates: download the newer APK and install it over the top.

Every push to `main` builds a new APK via GitHub Actions.

## Data

Weather data by Open-Meteo.com (CC BY 4.0), including Met Office UKV. Warnings © Met Office.
Radar by RainViewer. Map © OpenStreetMap contributors. Optional nowcast powered by Tomorrow.io.
Personal, non-commercial use.
