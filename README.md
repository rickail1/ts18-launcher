# TS18 Launcher

[简体中文](README_CN.md) · [Download the APK](https://github.com/rickail1/ts18-launcher/releases) · [Changelog](CHANGELOG.md)

TS18 Launcher is a home screen for TS18 Android head units. Keep your map in view while you change tracks, tune the radio or answer a call. You can customize the dock at the bottom of the screen with the apps you use most.

![Day mode in central Adelaide with a street map, speed, speed limit and synced lyrics](docs/en/day.png)

## Music, radio and calls

**Bluetooth music**

When you stream music from your phone, you’ll see the track title, artist and playback progress on the home screen. If your head unit receives lyrics, they appear one line at a time, in sync with the music.

Tap the centre button to play or pause. Use the buttons on either side to skip tracks. Under **Settings → Visualizer**, you can adjust the spectrum bars, change how fast the ring spins and set how strongly it pulses to the beat.

**Night mode**

Tap the clock in the top left to switch between day and night mode. If your head unit can tell when the headlights are on, set **Settings → Theme** to **Headlights** to switch automatically.

![Night mode with a dark map and a music visualizer](docs/en/night.png)

**Radio**

When you switch to the radio, the tuner takes the place of the music player. Tap the band selector to switch between FM and AM. Use the arrows to find the previous or next station.

![FM radio with the current frequency, a scrollable row of presets and seek buttons](docs/en/radio.png)

**Bluetooth calls**

Answer or decline incoming calls from the banner at the top of the screen.

![Incoming call banner with answer and decline buttons above the map](docs/en/call.png)

The screenshots use sample locations, speeds, speed limits, tracks, radio stations and calls.

## Getting started

1. Download the APK from [Releases](https://github.com/rickail1/ts18-launcher/releases), copy it to your head unit and install it.
2. The launcher opens in English on first use. To switch to Chinese, go to **Settings → Language**.
3. Grant the requested permissions. The launcher uses your location to show your position and speed. It needs Android’s audio recording permission to animate the visualizer in time with the music.

## Offline maps

Maps aren’t bundled with the app. You can start with a road map and add speed limits later.

Save the files to a USB drive or your head unit’s internal storage. Open **Settings → Offline maps**, then choose the import option for each file.

| To display | File you’ll need | Tap |
| --- | --- | --- |
| Roads, street names and your location | A [Mapsforge](https://download.mapsforge.org/maps/v5/) `.map` file for your area | **Import map** |
| Speed limits | An OpenStreetMap `.osm.pbf` file covering the same area, available from [Geofabrik](https://download.geofabrik.de/) | **Import speed limits** |

![Offline map settings with separate import buttons for maps and speed limits and a choice of km/h or mph](docs/en/import.png)

Once the import finishes, you can unplug the USB drive or delete the original files. The launcher stores the data on your head unit, so you can replace or remove the map and speed limits independently.

## Compatibility

TS18 Launcher requires a **TS18 head unit running Android 10 or later**. You’ll also need a file manager to import maps.

Support for Bluetooth audio, lyrics, calls, automatic night mode, radio and sound effects depends on the services your head unit provides. These usually come with the factory firmware.

Rely on your vehicle’s speedometer and follow posted speed limits.

[Build and test locally](BUILD.md) · [Third-party resources](THIRD_PARTY.md) · [MIT licence](LICENSE)

Map data © [OpenStreetMap contributors](https://www.openstreetmap.org/copyright) · [ODbL 1.0](https://opendatacommons.org/licenses/odbl/1-0/)
