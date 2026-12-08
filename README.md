# Seed Cave Overlay (Fabric 1.21.11)

Seed-based **approximate** cave density overlay (line boxes under the world).

This is **not** a 1:1 copy of 67 client shaders. It uses multi-octave noise from a world seed so caves can be previewed from the surface without underground block data.

## Build

```bash
cd SeedCaveOverlay
./gradlew build
```

Jar: `build/libs/seed-cave-overlay-1.0.0.jar`

## Use

1. Put the jar in `mods/` with Fabric API for 1.21.11
2. Default seed: `6608149111735331168` (change in `SeedCaveConfig.java` or we can add GUI later)
3. In-game press **K** to toggle overlay
4. Action bar shows ON/OFF + seed

## Settings (`SeedCaveConfig.java`)

| Field | Default | Meaning |
|-------|---------|---------|
| seed | 6608149111735331168 | World seed |
| threshold | 0.28 | Higher = fewer cells |
| chunkRadius | 4 | Scan radius in chunks |
| minY / maxY | -56 / 48 | Vertical range |
| step | 2 | 2 = lighter (mobile) |
| rescanTicks | 10 | Rescan period |

Alternate Donut candidate seed: `5820348411250811896L`

## Limits

- Noise is approximate, not exact vanilla 1.21 carvers
- Wrong seed = caves shift vs reality
- Heavy if radius/step too aggressive on phones
