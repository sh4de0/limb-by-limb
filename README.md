<p align="center"><img src="src/main/resources/assets/limbbylimb/icon.png" alt="Limb by Limb" width="160"></p>

# Limb by Limb

Realistic dismemberment for Minecraft. Grab another player (or a zombie, a skeleton, a piglin...), lift
them off the ground, pick a limb on a wheel and tear it off: the hand takes hold, pulls, and the limb
snaps, leaving a torn stump behind. The head comes last, spine and all.

**Official pages**: downloads on [CurseForge](https://www.curseforge.com/minecraft/mc-mods/limb-by-limb),
source code and issues on [GitHub](https://github.com/sh4de0/limb-by-limb). These are the only official
downloads of the mod.

Want the mod on another version, a fix or a new feature? Open an issue or a pull request: once merged,
it reaches every player of the official mod. See [Contributing](#contributing).

## Getting started

**Status: in development (0.1.0).** One jar per Minecraft version and loader, each doing the same:

| Minecraft | NeoForge | Forge | Fabric |
|---|---|---|---|
| 26.3 | 26.3 or newer (built with 26.3.0.118) | | Loader 0.20.1 or newer, with Fabric API |
| 1.21.1 | 21.1 or newer (built with 21.1.250) | 52 or newer (built with 52.1.20) | Loader 0.16.14 or newer, with Fabric API |
| 1.20.1 | 47 or newer (built with 47.1.106) | the same jar as NeoForge (Forge 47) | Loader 0.16.14 or newer, with Fabric API |

On Fabric, [Mod Menu](https://modrinth.com/mod/modmenu) is optional: with it, the mod list opens the
settings screen (see [Settings](#settings)).

The mod works client and server side, and its networking is optional: a client with the mod can
join a server without it, and the other way around.

### Installing

1. Install the loader for your Minecraft version (and [Fabric API](https://www.curseforge.com/minecraft/mc-mods/fabric-api)
   on Fabric).
2. Download the jar made for your Minecraft version and loader from the
   [official page](https://www.curseforge.com/minecraft/mc-mods/limb-by-limb). Its name ends with the
   version and the loader, for example `limbbylimb-0.1.0+1.21.1-neoforge.jar`. On Forge 1.20.1, take the
   `1.20.1-neoforge` jar.
3. Put it in the `mods` folder of your game, and of your server if you play on one: limbs, grabbing and
   tearing need the mod on the server.

Shaders: the mod was tried with Iris and Sodium (Complementary Reimagined) on Minecraft 26.3 NeoForge, and
looked right. Other versions have not been tried with shaders yet; please report what you find.

### Keys

All of them can be changed in Options > Controls, category Limb by Limb.

| Key | |
|---|---|
| **G** | Grab the player or mob in front of you; press again to let go. |
| **Right click** (use), while holding someone | Open the limb wheel and tear off the limb (or the head) you pick. |
| **B** | Show or hide your own body in first person. |
| **K** | Open the settings screen. |

On Minecraft 26.3, vanilla also binds G (to its quick actions): rebind one of the two if they clash.

## Limbs

Each arm and leg is a limb of its own, which the server can take away: a missing limb is not drawn
(nor its sleeve, armour or held item). The head can be taken too. This goes for players and for the
mobs built like them (see [Mobs](#mobs)). Operators (permission level 2) can take limbs away and give
them back with a command:

```
/limb <targets> <right_arm|left_arm|right_leg|left_leg|head|all> <remove|restore>
```

`all remove` takes the four limbs, not the head: the head is only taken on its own. `all restore` gives
everything back, head included. Targets that cannot lose limbs are left out. Losing your head kills you
(see "Losing your head" below). A mob dies of it.

A player joins whole, gets every limb back on respawning after death, and keeps their state when
changing dimension; nothing is saved across reconnections. The state is sent to the players with the
mod, and needs the mod on the server: on a server without it, everyone keeps all four limbs. A player
without legs lies down and crawls (vanilla's crawling pose, seen by everyone), pulling themselves
forward with their arms.

### Moving with missing limbs

Missing legs change how you move:

- **One leg**: you hop on the foot left, small hops relaunched each time you land while a movement key
  is held, at half your usual speed (walking or sprinting). Your jump is weaker (about 0.8 block), gets
  no sprint boost, and holding the jump key does not jump again: press it again.
- **No legs**: you crawl on your arms, at 1 block per second with both, half that with one. No jumping.
- **No limbs at all**: the movement keys do nothing and you cannot jump; looking around turns your body
  on the spot.

Losing arms alone changes nothing in how you move. None of this applies while flying, swimming, riding,
gliding, climbing a ladder or levitating, and a push (a hit, an explosion) slides you along as usual.

### Tearing a limb off

A limb taken away is torn off:

- **The stump** stays on the shoulder or hip: a few ragged pixels of the limb, nothing cut flat. The
  skin and the sleeve or trouser leg (in the player's own skin) tear at their own uneven edges, flaps
  hanging; the flesh bulges past them in lumps and strands, and the bone sticks out, splintered, its
  marrow showing. Each limb of each player tears in its own way, the same for everyone who sees it.
- **The tear** itself: tearing and cracking sounds, the body jolting away from the wound, a burst of
  blood and bits of flesh, then the wound spurting with each heartbeat and dripping for a while. Blood
  that lands leaves splatters on the ground and on walls, which fade after about 40 seconds.
- **The severed limb** is thrown off the body, in its owner's skin, with the same torn end. It tumbles,
  bounces and comes to rest on its side, dripping as it goes, lies there for a minute, then sinks into
  the ground. Everyone sees the same limb (it is an entity of the server).

### Tearing the head off

A head taken away comes off at the neck, **the whole spine coming out of the body with it**:

- **The neck** left on the torso is a short ragged collar of skin and flesh, the hole the spine left at
  its back. The torn-off head has the rest of the neck under it, the windpipe sticking out at the front.
  No helmet, hat or worn block stays on a missing head, and a player's name floats lower.
- **The spine** hangs from the head: twelve vertebrae, each with its disc, its spinous and transverse
  processes, shreds of flesh, the spinal cord hanging out at the bottom. It is not stiff: each vertebra
  turns against the next, so it bends, swings with the head, whips out after it and lies on the ground
  as it fell. It drips blood.
- With the command, the head flies up out of the neck, the spine whipping out after it, and lands
  somewhere near, where it lies and sinks away like a severed limb.

### Losing your head

Losing your head kills you, through armour, potions, a totem of undying and creative mode alike, with
its own death message ("lost their head", or "had their head torn off by" the player who did it). Taken
by the command, the head kills at once. Torn off by a grabber, it kills once the scene is over: the
headless body stays in their hands while they pull the spine out, show the head and throw it, and is
then let down and dies; the death screen only comes then. Respawning gives everything back. The server
setting `decapitation_kills` turns this off: a headless player then lives on until they respawn.

## Mobs

Every mob built like a player, with a head, a body, two arms and two legs each a part of its own, loses
its limbs the same way:

- the zombies: zombie, husk, drowned, zombie villager, zombified piglin, and the giant;
- the skeletons: skeleton, stray, wither skeleton, bogged (1.21.1 and newer), parched (26.3);
- piglins and piglin brutes;
- the illagers: vindicator, pillager, evoker, illusioner (their crossed arms come apart when one is
  lost: the one left hangs at their side);
- endermen;
- armour stands.

Villagers, wandering traders and witches are left out: their arms are a single crossed block, with no
shoulder to tear them from. So are mobs shaped otherwise (iron golems, vexes, allays, creakings...).

Each mob's stumps and severed limbs are cut from its own model and texture: a skeleton's thin bones, an
enderman's long limbs, a giant's huge ones, a piglin's head with its snout and ears. What it is made of
shows:

- **Flesh** (zombies, piglins, illagers, endermen) bleeds like a player, with gore on.
- **Bone** (skeletons) does not bleed: its stumps and severed limbs show broken bone in the bone's own
  colours, and a tear cracks and throws out bone shards. A skeleton's head still pulls its spine out.
- **Wood** (armour stands) splinters: no blood, no spine, and a head that just falls off.

What missing limbs change for a mob:

- **One leg**: half its speed, a weaker jump. **No legs**: it crawls, lying down, at about a quarter of
  its speed on both arms, half that on one, not at all without arms, and never jumps.
- **A missing arm** drops what its hand held, and the mob picks nothing up any more. A bow or a crossbow
  needs both arms: a skeleton or a pillager with one arm left drops it (a skeleton then fights with its
  fists). **Without arms**, a mob cannot hit at all.
- **Without its head**, a living mob dies (torn off by a grab, once its spine is out and its head thrown,
  killed by the grabber). An armour stand stands on.

A mob's state is kept by the server while the mob is in the world: a mob that dies keeps its wounds
while it falls, and a mob unloaded with its chunk (or saved and loaded again) comes back whole. Nothing
is saved.

## Grabbing a player or a mob

Close enough to another player or to a mob that can lose its limbs (about an arm's length) and facing
them, press **G** to grab them (Options > Controls > Limb by Limb). A mob held stands still in your
hands: it neither fights nor walks. You lift them off the ground and hold them in front of you, your
hands gripping their ribs: they face you, legs dangling and kicking, arms thrashing, swinging as you
move. While you hold someone you move more slowly and jump lower. Press **G** again to let go: they
drop where you held them. The one held cannot get away by sneaking.

**Tearing a limb off**: while holding someone, hold the **use button** (right click) to open the limb
wheel, laid out the way you see them (their head on top, their right arm on your left). Point the mouse
at a limb and let go of the button to tear it off, or click a sector; let go in the middle (or press
Escape) to cancel. A quick right click leaves the wheel open: then click a limb. Your hand nearest that
limb leaves their body, grips it, pushes it in, then pulls: the limb stretches, the body is dragged,
twisted and shaking, and the limb gives way about 0.85 seconds after you chose it, torn off as above and
flung away in the pull's direction, while your hand carries on and comes back to hold them. Both
players' views shake a little while pulling. Everyone with the mod sees the same thing.

**Tearing the head off** (the head sector): your hand grips the top of their head, pushes it down, then
pulls it up: the neck stretches and splits, the body hanging from the head. About a second after you
chose it, the neck gives way and the head comes off in your hand, and you pull the spine out of their
body, vertebra by vertebra, each one cracking as it comes out, while the headless body goes limp. You
hold the head up a moment, the spine dangling under it, then toss it away: it lands with its spine.
Then you let go of the body, and its owner dies (see "Losing your head").

**Watching your own head torn off**: when the grabber picks your head, your camera leaves your eyes,
in a smooth move, for a place beside the two of you, on the grabber's side with the most room, a little
above, so that you see both bodies and your head coming off. It follows the two of you, keeps out of
the blocks around as the third-person view does, and you cannot turn it. It stays through your death
and the death screen, and comes back to your own view (first or third person, as you had it) when you
respawn, or, if you live on, when the grab ends. The grabber's view does not change.

While holding someone, your arms grow long (setting `grab_long_arms`), so that the one held is about a
block away and seen whole.

The grab ends when you let go, when either of you is hurt or dies, leaves or changes dimension, when
you have no arm left, or when you have torn the head off. Grabbing needs the mod on the server; the server setting `allow_grabbing` turns it
off.

## First-person body

In first person, looking down shows your own body: the same player model as in third person, with your
skin, armour and animations. The vanilla hands stay as they are; the model's arm is hidden while the
vanilla view draws that hand. Held by another player, you see your body hanging in their grip, your
view moving with it. The client setting `first_person_body` says whether you see it; press
**B** to hide or show it for the session, until the setting is changed again.

## Settings

Press **K** in game (Options > Controls, category Limb by Limb) to open the settings screen, also
reached from the mod list's **Config** button on NeoForge and Forge, and from Mod Menu on Fabric (if it
is installed: the mod does not need it). Each switch has a tooltip saying what it does, and every
change applies at once. The server's settings can be changed there in single player, when hosting a
LAN world, or from the title screen (for the next world); on another server they are greyed out, set by
that server.

Behind the screen, each side has a small settings file in the game's `config` folder, written with its
defaults and a line of explanation the first time the game starts. The screen rewrites only the line of
the setting it changes; edits made to the file by hand apply within a second, without restarting.

`config/limbbylimb-client.properties`, each player's own:

| Setting | Default | |
|---|---|---|
| `gore` | `true` | Blood, flesh and bone where a limb is torn off. `false`: no red anywhere, no blood at all; the stump and the severed limb keep their ragged shape, in the skin's own colours. |
| `first_person_body` | `true` | Whether you see your own body when looking down in first person. **B** switches it until the next change of this setting. |

`config/limbbylimb-server.properties`, the server's (in single player, the integrated server's):

| Setting | Default | |
|---|---|---|
| `severed_limb_seconds` | `60` | How long a torn-off limb lies on the ground before it sinks away (1 to 3600). |
| `allow_grabbing` | `true` | Whether players can grab each other (and mobs) and tear limbs off the one they hold. |
| `grab_long_arms` | `true` | Whether a grabber's arms grow long while holding someone, who is then held about a block away and seen whole. |
| `decapitation_kills` | `true` | Whether losing the head kills (once the grabber who tore it off is done with it). `false`: a headless player lives on until they respawn. |

A setting added by a newer version of the mod is appended to an existing file, with its default.

## For other mods

Other mods can set who may grab whom (among players; grabbing a mob follows `allow_grabbing`), react to a
player's decapitation and decide whether it kills (`fr.limbbylimb.api.LimbRules`), or
move the player their own way (`fr.limbbylimb.api.client.ClientLimbHooks`: this mod's movement
handicaps then stand aside, and that mod applies its own). Nothing outside
`fr.limbbylimb.api` is meant to be called from another mod.

## Building

Requires a Java 25 runtime for Gradle (the toolchains for Java 25, 21 and 17 are fetched
automatically). One source tree builds every version and loader, one Gradle project per target:
`26.3-neoforge`, `26.3-fabric`, `1.21.1-neoforge`, `1.21.1-forge`, `1.21.1-fabric`, `1.20.1-neoforge`,
`1.20.1-fabric`.

```
gradlew build                    # every jar, in versions/<target>/build/libs/
gradlew :1.21.1-fabric:build     # one target
gradlew :1.21.1-fabric:runClient # development client
```

For `1.21.1-forge`, the jar to install is the one without a classifier (the `-slim` one lacks the
embedded MixinExtras).

## Contributing

Contributions are welcome: bug fixes, compatibility with other mods, more mobs, translations, and ports
to other Minecraft versions or loaders (one source tree builds every version, so a port is a pull request
here, not a separate project). When a change would help every player, please send it as a pull request
rather than publishing it as a fork or an add-on: it then ships in the official mod, and you are credited
in the changelog. Add-ons on top of the API are the right place for changes that only suit some games.

[CONTRIBUTING.md](CONTRIBUTING.md) explains how to propose a change, build and test it. If you work with a
coding agent, have it read [AGENTS.md](AGENTS.md).

## License

Limb by Limb is free software, released under the
[GNU Lesser General Public License, version 3](LICENSE) only (`LGPL-3.0-only`), which builds on the
[GNU General Public License, version 3](COPYING). In short:

- you can play it, put it in any modpack, and make videos with it;
- your own mod can depend on Limb by Limb or use its API under any license you like;
- if you distribute a modified version, or code taken from this one, that code stays under the LGPL, with
  its source available and its copyright notices kept.

The name "Limb by Limb" and its logo are not covered by the license: a fork you distribute needs a name,
a mod id and an icon of its own, and must not present itself as the official mod. See [NOTICE](NOTICE).

Limb by Limb is not an official Minecraft product and is not associated with Mojang or Microsoft.
