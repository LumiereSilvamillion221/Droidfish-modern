# Droidfish-modern

A modern **Liquid Glass** redesign of [DroidFish](https://github.com/peterosterlund2/droidfish) (the Stockfish-powered chess app for Android), with an iOS-style typographic look.

## What changed

- **Liquid Glass surfaces** – translucent frosted panels with a top-left specular bloom, a double rim for glass thickness, and a deep "aurora" backdrop they refract (title card, toolbar pill, move-list card, side drawers, board frame, dialogs).
- **Android 12+** – dialogs get real backdrop blur (`windowBlurBehindRadius`).
- **Typography** – [Inter](https://rsms.me/inter/) (SIL OFL 1.1) throughout, tabular numerals for clocks/evals. Inter is the closest freely redistributable match to Apple's SF Pro; SF Pro itself cannot be bundled in Android apps under Apple's license.
- **Icons** – new SF Symbols-style thin rounded-stroke icon set with a glass pressed state.
- **Board** – rounded glass frame; new default colour theme **Liquid Glass** (Settings → Colors → Color theme). Existing colour themes still work.
- **Glass 3D pieces** (default piece set) – pre-rendered turned/volumetric glass pieces with studio-light reflections, thickness-based tint, cast shadows, a neon rim and a halo; the tint and glow follow the colour theme. The classic 2D sets can still get a glass overlay via Settings → *Glass pieces*.
- **Neon themes** – *Neon Blue*, *Neon Red* and *Neon Green* (Settings → Colors → Color theme). The aurora backdrop, board, pieces and arrows are all tinted from the chosen theme.
- Drawers float as rounded glass cards; dialogs use rounded glass with iOS-blue actions.

minSdk is now 21 (was 16) so the Material dialog theme and clip-to-outline can be used.

## Building

Push to `main` and download the APK from the **Actions → Build APK** run (artifact `DroidFish-Modern-debug`), or locally:

```
./gradlew :DroidFishApp:assembleDebug
```

## Licence / credits

DroidFish is © Peter Österlund and licensed under the GNU GPL v3 (see `COPYING`); this fork is distributed under the same licence. Inter font © The Inter Project Authors, SIL Open Font License 1.1 (`INTER-LICENSE.txt`).
