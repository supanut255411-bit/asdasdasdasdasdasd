# Unstable Orbitals

Server-side **orbital strike cannons** for Minecraft Java **1.21.11** (Fabric). Operators hand out special
**fishing rods** with `/osc give`; reeling one in calls a strike down from the sky onto the target.
Inspired by the cannons of Wemmbu's Unstable SMP, plus Flamefrags' wolf cannon and Spoke's wither cannon.

* Mod id `unstable_orbitals`, package `com.unstableorbitals`, MIT licensed.
* **Server side only.** No client code, no resource pack, no custom items/blocks/entities/data components.
  Every rod is a vanilla `fishing_rod` with a `custom_data` tag, so **vanilla clients can join**.
* Fabric Loader 0.18.x, Fabric API, Java 21, official Mojang mappings.

> `fabric.mod.json` says `"environment": "*"`, so the mod also loads in singleplayer / LAN (the integrated server).
> There is still no client code, and vanilla clients can join a dedicated server that runs it.
> `/osc` needs permission level 2 by default (`commandPermissionLevel`): in singleplayer turn cheats on
> (open to LAN with cheats, or `/op` yourself on a server), or set `commandPermissionLevel` to 0 in the config.

## How a rod works

Every rod is a vanilla fishing rod carrying `custom_data` -> `unstable_orbitals`
`{ type, rodId, infinite, ...settings }`, plus a colored custom name, enchantment glint and lore.

**BOBBER mode (default)**

1. Right-click casts the rod. The bobber lands on a block or hooks an entity.
2. The bobber **persists**: it does not despawn when you walk away, switch items or die. It belongs to the *rod*
   (`rodId`), so you can leave several rods cast at once.
3. Right-click the same rod again (reel in) to **fire** at the bobber, or at the hooked entity.
   The rod is then consumed (unless infinite) and the bobber is removed.

**RAYCAST mode:** one right-click fires at the block you are looking at (`raycastRange`, default 300).

A 5-tick per-rod debounce prevents double fires. With no valid target you get an action-bar message and the rod is
**not** consumed. Before impact there is a warning phase (beacon sound + END_ROD/SMOKE ring for `warningTicks`).
Chunks around the target are force-loaded for the duration of the strike and released afterwards.

## Rods

| Rod (`/osc give` subcommand) | Arguments (defaults) | What it does |
|---|---|---|
| `stab` | `width` (1) | **DRILL mode (default):** a stream of up to 200 TNT per column (`width` x `width` columns), one per tick, each dropped onto the current bottom of the hole with a 1-tick fuse, so every blast digs deeper than the last (roughly 2-3 blocks per tick). Obsidian and water still stop it (vanilla blast resistance); a column gives up after 8 TNT that got no deeper. **COLUMN mode** (`stabMode`): static column of primed TNT from max build height to min Y, all detonating on the same tick. |
| `nuke` | `rings` (10, max 15) | Solid TNT sphere (radius 3.9, 251 TNT) plus concentric rings. Ring *i* lands at radius `6 + 5(i-1)` (6 to 51 for 10 rings) with `max(8, round(2.66*r))` TNT; 10 rings = 1009 TNT. The rings are made by TNT momentum: ring TNT are launched from near the centre line with a horizontal velocity, so the formation opens up while it falls and every TNT reaches ground level (target Y) on the tick it detonates. Rings above 15 are clamped (they would leave the force-loaded chunks). |
| `chaos` | `size` (8) | `size`^3 cube of TNT dropped from target Y + 48. |
| `wither` | `delay` (60), `range` (20) | Repeating waves (24 charged wither skulls in a circle of radius `range`, spawned at target Y + 40, firing straight down) every `delay` ticks until the rod is used again or `witherMaxWaves`. |
| `withernuke` | `rings` (6) | Nuke ring geometry with charged wither skulls aimed downward. |
| `witherstab` | `grid` (5) | `grid` x `grid` skulls, 2 blocks apart, falling from max build height. |
| `railgun` | `arrows` (40), `speed` (6.0), `spread` (3.0) | Tight cluster of flaming, piercing (127) arrows with `railgunDamage` damage. |
| `railgunwide` | `arrows` (60), `spacing` (1.0) | Horizontal line of arrows perpendicular to your facing direction. |
| `railgunaerial` | `grid` (8) | `grid` x `grid` arrows, spacing 1.5, falling from target Y + 60. |
| `wolf` | `count` (50), `invisible` (true) | Tamed wolves in rings around the target (25 per tick). Owned by you, full-durability wolf armor, Speed II, Strength II, Invisibility if `invisible`. Persistent. |
| `boss` | `warden\|wither\|creaking` | Spawns the boss at the target. Wither and Warden have **no owner** (lore warns). The Wither spawns fully formed, without the spawn animation. |
| `golem` | `count` (20) | Player-created iron golems in rings around the target. |
| `stasis` | `x y z` (number, `~`, or `crosshair`) | Saves a destination + dimension. Right-click teleports you there after `stasisDelayTicks`. No bobber needed. |
| `stasistotem` | `x y z` | A totem of undying. When vanilla totem protection consumes *this* totem you are teleported 10 ticks (0.5 s) later. |
| `mafia` | - | Reel in while a **player** is hooked: they are teleported to (X, dimension min Y - 64, Z). |
| `thorns` | `seconds` (10), `damage` (2.0) | Reel in while a **living entity** is hooked: thorns damage every 10 ticks for `seconds`, attributed to you. |
| `redstone` | - | Reel in on or next to a button, lever, pressure plate, tripwire hook, door, trapdoor or fence gate to trigger it as if you used it. |

