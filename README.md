# TS18 Launcher

[简体中文](README_CN.md) · [Download APK](https://github.com/rickail1/ts18-launcher/releases) · [Changelog](CHANGELOG.md)

## Home screen and dock

You can replace the shortcuts along the bottom with other apps.

![Day mode showing central Adelaide, speed, the advisory speed limit and Bluetooth lyrics](docs/en/day.png)

## Bluetooth music, radio and calls

**Bluetooth music**　When you play music on your phone, the launcher shows the song title, artist and playback progress. If the head unit receives lyrics, it displays one line at a time in sync with the music. Tap play to pause or resume, or use the left and right buttons to change tracks. Adjust the spectrum bars, rotation speed and beat effects under **Settings → Visualizer**.

**Night mode**　Tap the clock in the top left to switch between day and night colours. If your head unit receives the headlight signal, choose **Headlights** under **Settings → Theme**.

![Night mode with a dark map and music visualizer](docs/en/night.png)

**Radio**　Switch to the radio and the music card becomes a tuner. Tap the band button to switch between FM and AM. Use the left and right buttons to seek stations.

![FM tuner showing the current frequency, a scrollable row of presets and seek buttons](docs/en/radio.png)

**Bluetooth calls**　Answer and decline buttons appear when a call comes in.

![Home screen with controls for an incoming call](docs/en/call.png)

The positions, speeds, speed limits, music, stations and calls shown above are simulated.

## Installation and first use

1. Download the APK from [Releases](https://github.com/rickail1/ts18-launcher/releases), copy it to the head unit and install it.
2. New installations start in English. To switch to Chinese, go to **Settings → Language**.
3. Grant the requested permissions. Location provides your position and speed. The audio recording permission powers the visualizer bars.

## Import your own offline maps

The APK comes without maps. You can add road maps and speed limits separately.

| What you want to see | File to prepare | Under Settings → Offline maps |
| --- | --- | --- |
| Roads, street names and your position | A [Mapsforge](https://download.mapsforge.org/maps/v5/) `.map` file | Import map |
| Advisory speed limits | An OpenStreetMap `.osm.pbf` file for the same area, available from [Geofabrik](https://download.geofabrik.de/) | Import speed limits |

![Offline maps with separate import buttons and a speed unit selector](docs/en/import.png)

Put the files on a USB drive or in the head unit’s local storage. Select each file separately in the file picker. Once the import succeeds, you can unplug the drive or delete the original files.

The launcher keeps its own copies of the data. You can replace or remove each dataset independently.

## Compatibility

TS18 Launcher is designed for TS18 Android head units and requires Android 10 or later.

Bluetooth media, lyrics, calls, headlight integration, radio and audio effects depend on services already installed on the head unit, usually supplied by the factory firmware.

File import requires a working file manager.

Use your vehicle’s speedometer for speed and follow posted speed limits.

[Build and test locally](BUILD.md) · [Third-party resources](THIRD_PARTY.md) · [MIT licence](LICENSE)

Map data © [OpenStreetMap contributors](https://www.openstreetmap.org/copyright) · [ODbL 1.0](https://opendatacommons.org/licenses/odbl/1-0/)
