# Changelog

## v1.0.0

- Added an English interface.
- Removed bundled maps. Import, replace or remove `.map` road maps and `.osm.pbf` speed limit data separately from local storage or USB drives.
- Display speed and advisory speed limits in km/h or mph.
- Fixed a radio display issue that could block taps on the band button.

## v1.0.0-beta.4 · 2026-12-17

- Added beat controls and improved how the inner ring pulses in time with the music.

## v1.0.0-beta.3 · 2026-12-17

- Restored the inner ring’s beat animation.

## v1.0.0-beta.2 · 2026-12-17

- Synchronized the map and visualizer with the display refresh cycle at up to 60 FPS. Actual frame rates depend on hardware and workload.
- Between GPS fixes, the map predicts up to one second of movement using speed, acceleration and heading. Prediction stops when the vehicle stops. Road and speed limit lookups still use measured positions.
- Reused nearby road and label rendering and drew the compass with the map. Tap the compass to switch orientation.
- Sampled the spectrum independently and used the most recent data when drawing to reduce backlog and lag.

## v1.0.0-beta.1 · 2026-12-16

First public beta, Android build 25.

- Added five component-based shortcuts with long-press replacement and swapping.
- Added track information, single-line lyrics, day and night colours and an adjustable spectrum to the Bluetooth music card.
- Bundled Greater Adelaide roads and advisory speed limits, with downloads for nationwide roads and mainland Australian speed limits.
- Built a horizontally scrollable list from frequencies returned by the factory radio and added status requests, retries and diagnostics.
