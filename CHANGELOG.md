# Changelog

Every release of Limb by Limb, newest first. Changes waiting for the next release go under
"Unreleased"; contributors are credited next to their change.

## Unreleased

### Added
- **Split in half**: a button in the bottom left corner of the limb wheel. The grabber sets the body down,
  takes its skull in both hands and tears it in two down the middle, the spine split along its length;
  each half bends away like a ruler pushed at its tip, then they fall to either side and lie on the
  ground for a minute, the cut facing up. It kills, the grabber credited. Players and humanoid mobs
  (grown ones), both hands needed.

## 0.1.1

### Changed
- Limb by Limb is now free software, under the GNU Lesser General Public License, version 3 only
  (`LICENSE`, `COPYING`, `NOTICE`). The name and the logo stay with the official project.
- The mod has its icon in the mod lists (NeoForge, Forge, Mod Menu), with links to its official page,
  its source code and its issue tracker.

## 0.1.0

First public release (beta).

### Features
- **Grab** (G): lift a player or a humanoid mob and hold them in front of you.
- **Limb wheel** (right click while holding): pick an arm, a leg or the head; your hand grips it, pulls
  and tears it off.
- **Stumps and severed limbs**: torn skin, flesh and bone in the body's own skin; severed limbs fly off,
  bounce and stay on the ground for a minute.
- **Blood**: spurts, drips and splatters on the ground and walls. Can be turned off (Gore setting).
- **Decapitation**: the head comes off with the whole spine, and it kills. The victim's camera films the
  scene.
- **Handicaps**: hop on one leg, crawl without legs, no movement without limbs.
- **Mobs**: zombies, skeletons, piglins, illagers, endermen and armor stands, each with its own stumps;
  skeletons crack, armor stands splinter.
- **First-person body** (B) and a **settings screen** (K, Config button, Mod Menu on Fabric).
- `/limb` command for operators.

### Known issues
- On 26.3, G clashes with vanilla's quick actions key: rebind one.
- Nothing is saved: limbs come back on reconnect, and unloaded mobs come back whole.
