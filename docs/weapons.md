# Weapons: what the plugin tells the mod, and what the mod sees by itself

The plugin decides everything a weapon does; the mod draws it. The plugin's side is `WeaponFx`, `WeaponArsenal`,
`WeaponResonance` and `WeaponDaggers` in `moe.mchdf.util.dungeon`, the mod's is the package `client.weapon`. Change both
together.

Players with the mod do not get the plugin's own display of the same things: `DisplayFx.plainly` hides the display
entities from them and `Onlookers.particles` leaves them out. Everyone else sees what they always saw.

## What needs no message

- **Which weapon it is** stands on the item: `PublicBukkitValues` → `mcutil:dungeon_weapon`, "family;tier;trait,trait".
- **The light that runs over a weapon** from tier 3 up (`Shine`), in every hand and on every screen. It takes the
  place of the enchantment glint, except in a world that a shader pack draws (`ShaderPack`): there the weapon is left to
  the game, glint and all.
- **Swings** (`Swings`) of every player, as soon as the arm moves: at once for one's own. Like the plugin, the mod
  leaves out a swing that comes less than 0.8 of the weapon's recovery after the last one drawn.
- **Raising a trident, charging a cannon**: from how long the item has been in use.
- **How a trident flies**, strikes a wall and comes back: from the entity itself.
- **That a mob has died of a hit**, if it dies within a quarter of a second.

## `WeaponFx`

It goes to every player with the mod within 64 blocks, the weapon's owner (`who`) included. `mobs` are entity ids,
seconds are seconds, places world coordinates, and a direction is three numbers, a vector of length 1.

| act | mobs | n | meaning |
| --- | --- | --- | --- |
| `hit` | the mob | `[dx, dy, dz]` | A melee hit with the weapon recovered, or one of the others a sword's sweep has caught with it. From the cannon: its wave went through the mob. |
| `hit` | the mob, the trident | `[dx, dy, dz, x, y, z, on]` | It struck at x, y, z. `on` 1: it goes through and flies on (관통). |
| `echo_hit` | the mob | `[dx, dy, dz]` | The cannon's echo went through the mob. |
| `thrown` | the trident | | |
| `charge` | | `[seconds, over]` | The player began to charge a cannon that needs so many seconds, and then `over` more for all of 과충전 (0 without it). |
| `wave`, `echo` | | `[x, y, z, dx, dy, dz, length, over]` | The cannon's wave from the eye to where it ends, and its echo 0.5 s later. `over` 0-1 is how far into 과충전 it was held. |
| `fire`, `bleed`, `frost` | the mob | `[seconds]` | 화염, 출혈, 냉기 stay on the mob for so long from now. |
| `bled` | the mob | `[wounds]` | The wounds hurt once more, once a second. |
| `push` | the mob | `[dx, 0, dz]` | 넉백. |
| `chain` | the mob the lightning leaves, then the one it jumps to | `[x, y, z]` | 연쇄 번개, of the weapon or of the power-up. The thunder comes as a sound. See below. |
| `execute` | the mob | | 처형: the bonus against a mob that is nearly dead. |
| `drain` | the mob | `[health]` | 흡혈: this kill healed the player. |

연쇄 번개 goes from mob to mob: the one that was hit (for the power-up, killed), then always the nearest of its targets that
it has not struck yet. Every jump is a message of its own, 0.1 s after the last, and the plugin hurts the mob in the same
tick, so that the damage falls when the bolt arrives. x, y, z is the middle of the mob it leaves, for when that one is
already gone. If more mobs follow in one message (plugin 1.1.0 sends all of them at once, without a place), the mod lets the
lightning go through them in that order, 0.1 s apart.

The trident appears on the client a little after its message (`Flights` waits for it).

## 비도: six daggers, and no entity at all

Six daggers hang in the air around the player. While the right button is held, one after another flies off, every 0.3 s,
and sticks in the first mob or wall. A left click tears all of them loose and brings them back; that hurts once more, the
mobs they stuck in and the ones on their way. The plugin flies them by numbers alone, so no client knows an entity for one.
A player whose mod says that it draws them (`Wire.Hello.draws` has `Wire.DAGGER`) gets the messages below; everyone else, a
player with an older mod too, sees them as item displays that are hidden from the first.

The item is a piece of `minecraft:flint` that wears the vanilla model `golden_sword`. The mod puts its own dagger in its
place wherever the item is drawn. Neither button makes the client "use" or "attack" anything with it: the plugin takes
the clicks the game sends by itself, every 4 ticks while the right button is held, and the swing of the arm. For a throw
the plugin makes the arm swing, which every client shows without sending a swing of its own back.

Each dagger has a number: 0-5 are the six, in the order they are thrown from a full set, and higher ones, never the same
twice at a time, are the extra daggers of 멀티 샷. Where the plugin reckons what it hits, the mod draws by the same law:

- **The throw**: in a straight line, 36 blocks a second, from the eye (the mod leads it over from the hand). It reaches 12
  blocks; one that meets nothing falls to the floor from there.
- **The way back**: straight to the player wherever they are by then, through walls; *t* seconds after it came loose at
  7 + 34 *t* blocks a second. The daggers of a recall come loose one after the other, the *i*th (from 0) after
  0.05 + 0.035 *i* s. What came back hangs in its place again and can be thrown.

| act | mobs | n | meaning |
| --- | --- | --- | --- |
| `throw` | | `[id, x, y, z, dx, dy, dz, two]` | Dagger `id` leaves x, y, z in this direction. `two` 1: it is an extra one that goes along with the dagger thrown just before. |
| `hit` | the mob | `[dx, dy, dz, x, y, z, on, id]` | Dagger `id` struck the mob at x, y, z. `on` 1: it goes through and flies on (관통), otherwise it sticks there and goes along with the mob. When the mob is gone, it lies on the floor below. |
| `stick` | | `[id, x, y, z, dx, dy, dz, seconds]` | Dagger `id` is going to stick in the floor or a wall at x, y, z, pointing that way, in so many seconds: 0 for the wall it flew into, more for the fall after 12 blocks. |
| `recall` | | `[id, id, ...]` | All of these come loose, in this order, and fly back. |
| `cut` | the mob | `[dx, dy, dz, count, percent]` | The recall hurt the mob: `count` daggers were torn out of it or went through it, in this direction. `percent` is what 깊이 박기 added, 0 without it. |
| `whirl` | | `[seconds]` | 칼바람: the daggers that came back circle the player for so long from now, instead of hanging in their places. |
| `whirl_cut` | the mobs | | 칼바람 cut these, every half second, up to 2.5 blocks from the player. |
| `home` | | | Every dagger is in its place again without a flight, and no whirl goes on: a new floor, another weapon, the player went down. |

`fire`, `bleed`, `frost`, `execute`, `drain` and `bled` come as for every weapon, also from a thrown dagger; `chain` and `push`
only from the recall, once for every mob.

A viewer who comes near later has missed what went before: a dagger the mod was never told of hangs in its place until the next
message names it.

To try one in the mod's own world (`tools/play`): `send Dungeon {"in":true}`, then
`cmd item replace entity @s weapon.mainhand with netherite_sword[custom_data={PublicBukkitValues:{"mcutil:dungeon_weapon":"sword;5;fire"}}]`,
and with the ids that `call io.github.mchdf.mcutil.dev.Weapons#ids` gives,
`send WeaponFx {"who":1,"family":"sword","tier":5,"act":"fire","mobs":[2],"n":[3]}`.
