# Mr Pink's Potion Pack

[![Tests](https://github.com/keeeal/mr-pinks-potion-pack/actions/workflows/tests.yml/badge.svg?branch=1.21.1-neoforge)](https://github.com/keeeal/mr-pinks-potion-pack/actions/workflows/tests.yml)
[![Format](https://github.com/keeeal/mr-pinks-potion-pack/actions/workflows/format.yml/badge.svg?branch=1.21.1-neoforge)](https://github.com/keeeal/mr-pinks-potion-pack/actions/workflows/format.yml)

Four stackable energy drinks for Minecraft Java Edition 1.21.1. Mix colours to
change your abilities, or repeat a colour to go faster with the same effects.

## Installation

Install NeoForge 21.1.x for Minecraft 1.21.1. Download the mod JAR from
[GitHub Releases](https://github.com/keeeal/mr-pinks-potion-pack/releases/latest)
and put it in the `mods/` folder on both the client and server.
Aquaculture 2 is optional.

## Finding drinks

Drinks stack to 24. In Creative, open Food & Drinks or use
`/give @s mr_pinks:blue_potion`. The other IDs are `mr_pinks:gold_potion`,
`mr_pinks:red_potion` and `mr_pinks:white_potion`.

Look for **Mr Pink** and his permanent pink aura in populated villages.
Each vendor offers one random drink for **5 iron nuggets**. A purchase
exhausts that vendor's drink stock for all players for 24 real hours, including
server downtime. Unsold stock also rerolls after 24 hours. The same colour
can come up again. Sleeping and changing the world time have no effect.

Each newly spawned wandering trader has a 50% chance to be Mr Pink.
He keeps his llamas and normal despawn timer, but replaces all ordinary
trades with the same two offers and wears the pink aura.

Both types of Mr Pink also pay **7 iron nuggets for 1 tin can**. They
accept Aquaculture 2's can when available, otherwise `mr_pinks:tin_can`.
Returns are repeatable even when drinks are sold out and never reset the timer.

Loaded adult villagers check for a vendor every 10 seconds. An unemployed
adult gets priority, followed by unnamed novices with no trade XP. If all
adults are protected, an additional vendor joins the village.

In Survival each drink returns Aquaculture 2's tin can when available or
`mr_pinks:tin_can` otherwise. Find the latter in Ingredients. Smelting it
for 7.5 seconds or blasting it for 3.75 seconds yields seven iron nuggets
and 0.7 XP.

## Drinks and movement

Every can, including a duplicate, resets the timer to 45 seconds.
The first can grants Speed V. Each additional can adds three levels,
reaching Speed XX (500% of base speed) after six cans.
Combining all four colours immediately grants Speed XX.
The speed boost leaves your field of view unchanged. Milk or expiration resets the count. A new colour replaces the previous set of effects.
The Shakes affects both visible hands and held items in first person.
Every can, including duplicates, increases the tremor up to level VI.
Drinking all four colours removes it immediately, even at maximum speed.

When the 45-second timer runs out, you get vanilla Slowness I for three
seconds. Changing colours, refreshing the timer or drinking milk skips this penalty.

Every combination grants Feather Falling X, which prevents all fall damage
without boots. It expires five seconds after the drink timer (up to 50
seconds total). Milk clears it immediately.

## Advancements

Each of the 15 colour combinations unlocks a one-time advancement under
Husbandry. Its title matches the combination’s particle colour. Drink the
colours in any order. Repeating a colour does not unlock a new advancement.

## Effects by colour

Effects that hit mobs can also hit passive creatures and other players.
The table notes exceptions.

| Colours | Effects and controls |
| --- | --- |
| Blue | Breathe underwater, gain Night Vision while submerged and swim faster with Dolphin’s Grace. Lose air on land and go blind at zero air. |
| Gold | Only forward input works. Build speed rapidly by facing the direction of your slide. The sharper the turn, the less forward input changes your momentum. Knockback changes your slide. Hold sneak for three seconds to brake. Walls hurt. |
| Red | Stay visibly on fire, resist fire and lava damage and ignite contacts for four seconds. After two seconds standing still, lose three hearts per second until you move. |
| White | Both forward and backward move backwards. Jump Boost IV. |
| Blue + Gold | Ricochet off walls, floors and creatures. Wall and creature impacts preserve 90% of incoming horizontal speed and lock horizontal movement for one second while still allowing jumps. Floor bounces retain 75% of downward speed. Sneak before impact to dampen rebounds. |
| Blue + Red | Ground time charges five blocks per second. Jump to release or launch automatically at six seconds (30 blocks). Takeoff pushes nearby creatures. |
| Blue + White | Rewind three seconds every six seconds. Stand still for one second and sneak at rewind time to skip it. |
| Gold + Red | Resist knockback, ram creatures, smash soft blocks and take 75% less damage. Crashing into a solid obstacle costs two hearts and causes three seconds of nausea. |
| Gold + White | Sprint automatically, step up 3.5 blocks and preserve momentum in long jumps. Every two to four seconds, surge forward ten blocks in 0.4 seconds with a rushing sound. |
| Red + White | Deal 5× melee damage and launch targets. Bows and crossbows deal 2× damage, including firework rockets. Melee hits, bow or crossbow shots and starting to mine with the wrong tool propel you backwards and deal one heart of damage per recoil. |
| Blue + Gold + Red | Pull items from 16 blocks away. Mobs within eight blocks orbit you. Tap sneak to fling nearby mobs and players away. Resist knockback and take 90% less damage. |
| Blue + Gold + White | Quarter gravity, Jump Boost IV, air steering and a second jump. Sneak in the air to dive. Falls over one block trigger a shockwave that damages nearby targets. Damage and area grow with fall distance. |
| Blue + Red + White | Within eight blocks, Slowness III reduces mob speed by 45%. Projectiles (including arrows and fireworks) move at 10% speed until they leave. The slowdown excludes players. See glowing outlines of mobs and players within 24 blocks, eat instantly and gain Night Vision, Haste 255 and Rapid Strikes IV. No sleep. |
| Gold + Red + White | Sprint without hunger cost, run over water, stand on lava and run up walls. Lava Stride does not grant fire immunity. Keep moving after leaving the ground or a wall to run on air for up to two seconds. Heal one heart per second of movement. Stopping forces a two-second crouch. |
| All four | Maximum speed, invincibility, full health, saturation, night vision, water breathing, Haste 255, removal of harmful effects, Strength XXXIII, Rapid Strikes C and 10× block and entity reach. |

### All four colours (Mr Pink)

When you drink the fourth distinct colour, the **MR PINK** title appears
with layered beacon and amethyst sounds that only you hear. Additional
drinks refresh the timer without replaying the title or sounds.

You also gain the item magnet, mob orbit, gravitational slam and knockback
resistance from Blue + Gold + Red, plus all Blue + Red + White benefits.
You can still sleep. Mr Pink grants no creative flight.

Mr Pink also grants Dolphin’s Grace, Jump Boost IV, automatic sprinting, 3.5-block steps, low gravity,
air steering, double jumps, wall running, two seconds of air walking,
and water and lava traversal.
Ground time builds pressure. Sneak and jump to launch, then release sneak
and press it again in midair to dive. Takeoff blasts, ramming and landing
shockwaves can affect nearby mobs and players. Flying suspends these bonuses.

### Controls and configuration

Rapid Strikes speeds up hand swings, melee recharge and mining, and
shortens the delay between blocks. Hold attack on a target to strike again as soon
as the weapon recharges. Swings take at least one game tick.

Gold + Red and Mr Pink let you move through leaves, dirt, sand, cobwebs, glass and glass
panes in Survival. Blocks in your path break on contact using normal break
permissions. Ground beneath your feet stays solid. Set
`wreckingBallBreaksBlocks = false` in the server config to disable terrain damage.

## Development

Use JDK 21 and the included Gradle wrapper. Make is optional.
Spotless uses Google Java Format with the four-space AOSP style.
The build includes a formatting check. Run `make format` to fix any violations.

| Task | Make | Gradle |
| --- | --- | --- |
| Build the mod in `build/libs/` | `make build` | `./gradlew build` |
| Run NeoForge game tests | `make test` | `./gradlew -PgameTests runGameTestServer` |
| Format Java sources and game tests | `make format` | `./gradlew spotlessApply` |
| Check formatting without writing files | `make check-format` | `./gradlew spotlessCheck` |

Run `./gradlew runClient` to play. Game tests use a separate world under
`run/gametest`. On Windows,
use `gradlew.bat` in place of `./gradlew`.

## Releases

Set the version in `build.gradle` and publish a GitHub release tagged with
that version. The [release workflow](.github/workflows/release.yml) builds
the tagged commit and attaches the mod JAR to the release.

## License

[CC0-1.0](LICENSE)
