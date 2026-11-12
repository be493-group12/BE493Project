# Vela (BE 493, Group 12)

Android app for the guided home breast-ultrasound prototype. It has two sides:

- **The patient app**, built from the Figma screens: sign in, Overview, How to scan, the guided
  scan with coverage map and prompts, My scans, My information.
- **Developer options**, a set of pages that talk straight to the probe and the SonoStar SDK:
  live image, gain / depth / mode, every SDK function with a Call button, the analysis numbers,
  the guidance thresholds, recordings, and an IMU preview.

The app only shows data from real hardware. Without the SonoStar probe connected there is no
picture, a scan cannot be started, and the IMU page stays empty. For presentations or emulator
testing there is an off-by-default **Demo mode** (Developer options > Guidance) that switches
on a simulated probe and IMU.

> Vela is a student prototype. It is not a medical device and does not diagnose anything.


## 1. Open and run it

1. Unzip. You get a folder named `Vela`.
2. Android Studio: **File > Open**, choose the `Vela` folder (the one containing `settings.gradle.kts`).
3. Wait for "Gradle sync" to finish (bottom bar). The first time it downloads Gradle and the
   libraries, which can take several minutes.
4. Pick a device in the toolbar and press the green **Run** arrow.
   The screens are designed for a tablet held sideways, so a tablet emulator is best:
   **Device Manager > + > Pixel Tablet**. A phone works too (the side menu becomes a menu button).
5. On the sign-in screen tap **Developer: continue with the demo account**, or create an account
   (accounts are stored only on the device).

Without the probe the app will say "Probe unavailable" and the Begin scan button stays
disabled. To try the scan flow anyway, turn on **Developer options > Guidance > Demo mode**.


## 2. If the sync or build fails

Nobody has run a Gradle build of this project yet (see section 8), so the first sync is the
most likely place for trouble. The usual causes and fixes:

| Message mentions | Fix |
|---|---|
| "Android Gradle plugin version 9.0.1 ... not supported" or asks to upgrade/downgrade | Accept Android Studio's offer (**AGP Upgrade Assistant**), or update Android Studio via **Check for Updates**. |
| Compose compiler / Kotlin version mismatch | In the top-level `build.gradle.kts`, set the `org.jetbrains.kotlin.plugin.compose` version to the Kotlin version named in the error. |
| "Failed to find target android-36" / compileSdk | Click the install link in the error, or **Tools > SDK Manager** and install *Android 16 (API 36)*. |
| JDK / "Unsupported class file major version" | **Settings > Build, Execution, Deployment > Build Tools > Gradle > Gradle JDK**: choose the bundled `jbr-21`. |
| Could not resolve a library | Check the internet connection, then **File > Sync Project with Gradle Files**. |

If it is something else, copy the red text from the **Build** window and send it over; those
errors are usually a one-line fix.


## 3. Connect the real SonoStar probe

1. Find the vendor's demo project (`WirelessUSDemo`) inside the SDK download. Open its
   `app/libs` folder.
2. Copy **every `.aar` and `.jar`** from there into this project's `app/libs` folder.
3. Open the demo's `app/build.gradle` and look at its `dependencies { ... }` block. If it has
   `implementation` lines for libraries that are not in this project's `app/build.gradle.kts`,
   copy them in (there is a marked place for them). A local `.aar` cannot bring its own
   dependencies along, so a missing one shows up as a crash when the SDK screen opens.
4. Compare the demo's `AndroidManifest.xml` `<uses-permission>` lines with this project's and
   add any that are missing.
