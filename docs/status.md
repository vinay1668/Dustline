# Dustline 0.4.0

This graphics update changes the rover, scout, carriers, tanker, tank turret, regional camouflage, vegetation, rock formations, menu art and launcher icon. Gameplay, saved progress keys and the campaign are unchanged.

## Mountain transition fix

Rock formations now remain at a fixed height as the road scrolls. The desktop renderer replayed 845 matching frames per build across Red Mesa, Frost Ridge, Azure Coast, Storm Divide and Emerald Basin, including terrain wraparound. No GL errors were reported. The 121 Emerald Basin control frames matched pixel for pixel. Android checks and the release build passed again.

## Verification

- Ran `./scripts/check.sh --offline assembleRelease`. All 12 JVM tests passed, including the new mesh integrity and RGBA texture checks. Lint reported zero errors and four warnings. The signed release APK passed alignment, v2 and v3 signature verification and requested no Android permissions.
- Rebuilt the 13-part mesh pack and studio scene in Blender 5.0.1. The desktop EGL harness rendered all ten regions plus two staged vehicle lineups without GL errors. See [game captures and previews](screens/0.4.0/README.md).
- Installed an isolated compatibility build over a previous development install. Verified the existing mission selection, title, steering, enemy rendering, weapon pickup and combat in Red Mesa. Observed 120-frame renderer samples measured 49–56 FPS at native resolution with 2× MSAA and no GL errors. A test run can earn normal scrap. No upgrade purchases or resets were performed.

## Next playtest

Check the forest and alpine regions on physical hardware during a sustained run. The cutouts reuse four source silhouettes, so watch for visible repetition, disappearing branches or distracting pop-in. Other hardware and long-session performance remain unverified.

# Dustline 0.3.1

The first public Android release uses package `io.dustline.game`, version code 7. The debug build has a separate application ID. All artwork, meshes and audio needed for play ship with the app.

## Verification

- Ran `./scripts/check.sh --offline assembleRelease`. All ten JVM tests passed. Lint reported zero errors and four warnings about orientation, backup compatibility and the custom view constructor. Verified APK alignment, v2 and v3 release signatures and the absence of requested permissions.
- The steering simulation cleared all 80 missions with earned upgrades and retries at different reaction intervals. Successful runs took 46 seconds for mission 1 and 123 seconds for mission 80. With the same progression, no steering cleared zero missions. Target seeking without evasion cleared 15 of the first 16 missions and four of the last 16.
- Tests also cover retained ratings, one-time payouts, upgrade limits, saved unlocks, intel pickups, breaches, streaks and the shared boss clock.
- Android playtesting of the development build covered launch, chapter selection and Red Mesa combat. A desktop EGL harness exercised the renderer across all ten regions. Open [the gallery](screens/0.3.1/index.html) locally to compare Android captures and HUD-free region previews. The previews include test explosions in regions one and eight.

## Next playtest

Check steering on ice at the transition to Frost Ridge, boss time pressure and the clarity of missed targets. Human testing of the full campaign, sustained frame pacing and broader hardware coverage remain open.
