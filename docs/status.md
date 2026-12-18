# Dustline 0.3.1

The first public Android release uses package `io.dustline.game`, version code 7. The debug build has a separate application ID. All artwork, meshes and audio needed for play ship with the app.

## Verification

- Ran `./scripts/check.sh --offline assembleRelease`. All ten JVM tests passed. Lint reported zero errors and four warnings about orientation, backup compatibility and the custom view constructor. Verified APK alignment, v2 and v3 release signatures and the absence of requested permissions.
- The steering simulation cleared all 80 missions with earned upgrades and retries at different reaction intervals. Successful runs took 46 seconds for mission 1 and 123 seconds for mission 80. With the same progression, no steering cleared zero missions. Target seeking without evasion cleared 15 of the first 16 missions and four of the last 16.
- Tests also cover retained ratings, one-time payouts, upgrade limits, saved unlocks, intel pickups, breaches, streaks and the shared boss clock.
- Android playtesting of the development build covered launch, chapter selection and Red Mesa combat. A desktop EGL harness exercised the renderer across all ten regions. Open [the gallery](screens/0.3.1/index.html) locally to compare Android captures and HUD-free region previews. The previews include test explosions in regions one and eight.

## Next playtest

Check steering on ice at the transition to Frost Ridge, boss time pressure and the clarity of missed targets. Human testing of the full campaign, sustained frame pacing and broader hardware coverage remain open.