Notes

* The **wither cannon rod is not consumed when it fires**; it is consumed (unless infinite) when the cannon stops
  (you use the rod again, `witherMaxWaves` reached). If the owner leaves the server the cannon stops and the rod is kept.
* The railgun arrows, wither skulls and TNT are real entities: TNT block damage follows vanilla rules, skull
  explosions follow the `mobGriefing` game rule.
* Wolf effects (Invisibility / Speed II / Strength II) are applied through the vanilla `/effect` command with output
  suppressed, so they do not depend on internal effect field names.

## Commands

Permission: `commandPermissionLevel` in the config (default 2, game master). There are **no toggle commands and no
settings commands**; a rod is configured only by its give arguments. Every give subcommand ends with
`[amount]` (1-64, default 1, each rod gets its own `rodId`) and `[infinite]` (true/false, default false; not for `stasistotem`).
Out-of-range values are clamped to the config maximums and the sender is told which value was used.

```
/osc give <players> stab [width] [amount] [infinite]
/osc give <players> nuke [rings] [amount] [infinite]
/osc give <players> chaos [size] [amount] [infinite]
/osc give <players> wither [delay] [range] [amount] [infinite]
/osc give <players> withernuke [rings] [amount] [infinite]
/osc give <players> witherstab [grid] [amount] [infinite]
/osc give <players> railgun [arrows] [speed] [spread] [amount] [infinite]
/osc give <players> railgunwide [arrows] [spacing] [amount] [infinite]
/osc give <players> railgunaerial [grid] [amount] [infinite]
/osc give <players> wolf [count] [invisible] [amount] [infinite]
/osc give <players> boss <warden|wither|creaking> [amount] [infinite]
/osc give <players> golem [count] [amount] [infinite]
/osc give <players> stasis <x|crosshair> <y|crosshair> <z|crosshair> [amount] [infinite]
/osc give <players> stasistotem <x|crosshair> <y|crosshair> <z|crosshair> [amount]
/osc give <players> mafia [amount] [infinite]
/osc give <players> thorns [seconds] [damage] [amount] [infinite]
/osc give <players> redstone [amount] [infinite]
/osc reload
```

`crosshair` is resolved when you run the command, from the block you are looking at. `~` is relative to you.

Examples

```
/osc give @s nuke 10                  # one 10-ring nuke rod
/osc give @s stab 3 5                 # five 3x3 stab rods
/osc give @s wolf 100 true 1 true     # one infinite rod, 100 invisible wolves
/osc give @s stasis crosshair crosshair crosshair
/osc give Steve stasistotem 0 100 0
```

## Config: `config/unstable_orbitals.json`

Generated on first start. Invalid or missing values are repaired with their defaults (the file is rewritten); an
unreadable file is moved to `unstable_orbitals.json.invalid` and replaced by defaults. `/osc reload` re-reads it.

