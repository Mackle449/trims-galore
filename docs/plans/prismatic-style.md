# Prismatic trim style (user, 2026-12-23; written down only, NOT scheduled, don't start without the user)
A holographic style whose colors depend on the viewing angle. Ideas below are suggestions unless marked (user).

- **Look:** (user) depends on viewing angle, almost holographic. Rainbow bands across the trim that slide as the viewer or the wearer turns;
  standing still, nothing moves.
- **Normal dust:** the palette stays readable, the rainbow is a sheen, strongest at glancing angles. **Special:** full foil over silver.
- **Additive:** prismarine crystals (no style uses them, not a trim material).
- **Tuner params:** strength, band width, angle sensitivity, rainbow or own palette, shimmer (off by default).
- **How:** per-texel vertex colors from the angle to the camera, on Voided's `TrimTexelMesh`. No custom shader, so it should work under
  shader packs and on 1.21.1 (unproven: spike first). Icons don't turn in GUIs: slow drift there; held items use the real angle.
- **Risk:** colors change every frame, so cost with many trimmed players. Measure 20 full sets in the spike.
- **Order when it starts:** agree on the open points, workbench mockup that can be turned by hand, spike, then build.
- **Open (user):** the additive; bands follow the armor's faces or run straight across the body; whether the hidden
  all-special-sets advancement grows from seven to eight.
