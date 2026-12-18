# Decisions

- Use a native Android Activity, OpenGL ES and Canvas to minimize runtime dependencies.
- Original highway campaign inspired by the steering and weapon collection mechanics of Combat Cruiser. No extracted game assets. Cover illustration generated with ImageGen for Dustline. Vehicles, scenery, effects and launcher icon are original procedural geometry. scripts/sounds.py synthesizes the bundled WAV files. Starter Inter fonts retain their bundled SIL OFL in assets/inter_license.txt.
- Bank rewards at the end of a run. System interruptions pause play. Process death retains previously banked progress but discards the unfinished run.

## Graphics pass 0.2.2

Keep the native Android renderer and local saves. Import real 3D assets from Blender with baked ambient occlusion and apply per-pixel lighting at runtime. Use the generated ImageGen desert panorama only for the distant horizon. Original procedural surfaces come from art/surfaces.py. No external mesh packs or new runtime dependencies.

Use full native resolution and prefer 2× MSAA. Regenerating static scenery every frame was a rendering bottleneck. Cache the mesh and move it by shader uniform. HUD invalidation runs at a lower frequency than simulation and rendering.

## Campaign and combat 0.3.1

Preserve progress by mission number. Expanding chapters from four to eight stages reassigns some old mission names, objectives and locations from number five onward. Keep earned stars, scrap, upgrade ranks and unlock boundaries. Do not backfill progress. Raise the upgrade cap to ten and rebalance costs for the longer campaign.

Use eight repeatable objective types with chapter-specific sequences, enemy formations and terrain hazards. Seed each mission consistently so a retry rewards learning the fight. Automated drivers compare idle, target-seeking and evasive play. Human playtesting remains the measure of pacing and fairness.

Keep the full-resolution native renderer. Add original Blender infantry and tracked armor, a generated ImageGen atlas for nine additional horizons and procedural turbulence for explosions. Keep scene geometry, combat and lighting live. Bundle textures and synthesized sound locally.

## Graphics pass 0.4.0

Use a shared atlas of cutout foliage and cliff faces for the fixed chase camera. The textured surfaces limit the number of triangles needed for leaves and weathered edges. The tradeoff is repeated silhouettes and limited viewing angles. The rover, turret, cargo and running gear use modeled geometry because the camera sees those surfaces at close range. New image references and prompts are in [the art notes](../art/imagery.md).
