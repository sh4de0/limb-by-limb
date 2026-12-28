# AGENTS.md

Instructions for working on Limb by Limb, meant for coding agents and for the people using them. Most
contributions to this project will probably be made by people's AI agents, so this file and
[CONTRIBUTING.md](CONTRIBUTING.md) are worth reading before you change anything.

The one thing to keep in mind is that nine jars are built from a single source tree. A change can
compile and run fine on one of them and break another, which is why most of the rules below exist.

## About the mod

Limb by Limb adds realistic dismemberment to Minecraft. The server keeps track of which limbs each
player and humanoid mob still has. A player can grab another one (or a zombie, skeleton, piglin...),
lift them, choose a limb on a wheel and pull it off, and the head can go too, spine included. Missing
legs change how you move. The [README](README.md) describes all of it from the player's side.

The mod id is `limbbylimb` and the code lives in the `fr.limbbylimb` package. It runs on both client and
server, and the networking is optional: a modded client can join a vanilla server and a vanilla client
can join a modded one, so code should never assume the other side has the mod.

Code, comments, logs, in-game text, docs and commit messages are all in English.

The project is released under the LGPL-3.0-only (`LICENSE`, `COPYING`, `NOTICE`). Don't bring in code
from a project whose license is not compatible with it, and keep the mod's name, mod id and icon
(`src/main/resources/assets/limbbylimb/icon.png`) as they are: they belong to the official project. The
version, license and project links shown by the loaders' mod lists come from `stonecutter.properties.toml`
(`mod.*`).

## Targets

The project uses Stonecutter, with one node per Minecraft version and loader:

| Node | Loader | Build plugin | Java |
|---|---|---|---|
| `26.4-neoforge` | NeoForge 26.4.0.34-beta | ModDevGradle | 25 |
| `26.4-fabric` | Fabric Loader 0.20.1 and Fabric API | Fabric Loom (no remapping) | 25 |
| `26.3-neoforge` | NeoForge 26.3.0.118 | ModDevGradle | 25 |
| `26.3-fabric` | Fabric Loader 0.20.1 and Fabric API | Fabric Loom (no remapping) | 25 |
| `1.21.1-neoforge` | NeoForge 21.1.250 | ModDevGradle | 21 |
| `1.21.1-forge` | Forge 52.1.20 | ForgeGradle 7 | 21 |
| `1.21.1-fabric` | Fabric Loader 0.16.14 and Fabric API | Fabric Loom | 21 |
| `1.20.1-neoforge` | NeoForge 47.1.106, whose jar also runs on Forge 47 | ModDevGradle Legacy | 17 |
| `1.20.1-fabric` | Fabric Loader 0.16.14 and Fabric API | Fabric Loom | 17 |

Dependency versions are in `stonecutter.properties.toml`. Gradle runs on Java 25 (Stonecutter needs
it), and each node compiles and launches the game with its own toolchain.

## Commands

```powershell
.\gradlew.bat build                    # every node, jars in versions/<node>/build/libs/
.\gradlew.bat :<node>:build            # a single node
.\gradlew.bat :<node>:runClient        # dev client, player name Sh4de
.\gradlew.bat :<node>:runClient2       # second client, player name Temoin, for LAN tests
.\gradlew.bat :<node>:runAutotest      # the automated visual test
```

On Linux and macOS use `./gradlew`. The run tasks only return once the game is closed, so start them in
the background.

