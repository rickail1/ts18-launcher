# Local builds and tests

The build scripts run on Windows. Install Python 3.10 or later, a full JDK and the Android SDK. Add `java` and `javac` to `PATH` and set `JAVA_HOME` to the JDK root.

By default, the scripts look for `platforms/android-29/android.jar` and `build-tools/36.0.0` under `ANDROID_HOME` or `ANDROID_SDK_ROOT`. To override these paths, set `ANDROID_JAR` to the platform file and `TS18_TOOLS` to the build tools directory.

Open PowerShell in the repository root. Run `python build.py test` for offline tests only. Run `python build.py` to run the tests and build the APK.

- Files ending in `-debug.apk` under `dist/` use a local signing key and cannot be installed over a release build. Keep the key generated in `.local/` on the first build out of version control.
- Open `dist/preview.html` on a computer to try the interface with simulated apps, locations and media.
- Open `dist/replay.html` to run the UI replay. A page title starting with `PASS` indicates success. Factory services, the file picker and physical USB devices still need testing on the head unit.

## Project layout

| Path | Contents |
| --- | --- |
| `work/desk/` | Launcher UI, head unit integration, map import and packaging |
| `work/probe/CloudCaption.java` | Media metadata and lyrics |
| `work/maps/` | Map dependencies, test data and licence notices |
| `outputs/TS18-Record.html` | Page template used by the build |
| `tests/` | Offline tests |

The version comes from `work/desk/AndroidManifest.xml`. Run `python work/desk/version.py` to see the tag, release title, APK filename and prerelease flag.

<details>
<summary>Australian map source maintenance and migration</summary>

Under **Offline maps → Import map**, select an empty file named `AU.map` with a size of 0 bytes. Once enabled, the source lets you download Australian roads and advisory speed limits, check for updates or enable weekly checks. A non-empty file with the same name is treated as a regular map.

</details>
