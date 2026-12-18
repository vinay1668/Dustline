<div align="center">

# DUSTLINE

**One thumb on the wheel. Two commanders on the clock.**

[**Download the Android APK**](../../releases/latest/download/Dustline.apk) &nbsp; · &nbsp; [Release notes and checksum](../../releases/latest) &nbsp; · &nbsp; [Build from source](#build-from-source)

Android 8+ &nbsp; / &nbsp; 80 missions &nbsp; / &nbsp; 10 regions &nbsp; / &nbsp; Offline

</div>

<p align="center">
  <img width="23%" src="docs/screens/0.4.0/road.png" alt="Desert camouflage and twin cannons on the Red Mesa highway">
  <img width="23%" src="docs/screens/0.4.0/chapter-4.png" alt="Infantry on the forest road">
  <img width="23%" src="docs/screens/0.4.0/commander.png" alt="A command tank at Frost Ridge">
  <img width="23%" src="docs/screens/0.4.0/chapter-8.png" alt="An explosion on the road through Storm Divide">
</p>

*Version 0.4.0. The first image is Android gameplay. The other three use the desktop game renderer with the HUD hidden, including a staged commander encounter. [Open the full gallery](docs/screens/0.4.0/README.md).*

The only road to the field hospital is blocked. Your first job is to open it. By the time you reach the capital, you'll be threading a convoy through artillery fire, protecting an evacuation route and hunting down the last command tanks.

Dustline is a portrait arcade shooter. Your rover fires straight ahead, so every lane change is also a choice about what to shoot. Stay on a fuel truck for another second, or break away to save your last point of armor?

## New in 0.4.0

- Rebuilt the rover, scouts, carriers, fuel trucks and tank turrets with modeled armor, hatches, grilles and stowage.
- Added desert, winter and woodland camouflage, with dust and paint wear.
- Added detailed pines, broadleaf trees, sandstone and granite. Mountain formations stay grounded and emerge through haze as you approach.
- Updated the title screen and launcher icon to match the new rover.

## Install and play

1. On an Android 8.0 or newer device with OpenGL ES 2.0, download **Dustline.apk** from the [latest release](../../releases/latest). The source archives are for developers.
2. Open the APK. If Android asks, allow the browser or file manager to install this app. You can turn that permission off again after installation.
3. Tap **Drive** and drag anywhere on the road. The guns fire automatically. Lift your thumb to hold your lane.

**No ads, accounts, purchases or trackers.** The game requests no Android permissions and works in airplane mode. Progress stays on the device. Install newer official APKs over the existing game to keep your save. Uninstalling removes local progress.

<details>
<summary>Verify a download</summary>

Download the APK and its matching <code>Dustline.apk.sha256</code> into the same directory. On Linux, run <code>sha256sum -c Dustline.apk.sha256</code>. With Android SDK Build Tools, run <code>apksigner verify --print-certs Dustline.apk</code>.

The official package is <code>io.dustline.game</code>. The release certificate SHA-256 fingerprint is

```text
7ff6d6e6fb5f540cec6992f957f9ec60124c2ad53fe6eba384423fd3f4f4fc05
```

</details>

## Read the road

| Look for | What to do |
| --- | --- |
| Yellow target marker | Prioritize the mission target. Surviving the road alone can still cost you the mission. |
| Blue crate | Shoot it to add a cannon, up to four. |
| Purple crate | Shoot it to add guided missiles, up to three launchers. |
| Green crate | Shoot it to repair two armor points. A full upgrade or repair pays bonus scrap. |
| Gold intel case | Drive over it. Bullets pass through. |
| Red lane | Move out before the artillery lands. A direct hit can knock off a cannon. |

**Overdrive** rewards eight consecutive kills with 3.8 seconds of faster fire. Leave more than 3.55 seconds between kills and the chain expires. Taking damage ends both the streak and the boost.

**The Garage** lets you spend scrap on armor, cannon damage and fire rate. Each has ten permanent ranks. Crate upgrades last one run. Even a failed run banks scrap, so you can upgrade before a retry.

**Three stars** come from clearing a mission, keeping at least half your armor and opening three crates. Each newly earned star pays 20 scrap once. Replay a mission from **Missions** to improve your best result. Sound and camera shake have separate toggles in **Settings**.

## The campaign

Each region has eight operations. Break a convoy, intercept fuel trucks, shoot down drones, hunt a commander, stop carriers from breaching the base, collect intel and fight through a tank siege. The order changes across regions. Each finale ends with **two bosses sharing one 58-second clock** after the fuel quota is met.

| Missions | Region preview | What changes |
| --- | --- | --- |
| 01–08 | [Red Mesa](docs/screens/0.3.1/chapter-1.png) | Highway ambushes on the hospital route |
| 09–16 | [Frost Ridge](docs/screens/0.3.1/chapter-2.png) | Ice slows lane changes |
| 17–24 | [Blackout City](docs/screens/0.3.1/chapter-3.png) | Drones return fire after dark |
| 25–32 | [Emerald Basin](docs/screens/0.3.1/chapter-4.png) | Infantry ambushes in the undergrowth |
| 33–40 | [Cinder Works](docs/screens/0.3.1/chapter-5.png) | A second artillery strike follows the first |
| 41–48 | [Azure Coast](docs/screens/0.3.1/chapter-6.png) | Armored reserves reinforce the coast road |
| 49–56 | [Copper Valley](docs/screens/0.3.1/chapter-7.png) | Mines trail enemy formations |
| 57–64 | [Storm Divide](docs/screens/0.3.1/chapter-8.png) | Armed drones overlap with frequent artillery |
| 65–72 | [Port Ash](docs/screens/0.3.1/chapter-9.png) | Reserve tanks cover the harbor approach |
| 73–80 | [Last Capital](docs/screens/0.3.1/chapter-10.png) | Double strikes and armed drones guard the final exit |

## Build from source

Use **JDK 17**, **Android SDK Platform 34** and **Build Tools 34.0.0**. Open the repository root in Android Studio or set `ANDROID_HOME` to the SDK directory. The Gradle 8.5 wrapper and game assets are included. The first build needs network access to resolve build dependencies.

```sh
./gradlew assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell am start -n io.dustline.game.debug/io.dustline.game.MainActivity
```

The debug build uses a separate app ID and save. Run `./scripts/check.sh` for JVM tests, Android lint and a debug APK. With a populated cache, add `--offline`. On Windows use `gradlew.bat testDebugUnitTest lintDebug assembleDebug`.

`./gradlew assembleRelease` produces an unsigned APK under `app/build/outputs/apk/release/`. Sign your own builds with your own Android key. The official signing key stays outside the repository.

### Where to change things

| Source | Responsibility |
| --- | --- |
| [Operations.kt](app/src/main/java/io/dustline/game/Operations.kt) | Mission order, quotas, enemy strength, road length and timers |
| [Campaign.kt](app/src/main/java/io/dustline/game/Campaign.kt) | Fixed-step combat, AI, collisions, rewards and upgrades |
| [Dashboard.kt](app/src/main/java/io/dustline/game/Dashboard.kt) and [MainActivity.kt](app/src/main/java/io/dustline/game/MainActivity.kt) | Touch input, HUD, navigation, audio and local saves |
| [Highway.kt](app/src/main/java/io/dustline/game/Highway.kt), [Fleet.kt](app/src/main/java/io/dustline/game/Fleet.kt) and [Effects.kt](app/src/main/java/io/dustline/game/Effects.kt) | OpenGL ES scenery, vehicle meshes, shaders, smoke and impacts |
| [Campaign tests](app/src/test/java/io/dustline/game) | Steering simulations across all 80 missions, objective rules and progression |
| [Mission text](app/src/main/res/values/strings.xml) | Briefings, region names, objectives and interface copy |

See the [game rules](docs/product.md), [architecture](docs/architecture.md), [design decisions](docs/decisions.md) and [test results](docs/status.md).

<details>
<summary><strong>Art and sound workshop</strong> · Blender scene, mesh export, textures and audio</summary>

<p align="center"><img width="52%" src="art/chase.png" alt="Studio render of the solar-yellow rover from behind"></p>

The [editable Blender scene](art/Dustline.blend) is included. The studio render above uses separate lighting. [forge.py](art/forge.py) builds the models, bakes ambient occlusion and writes the compact mesh data read by the game. The cover, distant horizons and [wilderness atlas](art/imagery.md) use AI-generated artwork. Vehicles, roadside geometry, effects and sound are generated from project code.

The following optional commands overwrite generated files, including the Blender scene. Save hand edits separately first. The tools used were Blender 5.0.1 and Python 3 with NumPy and Pillow. The audio script uses only the Python standard library.

```sh
blender -b --factory-startup -t 8 -P art/forge.py
python3 art/surfaces.py
python3 art/turbulence.py
python3 scripts/sounds.py
```

</details>

## Feedback and credits

When reporting a bug, include the mission number, the steps that triggered it, and what you expected to happen. Leave personal information and device identifiers out of screenshots and logs.

Dustline uses the [Inter typeface under the SIL Open Font License](app/src/main/assets/inter_license.txt) and the [Gradle wrapper under Apache 2.0](gradle/wrapper/LICENSE.txt).