| Key | Default | Valid range | Meaning |
|---|---|---|---|
| `targetingMode` | `BOBBER` | `BOBBER`, `RAYCAST` | How rods pick their target. |
| `stabMode` | `DRILL` | `DRILL`, `COLUMN` | Stab style, see the rod table. |
| `raycastRange` | 300 | 1-2000 | Look range for RAYCAST mode and `crosshair`. |
| `warningTicks` | 10 | 0-200 | Warning phase before impact (0 = instant). |
| `commandPermissionLevel` | 2 | 0-4 | 0 everyone, 1 moderator, 2 game master, 3 admin, 4 owner. |
| `nukeHeight` | 72 | 1-400 | Height the last-spawned nuke TNT falls from. Earlier-spawned TNT start higher so that all of them reach the ground on the same tick (capped by the dimension's build height). |
| `tntFuseTicks` | 80 | 1-600 | TNT fuse of `stab` (COLUMN) and `chaos` (all TNT of a strike detonates on the same tick). Not used by `nuke`: its flight time follows from `nukeHeight`. |
| `maxExplosionsPerTick` | 200 | 1-5000 | More TNT than this detonate on consecutive ticks (batch *k* at base + *k*). |
| `maxEntitiesSpawnedPerTick` | 50 | 1-2000 | Shared per-tick spawn budget for all strikes. |
| `maxStabWidth` | 9 | 1-31 | Clamp for `stab` width. |
| `maxNukeRings` | 20 | 1-60 | Clamp for `nuke` / `withernuke` rings (`nuke` is additionally limited to 15 rings by the loaded chunk area). |
| `maxChaosSize` | 20 | 1-40 | Clamp for `chaos` size. |
| `maxWolves` | 1000 | 1-5000 | Clamp for wolf `count`. |
| `maxArrows` | 500 | 1-5000 | Clamp for railgun arrows. |
| `maxGolems` | 100 | 1-1000 | Clamp for golem `count`. |
| `railgunDamage` | 1500 | 1-1e9 | Base damage of railgun arrows. |
| `witherMaxWaves` | 100 | 1-10000 | Wither cannon stops after this many waves. |
| `wolfLifetimeSeconds` | 0 | 0-604800 | 0 = wolves are permanent; otherwise removed after this time. |
| `stasisDelayTicks` | 0 | 0-1200 | Delay of the stasis rod teleport. |
| `logToFile` | `true` | boolean | Append every strike to `logs/unstable_orbitals.log`. |

## Build locally

Needs Java 21.

```
# with a locally installed Gradle 9.2+ (no wrapper jar needed):
gradle build

# or generate the wrapper once, then use it:
gradle wrapper --gradle-version 9.2.1
./gradlew build
```

The mod jar is `build/libs/unstable_orbitals-1.0.1.jar` (ignore `-sources` and `-dev`). Put it in the server's `mods/`
folder together with **Fabric API** for 1.21.11.

`gradle/wrapper/gradle-wrapper.jar` is a binary file and is not included. `./gradlew` and `gradlew.bat` need it; the
GitHub workflow does not (see below).

## Build on GitHub Actions

`.github/workflows/build.yml` runs on push, pull request and manual dispatch with Temurin 21 and `gradle/actions/setup-gradle@v4`.
If `gradle/wrapper/gradle-wrapper.jar` is missing it installs Gradle 9.2.1 through `setup-gradle` and runs `gradle build --no-daemon`;
otherwise it runs `./gradlew build --no-daemon`. The remapped jar (without `-sources` and `-dev`) is uploaded as the artifact `unstable-orbitals-jar`.

## Project layout

```
com.unstableorbitals
  core       UnstableOrbitals (entrypoint), Log
  config     OrbitalConfig, Defaults
  scheduler  Scheduler, Job
  rod        RodType, RodData, RodFactory, RodUseHandler, BobberTracker, RodInventory, Target
  strike     StrikeJob, SpawnPlan, StrikeLauncher, TntPlans, SkullPlans, RailgunPlans, WitherCannonJob, ChunkLoader, Geometry, StrikeContext
  summon     WolfPlan, GolemPlan, BossPlan, Effects
  utility    StasisRod, StasisTotem, MafiaRod, ThornsRod, RedstoneRod
  command    OscCommand
  mixin      FishingHookMixin (persistent bobbers), LivingEntityMixin (stasis totem)
  util       Fx, Heights, Placement, Raycast
```

## If the build fails

This project targets the 1.21.11 Mojang-mapped sources. The few places that depend on exact names (permission API,
mixin targets, a handful of entity methods) are listed in the "VERIFY NOTES" that were delivered with the code; the
compiler error will point at the file and line.

## License

MIT, see `LICENSE`.
