# Changelog

## v1.0.0

- Added an English interface.
- Replaced the bundled map with support for local imports. You can import a `.map` road map and an `.osm.pbf` file for speed limits from a USB drive or your head unit’s storage. You can replace or remove either one independently.
- Added a choice of km/h or mph for both vehicle speed and speed limits.
- Fixed an issue where the frequency display could block taps on the radio’s band selector.

## v1.0.0-beta.4 · 2026-12-17

- Added beat controls and improved the timing of the inner ring’s pulse.

## v1.0.0-beta.3 · 2026-12-17

- Restored the animation that makes the inner ring pulse to the beat.

## v1.0.0-beta.2 · 2026-12-17

- The map and music visualizer now refresh in sync with the display, up to 60 FPS. Actual frame rates depend on the hardware and system load.
- Between GPS fixes, the map uses speed, acceleration and heading to estimate movement for up to one second. It stops predicting movement when the vehicle stops. The launcher still uses measured GPS positions to identify roads and look up speed limits.
- The launcher now caches nearby roads and labels and draws the compass as part of the map. You can still tap the compass to change the map orientation.
- The visualizer now samples audio independently of the display refresh cycle and draws each frame using the latest sample to reduce lag.

## v1.0.0-beta.1 · 2026-12-16

First public beta, Android build 25.

- Added five dock shortcuts linked to individual Android app components. Long-press a shortcut to replace it or swap it with another one.
- Added track details, single-line lyrics, day and night colours and an adjustable spectrum visualizer to the Bluetooth music player.
- Included roads and speed limits for Greater Adelaide. Downloads covered roads across Australia and speed limits on the mainland.
- Added a scrollable list of stations reported by the factory radio, along with controls to request the latest status, retry a request and diagnose connection issues.