On GitHub, `.github/workflows/build.yml` builds the nine nodes for every pull request and every push to
`main`, and `release.yml` publishes a release when a `v<version>` tag is pushed (see "Releasing a
version" in [CONTRIBUTING.md](CONTRIBUTING.md)). Releases carry no jars: downloads stay on CurseForge.
Neither workflow runs the visual test. Each change that players
will notice gets a line under "Unreleased" in `CHANGELOG.md`.

### Automated test

`runAutotest` launches the game, creates a test world and plays through the steps in `client.dev`,
checking measurements and taking screenshots along the way.

Each node has its own game folder, `run-<node>/` (and `run-client2-<node>/` for the second client).
The exception is `1.21.1-neoforge`, which uses `run/` and `run-client2/`. In that folder:

- `logs/latest.log` has the `[AUTOTEST]` lines and ends with `RESULT: OK` when everything passed;
- `screenshots/limbbylimb-*.png` are the captures. Open them, since they are the only way to check the
  rendering without playing;
- `saves/limbbylimb-autotest-*` are the test worlds, which you can delete afterwards.

To run part of the test, set `LIMBBYLIMB_AUTOTEST_FROM=<step>` to start at a given step once the world
is ready, and `LIMBBYLIMB_AUTOTEST_UNTIL=<step>` to stop after one. Unset both before a full run. A
brand new game folder has no config files yet, so run the full test once before using `FROM`.

When you work on an animation, `FROM=tear` (limbs) and `FROM=tear-heads` film every tick instead of every
other one. `FROM=film` with `UNTIL=film-end` films splits, the bodies chosen with
`LIMBBYLIMB_AUTOTEST_SPLIT_FILM`. `FROM=load` logs frame rates with a crowd of maimed zombies: compare two
builds by running them in turn, since one run differs from the next by 10 to 20 %.

Some tests need two clients. Set `LIMBBYLIMB_AUTOTEST_LAN` to `host` and `guest` for limb syncing, or to
`grab-host` and `grab-guest` for the grab, then start the host with `runAutotest` and the guest with
`runClient2`. The guest keeps trying to join for about three minutes. `split-host` and `split-guest` do the
same for a player split in half.

The automated test doesn't catch everything, especially in rendering: a limb drawn one frame too
late, a texture that flickers or a seam that opens at some angles can all pass. When your change is
visible in game, also check it by hand with `runClient`, and say in the pull request what you looked
at. It's very much appreciated.

Only run one game at a time, and leave the keyboard alone while a test runs. Several steps are timed
and fail if the window loses focus or a real key press gets mixed with the simulated ones.
On 26.3 and 26.4 the game can drop to 30 fps after a minute without input. Set the inactivity FPS
limit to "Minimized" in the test profile to keep the timed checks running at full speed.

## Versions and loaders

All sources are in `src/main/` and are written the way the `1.21.1-neoforge` node sees them. Every node
builds from its own generated copy in `versions/<node>/build/generated/stonecutter/`. Those copies are
overwritten on each build, so edit `src/main/` only.

Code that differs between nodes is wrapped in Stonecutter comments, with the inactive branch commented
out:

```java
//? if >=1.20.5 {
ItemStack.OPTIONAL_STREAM_CODEC.encode((RegistryFriendlyByteBuf) buf, stack);
//?} else {
/*buf.writeItem(stack);
*///?}
```

Conditions can test the Minecraft version (`>=1.21`, `<1.20.5`) or the loader API, with three constants:
`neoforge` for NeoForge on 1.21.1 and 26.x, `forge` for the Forge API (Forge 1.21.1, and also NeoForge
1.20.1, which still uses it), and `fabric`. Inside an inactive block, `/** */` is written `/^* ^/`.

Keep these blocks to a few lines. A larger difference belongs in its own method or class.

Simple renames between versions, such as `ResourceLocation` becoming `Identifier`, are handled by the
string replacements in `stonecutter.gradle.kts`. They are applied in both directions, so search the code
for both strings before adding one and make them specific enough to match only what you mean.

Rendering changed completely between 1.21 and 26.1 (render states, `SubmitNodeCollector`). Code that is
too different to share sits in `mc1` packages (1.20.1 to 1.21.x) and `mc26` packages (26.x). The two
versions of such a class have the same name and the same methods, and only one of them is compiled for
a given node. When you change one, check its twin. Anything that does not depend on rendering
(geometry, physics, game rules) is shared, and the twins just read the entity or render state and call
into the shared code. Drawing itself is shared too, through `client.render.DrawTarget` and the helpers
next to it (`Vertices`, `Poses`, `WorldView`, `ClientTime`).

The `*.mixins.json` files are templates expanded at build time. A mixin that only exists on some
versions is listed there behind a condition, and its source file is wrapped entirely in a Stonecutter
block.

Access transformers are in `src/loader-files/` and the Fabric access widener in
`src/main/resources/limbbylimb.accesswidener` (each 26.x version has its own in `src/loader-files/`). An entry has
to be added to every one of these files for the versions that need it. The 1.20.1 transformer uses SRG
names.

## Where things are

Everything is under `src/main/java/fr/limbbylimb/`.

| Package | Contents |
|---|---|
| `LimbByLimb`, `ModContent` | Mod id, dev flag, config folder, and the `SeveredLimb` entity. |
| `platform.neoforge`, `platform.forge`, `platform.fabric` | Loader glue: entry points, networking, registration, events. They call into the rest of the mod and contain no game logic. |
| `api`, `api.client` | Public API for other mods, and the only part they should use. |
| `network` | `ModNetwork`, shared by all loaders, and the payloads. |
| `server` | `ServerEvents`, the single entry point for server events, plus limb state, the `/limb` command, dismemberment, grabs, deaths and mob handicaps. |
| `limb`, `grab` | Rules and geometry used by both client and server. |
| `mixin` | Mixins shared by all loaders, with client ones in `mixin.client`, `mixin.client.mc1` and `mixin.client.mc26`. |
| `client` | `ClientEvents`, the single entry point for client hooks, key bindings and HUD messages. |
| `client.pose` | Pose engine: two-bone IK, bent elbows and knees, crawling. |
| `client.body` | The player's own body in first person. |
| `client.gore` | Stumps, blood, severed limbs, decapitation and the spine. |
| `client.grab` | Client side of the grab: key, limb wheel, animation. |
| `client.mob` | Rendering for mobs that can lose limbs. |
| `client.camera` | The victim's camera during a decapitation. |
| `client.config` | Settings screen. |
| `client.render` | Drawing code shared by both rendering generations. |
| `client.dev` | The automated test and its `*Steps` files. |

## Writing code

### Dependencies between packages

Shared code (`LimbByLimb`, `network`, `server`, `limb`, `grab`, and `mixin` outside `mixin.client`)
must never reference a class from `client`, or a dedicated server will crash while loading. When shared
code needs something from the client, it is injected at startup, the way `ModNetwork.setClientReceiver`
and `setClientTransport` work. Shared code doesn't import `api.client` either.

Loader classes are only imported in `platform.*`, apart from a few small Stonecutter blocks such as the
one in `KeyBindings`. To hook into the game, write a shared mixin if vanilla code allows it. Otherwise
add a method to `ClientEvents` or `ServerEvents` and call it from the glue of all three loader APIs.

Classes that decide what happens, classes that simulate it and classes that draw it are kept apart.

### Mixins

Use MixinExtras' `@WrapOperation` rather than `@Redirect`, which conflicts with any other mod
redirecting the same call. Reach private members through `@Accessor` and `@Invoker` mixins. Avoid
reflection by name: in production Fabric and Forge 1.20.1 don't use mojmap names, and the lookup fails
quietly.

Check the signature of every vanilla method you target with `javap` on the jar of that version. NeoForge
and Forge patch some methods, so look at their patched sources as well. A selector that gives only a
method name matches the first method with that name, so write `"name*"` when a loader adds an overload.

### Style

Write code that someone new to the project can follow. Use precise names, make static helper classes
`final` with a private constructor, and remove code that is no longer used.

Split a class when it holds state of its own, plays a different role, or is data written in one place
and read in another. Cases that share their state and setup can stay together, and a small stateless
helper doesn't need its own file.

Comments should explain what the code can't: a short Javadoc on each class saying what it does and who
calls it, and notes on game rules, loader quirks or units. There's no need to describe what a line does
or how the code used to be.

Tuning values such as durations, forces and sizes are named constants grouped in a `*Tuning` class.
Text shown in game goes in `src/main/resources/assets/limbbylimb/lang/en_us.json`.

Mojang's textures and other assets must not be added to the repository. The mod's own textures are
generated by `tools/gore_textures.py` and `tools/wheel_texture.py`.

## Common tasks

Adding a packet: write its record in `network`, using `GrabActionPayload` as a model. Register it in
`NeoForgeNetwork`, in `ForgeNetwork` (at the end of the list) and in `FabricNetwork`, plus
`LimbByLimbFabricClient` if the server sends it. Handle it in `ModNetwork.handle` or
`LimbByLimbClient.receive`, and increase `ModNetwork.VERSION`.

Adding a feature: put the rules in a class outside `client` so both sides can use them. A new key goes
in `KeyBindings` and `en_us.json`, with its logic in its own client class. Rendering is called from
`ClientEvents` or a mixin and drawn through a `DrawTarget`, so it is written once for both generations.

Adding a test: steps and screenshots go in a `*Steps` file in `client.dev`, one file per feature,
registered in `DevAutoTest.allSteps`. These files are usually 100 to 300 lines long.

Adding a setting: add it to `ClientConfig` or `ServerConfig`, which write
`config/limbbylimb-client.properties` and `config/limbbylimb-server.properties` and reload them when
they change, then add it to `SettingsScreen`.

Changing the API in `fr.limbbylimb.api`: other mods compile against it, so add new methods and leave
existing signatures alone.

## Known pitfalls

- On 26.x, `Mth.clampedLerp(float, float, float)` takes the factor as its first argument. Code written
  for 1.x still compiles and returns a constant. `Mth.lerp(factor, start, end)` behaves the same on every
  version.
- Models are shared by all entities of a type. If you hide a part for one entity, show it again after
  drawing, because vanilla never sets the head back to visible.
- In 1.x, sleeves, trouser legs and the hat are siblings of the limb, not children, and `setupAnim`
  copies the limb's pose into them before our hooks run.
- Frames drawn after tick k show the state of tick k. When something moves from one source to another
  (a head passing from the hand to its entity), match the two at partial tick 0.
- NeoForge's `PacketDistributor.sendToPlayersTrackingEntity` throws for a client without the mod. Send
  to each player separately after checking `hasMod`.
- Teleporting the player more than about 10 blocks in one tick from the client trips vanilla's movement
  check. Large moves are done on the server.
- On 26.x, render types without culling light a quad by the order of its corners: wind every quad outwards.
- Server and clients count a tear's ticks on their own from `GrabTuning`. Changing its durations means both
  sides need the same version.
- 26.x is no longer obfuscated. There are no mappings or Parchment, and its access widener uses
  `official` names.
