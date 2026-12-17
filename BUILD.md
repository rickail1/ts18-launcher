# Building TS18 Launcher on Windows

## Set up your environment

Install Python 3.10 or later, a full JDK and the Android SDK. Set `JAVA_HOME` to the JDK root and make sure you can run `java` and `javac` from PowerShell.

The build scripts use `ANDROID_HOME` or `ANDROID_SDK_ROOT` to find the Android SDK. If you keep the platform file or build tools elsewhere, set the corresponding environment variable.

| Component | Default path relative to the SDK root | Override |
| --- | --- | --- |
| Android platform | `platforms/android-29/android.jar` | Set `ANDROID_JAR` to the path of the JAR file. |
| Build tools | `build-tools/36.0.0` | Set `TS18_TOOLS` to the build tools directory. |

## Run the tests and build the APK

Open PowerShell in the repository root and run `python build.py`. The script runs the offline tests before building the APK. To run just the tests, use `python build.py test`.

The first build creates a local signing key in `.local/`. Keep this key out of version control.

## Try the build

- **On your head unit**, install the file ending in `-debug.apk` from `dist/`. Android won’t let you install it over an official release because the signing keys differ.
- **On your computer**, open `dist/preview.html` to try the interface with simulated apps, locations and media.
- **To check the UI**, open `dist/replay.html` in a browser. If the page title starts with `PASS`, the replay succeeded. You’ll still need a head unit to test factory services, the file picker and USB drives.

## Project layout

| Path | Contents |
| --- | --- |
| `work/desk/` | Home screen, head unit integration, map imports and packaging scripts |
| `work/probe/CloudCaption.java` | Track metadata and lyrics |
| `work/maps/` | Map libraries, test data and licence notices |
| `outputs/TS18-Record.html` | HTML template used to build the launcher |
| `tests/` | Offline tests |

The build reads the version from `work/desk/AndroidManifest.xml`. Run `python work/desk/version.py` to see the Git tag, release title, APK filename and whether the build is a prerelease.

<details>
<summary>Managing the Australian map source</summary>

Create an empty file named `AU.map` (0 bytes). Go to **Offline maps → Import map** and select it. If the file contains any data, the launcher treats it as a regular map.

Once the source is enabled, you can download Australian road maps and speed limits, check for updates manually or turn on weekly checks.

</details>