5. **File > Sync Project with Gradle Files**, then Run **on the tablet** (the emulator cannot
   reach the probe's Wi-Fi).
6. On the tablet, join the probe's Wi-Fi network in Android's Wi-Fi settings first.
7. Open **Developer options > SDK**. It shows whether the SDK was found, which permissions are
   missing (with a button to ask for them), the Wi-Fi name, and whether frames are arriving.

How the app uses the SDK: `imaging/SonoStarSdk.kt` looks the SDK classes up by name at run time
(`com.sonoptek.wirelessusgkit.open.USSetting`, `USUtil`, `USCallback`, and
`...view.USFragment`). That is why the project builds without the SDK. If the SDK tab reports
"Classes not found" after you copied the files, the class names in your SDK version differ:
open the `.aar` in Android Studio, find the real names, and change the four constants at the
top of `SonoStarSdk.kt`.

If the app crashes as the SDK screen starts with a message about a *theme* or *style*, change
the `parent` in `app/src/main/res/values/themes.xml` to the one the demo project uses.


## 4. Developer options

Shown in the side menu in debug builds (which is what Run in Android Studio makes). In a
release build, open **Help** and tap the version number 7 times.

| Page | What it is for |
|---|---|
| **Imaging** | Live picture ("App view" is Vela's own drawing of the frames; "SDK view" is the vendor's screen with its measure and annotate tools). Probe source, gain, depth, dynamic range, enhancement, focus, mode, harmonic, exam presets, freeze, snapshot, record, frame-rate cap. |
| **SDK** | Status and permissions, plus a searchable list of every public SDK function. Type arguments, press Call, read the result. Good for finding out what a function does before writing code against it. |
| **Analysis** | The numbers the guidance is built on: *contact* (how much of the picture is tissue rather than air) and *motion* (how much the picture changed since the last frame), with graphs and a brightness histogram. |
| **Guidance** | The thresholds that turn those numbers into prompts, scan options (recording, live image during a patient scan), and the simulated probe's controls. |
| **Recordings** | Start and stop recordings, browse them frame by frame, delete them. |
| **IMU** | The rotating box from `imu_3d.py`, with Tare and Invert. Empty until a real sensor is connected (simulated readings in demo mode only). |
| **Log** | What the app and SDK have been doing. Same lines appear in Logcat under the tag `Vela`. |

**Tuning for the real probe.** The default thresholds were set against the simulated picture.
With the real probe, open Analysis, note the contact and motion values with the probe in air,
on gel held still, sweeping slowly, and sweeping fast, then set the thresholds on the Guidance
page between those values.


## 5. How the patient side behaves

- A scan covers 12 radial sweeps (clock positions), then behind the nipple, then the tail
  toward the armpit. This matches the How to scan pages.
- Time counts toward a region only while contact is good and the speed is in range. Otherwise
  the prompt says what to change ("Place the probe on your skin", "Slow down", "Keep moving").
- By default the patient does **not** see the ultrasound picture, only guidance (from the
  Nov 11 deck). Developers can turn the picture on in Guidance.
- A scan cannot be marked complete until every region is covered. Ending early saves it as
  **incomplete** and flags it in My scans.
- Coverage is currently **time-based per region**: the app knows the probe has good contact and
  is moving at a sensible speed, but not *where* it is. The patient is trusted to follow the
  highlighted region. Real position tracking is the IMU work in section 7.
- Accounts, measurements and scan history are stored only on the tablet. Nothing is uploaded.
  Care team, Appointments and messages are sample content.


## 6. Recordings

Each recording is a folder of numbered pictures plus `frames.csv` (one row per picture: time,
probe settings, contact, motion, and the IMU quaternion when an IMU source is on).

They are saved on the tablet under
`Android/data/com.group12.vela/files/recordings/`. To copy them to the Mac: Android Studio
**View > Tool Windows > Device Explorer**, browse to that folder, right-click, **Save As**.

PNG keeps the pixels exact (choose it in Guidance if the frames will be used to develop an
algorithm); JPEG is much smaller.


## 7. Adding the real IMU later

The app already has the plumbing: `imu/ImuManager.kt` takes orientation readings from an
"IMU source", applies tare and invert exactly as `imu_3d.py` does, and feeds the 3D box, the
"keep the probe flat" prompt and the recordings. Today the only source is a simulated one, available in demo mode.

1. **Choose the connection.** `imu_3d.py` reads the Yost sensor over USB serial on the Mac. On
   the tablet that is either a USB-OTG cable plus the `usb-serial-for-android` library, or
   Bluetooth if the sensor supports it.
2. **Write one class** that implements `ImuSource` and passes each quaternion (X, Y, Z, W) to
   `publish()`. Add it to `ImuChoice` in `core/SettingsStore.kt` and to `sourceFor()` in
   `ImuManager.kt`. The IMU page, the tilt prompt and the recordings then use the real sensor
   with no other change.
3. **Position.** An IMU alone gives a trustworthy angle but its position drifts within
   seconds. The Xia paper in the project files combines the IMU angle with motion measured from
   the ultrasound images. Recordings already hold both per frame, so that method can be worked
   out offline in Python first.
4. **Then** replace the time-based coverage in `guidance/GuidanceEngine.kt` with coverage from
   the tracked position.


## 8. What has and has not been checked

Checked:

- Every Kotlin file compiles with the real Kotlin 2.2.10 compiler and the Compose compiler
  plugin against real Android and Compose libraries (0 errors, 0 warnings).
- The resources and manifest link with Android's `aapt2` tool.
- 18 unit tests pass (frame analysis, guidance rules, quaternion maths, bra sizing). Run them
  yourself by right-clicking `app/src/test` > **Run tests**.

Not checked:

- **A full Gradle build, and the app actually running.** The environment this was written in
  cannot download from Google's Maven servers or run an emulator. Expect some first-run fixes
  (section 2) and possibly layout problems that only show on a screen.
- **The real probe.** The SDK class and function names were checked against the vendor's
  `MainActivity.java` and match, but the app has not been run with the `.aar` or a probe.
  Section 3 says where to adjust.
- The contact and motion thresholds against real ultrasound images.
- The SDK view's own "save image" buttons, which may be blocked by newer Android storage
  rules. Vela's Snapshot and Record buttons do not depend on them.


## 9. Where things are in the code

`app/src/main/java/com/group12/vela/`

| Folder | Contents |
|---|---|
| `ui/` | Every screen. `ui/theme/Theme.kt` has the colours and fonts; `ui/components/` the shared buttons, cards and icons; `ui/dev/` the Developer options pages. |
| `imaging/` | The probe. `UltrasoundProbe.kt` is the common interface; `SonoStarProbe.kt` and `SonoStarSdk.kt` are the real probe; `SimulatedProbe.kt` the fake one; `FrameAnalyzer.kt` computes contact and motion; `FrameRecorder.kt` saves frames. |
| `guidance/` | `ScanPlan.kt` (the regions), `GuidanceEngine.kt` (numbers to prompts and coverage), `ScanRun.kt` (one scan in progress). |
| `imu/` | `ImuManager.kt` and `Quat.kt` (the maths from `imu_3d.py`). |
| `data/` | Accounts, measurements, scan history, bra sizing. |
| `core/` | Settings, the log, permissions, and `AppGraph.kt` which creates everything once. |

Fonts: DM Sans (SIL Open Font License, see `licenses/`).
