# Weapons: what the plugin tells the mod, and what the mod sees by itself

The plugin decides everything a weapon does; the mod draws it. The plugin's side is `WeaponFx`, `WeaponArsenal` and
`WeaponResonance` in `moe.mchdf.util.dungeon`, the mod's is the package `client.weapon`. Change both together.

Players with the mod do not get the plugin's own display of the same things: `DisplayFx.plainly` hides the display
entities from them and `Onlookers.particles` leaves them out. Everyone else sees what they always saw.

## What needs no message

- **Which weapon it is** stands on the item: `PublicBukkitValues` → `mcutil:dungeon_weapon`, "family;tier;trait,trait".
- **The light that runs over a weapon** from tier 3 up (`Shine`), in every hand and on every screen. It takes the
  place of the enchantment glint, except in a world that a shader pack draws (`ShaderPack`): there the weapon is left to
  the game, glint and all.
- **Swings** (`Swings`) of every player, as soon as the arm moves: at once for one's own. Like the plugin, the mod
  leaves out a swing that comes less than 0.8 of the weapon's recovery after the last one drawn.
- **Drawing a bow, raising a trident, charging a cannon**: from how long the item has been in use.
- **How an arrow or a trident flies**, strikes a wall and comes back: from the entity itself.
- **That a mob has died of a hit**, if it dies within a quarter of a second.

## `WeaponFx`

It goes to every player with the mod within 64 blocks, the weapon's owner (`who`) included. `mobs` are entity ids,
seconds are seconds, places world coordinates, and a direction is three numbers, a vector of length 1.

| act | mobs | n | meaning |
| --- | --- | --- | --- |
| `hit` | the mob | `[dx, dy, dz]` | A melee hit with the weapon recovered, or one of the others a sword's sweep has caught with it. From the cannon: its wave went through the mob. |
| `hit` | the mob, the arrow or trident | `[dx, dy, dz, x, y, z, on]` | It struck at x, y, z. `on` 1: it goes through and flies on (관통). |
| `echo_hit` | the mob | `[dx, dy, dz]` | The cannon's echo went through the mob. |
| `shot` | the arrow | `[full]` | An arrow left the bow; `full` 1 if that was drawn all the way. |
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

The arrow and the trident appear on the client a little after their message (`Flights` waits for them).

To try one in the mod's own world (`tools/play`): `send Dungeon {"in":true}`, then
`cmd item replace entity @s weapon.mainhand with netherite_sword[custom_data={PublicBukkitValues:{"mcutil:dungeon_weapon":"sword;5;fire"}}]`,
and with the ids that `call io.github.mchdf.mcutil.dev.Weapons#ids` gives,
`send WeaponFx {"who":1,"family":"sword","tier":5,"act":"fire","mobs":[2],"n":[3]}`.
