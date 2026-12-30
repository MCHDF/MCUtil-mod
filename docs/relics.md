# Relics: what the plugin and the mod tell each other

The plugin decides everything a relic does. The mod says what the player does with it (`Wire.RelicUse`) and draws
what comes of it (`Wire.RelicFx`). The plugin's side is `RelicSkill` and its subclasses in
`moe.mchdf.util.dungeon`, one class per relic; the numbers below are its constants. Change both together.

To try a relic without its graphics: `tools/play do 'relic chain_hook aim' 'relic chain_hook release look' 'relicfx'`
(see `Relics` in `src/dev`).

## For every relic

**Which relic the player wears** is in `Wire.Hud.relic`: id, name, cooldown, `spent` (the idol's one use for this
room is gone) and `charge` of `chargeOf` (the heart's cells). The item itself stays in the off hand, where the
server keeps it; the mod draws it nowhere.

**The key.** The mod takes the swap-hands key for itself. The plugin ignores that key from a player with the mod.

**`RelicUse`**: `relic` has to be the worn one. `n` is empty and `target` is -1 where nothing else is said.
A direction is three numbers, a vector of length 1. Where a direction may be left out, the plugin takes where the
player looks. `target` is the entity id of the mob under the crosshair: a hint, taken if that mob really stands
there (0.75 blocks of slack), otherwise the plugin takes the first mob on the line. More than 6 messages in one tick
or more than 128 numbers are dropped.

**`RelicFx`** goes to every player of the party with the mod within 64 blocks, the user (`who`) included; the
messages marked *user* only to the user. All messages of one use have the same `cast`. Seconds are seconds, places
are world coordinates, `mobs` are entity ids. The times given count from the message that is named.

| act | meaning |
| --- | --- |
| `no` | *user*, `cast` 0. Refused: cooldown, no target, not here. The plugin shows why in the action bar; the mod puts away what it began to draw. |
| `aim` | The player holds the key; a relic that is held has begun. Same `cast` as what follows. |
| `end` | Cut short: let go without using it, the player went down, left or swapped the relic, the mob died. Everything of this `cast` fades out. Nothing of it follows. |

The other acts are listed below. A use that comes to its own end sends no `end`.

**Damage** is always the player's weapon power times the number given. Mobs die, fly and freeze by themselves: the
mod only draws. *Thrown* and *dazed* mobs are moved by the server and have no will meanwhile. Bosses are never
thrown, dazed or pulled unless it says so.

**Sounds** are played by the server for everyone, with the act they are listed at. The mod may add its own, not the
same again; *mod* says which it adds. Those are heard by everyone with the mod, from where the act is.

## The eight that work without the mod too

### charge_horn · 돌진의 뿔
Hold to gather, let go to charge ahead. Cooldown 12 s.

- → `aim` · `cancel` · `release` `[dx, dy, dz, strength]`: strength 0-1, full after 1.1 s. The plugin counts for
  itself and believes at most 0.15 beside that.
- ← `dash` `[strength, distance, seconds, x, y, z, dx, dz]`: at once. The player moves `distance` blocks (6 to 10,
  less before a wall) from x, y, z along dx, dz in 0.4 s, the way done being 1 - (1 - t)³. Sound: goat horn.
- ← `hit` `[x, y, z]` `mobs` the one mob struck, within 1.6 blocks of the way: ×1, thrown sideways, dazed 1.4 s.
- ← `land` `[x, y, z]`: 0.45 s after `dash`. Sound: mace on the ground.
- *Mod*, in D: hooves, a snort and a deep horn growing on A until the horns have closed; horns on G over a gallop, a
  note of the chord higher for each mob struck; bell, bass and horns land on D with the plugin's horn.

### gust_rod · 돌풍 막대
One press. Cooldown 15 s. No damage.

- → `use`
- ← `use` `[x, y, z, radius 5, seconds 1]`: a wall of wind runs out to the radius, its distance being
  radius · (1 - (1 - t)³). Sound: breeze wind burst.
- ← `hit` `mobs`: whom the wall has just reached, thrown outwards and up, dazed 1.2 s. A boss is only nudged.
- *Mod*, in D major: a flute that runs out with the wall, gusts and a wind chime going round, a note higher on harp
  and bells for each mob thrown, and a soft thud when it is down again.

### echo_shard · 메아리 조각
One press. Cooldown 20 s.

- → `use`
- ← `use` `[x, y, z, speed 13, damage radius 8, gap 2, rings 5]`: a wave runs through the room at 13 blocks a second.
  Sound: sonic boom.
- ← `heard` `mobs`: whom the wave has just touched; ×0.8 within the damage radius. They are seen through everything
  from now until the last ring.
- ← `ring` `[i, of]` `mobs` all still alive that were heard: 2, 4, 6, 8 and 10 s after `use`, i from 1. Every one
  takes ×0.1. Sound: amethyst, higher each time.
- *Mod*, in E major: a bell, crystals and a run on the harp with every wave, a note higher for each mob the wave finds.
  A bell swells up to every ring, if any mob was found; each ring is a chord, the melody climbing while the bass goes
  down.

### thorn_shell · 가시 껍데기
One press. Cooldown 25 s.

- → `use`
- ← `use` `[seconds 3]`: half of every blow is blocked. Sound: turtle shell put on.
- ← `block` `[amount]` `mobs` the attacker or nobody: a blow was caught. The thorns hit the attacker 0.1 s later for
  the same amount. Sound: shield.
- *Mod*, in F major: wood and leaves creak open under a chord that spreads upwards; every blow rings on the shell and
  is answered by three thorns up the next chord; at the end the chord falls back home.

### blood_tear · 핏빛 눈물
One press. Cooldown 30 s.

- → `use`
- ← `use` `[seconds 5]`: 30 % of what the player's weapon takes heals them. Sound: respawn anchor.
- ← `flow` `[healed, x, y, z]` `mobs` the mob hit: blood flows from there to the player. The healing has happened.
- *Mod*, in A minor: a gush and a dark chord of horns and harp, a low string with every throb of the veins (user
  only); every cut comes back as the next chord on the harp, so that a fight plays a lament, which comes to rest at
  the end.

### greed_idol · 탐욕의 우상
One press, once a room. Worn, it gives +20 % silver.

- → `use`
- ← `use` `[x, y, z, silver, seconds 2.7]`: the silver is paid and the idol rises from the floor at x, y, z, 5.4
  blocks ahead of the player or nearer before a wall. It faces the player. Sound: respawn anchor humming.
- ← `heal` `[amount]`: 2.7 s after `use`. The player is healed fully. Sound: amethyst chime.
- `end` before that: the silver has been given back.
- *Mod*, in C sharp minor: stone, a gong and the idol's own low voice; a scale that climbs faster with the coins it
  eats; with `heal` C sharp major on horns, bell, harp and crystals.

### stopped_clock · 멈춘 시계
One press. Cooldown 40 s.

- → `use`
- ← `use` `[x, y, z, radius 8, wind 0.55, seconds 3]`: the hands turn. Sound: bell resonating.
- ← `stop` `[seconds, …]` `mobs`: 0.55 s after `use`. These stand still, each for as long as the number at its place
  says: 3 s, a boss 1 s. Sound: a trapdoor shutting.
- ← `cut` `[damage]` `mobs` one: a player with the mod hit a stopped mob. The damage waits; the cut stays visible.
  Never a boss: it is hurt as ever.
- ← `go` `mobs` those with cuts: 3 s after `stop`. All their cuts burst at once. Sound: glass breaking, if there are
  any.
- *Mod*, in B minor: ticks that wind up with the hands and break off under one deep bell; a slow tick-tock, twice as
  fast in the last second; every cut leaves a note of ice, and with `go` all of them run off into D major.

### lightning_rod · 벼락 피뢰침
Hold to choose the place, let go. Range 24. Cooldown 35 s.

- → `aim` · `cancel` · `release` `[dx, dy, dz]` `target`
- ← `fall` `[x, y, z, first 0.3, gap 0.4, strikes 3, radius 2]`: the rod falls to that place; the first strike comes
  0.3 s later, the others 0.4 s apart. The plugin has settled the place: a mob's feet, the point on the floor, or, for
  a wall, the floor 0.5 blocks before it. `LightningRod.ground` in the mod finds the same place for the mark.
- ← `strike` `[i, x, y, z]` `mobs` hit, ×2 each: i from 0. The vanilla lightning is hidden from players with the
  mod; they hear impact and thunder.
- *Mod*: far growling and crackles while aiming, for the player only; air drawn in until the first strike; then a
  chord of horns with every strike, C, D and E major, a spark running up to it on the harp and a zigzag of bells
  coming down with the bolt. The last chord, with a deep horn and a bell, rings out.

## The eight that need the mod

### chain_hook · 갈고리 사슬
Hold to aim, let go to throw. Range 17. Cooldown 14 s.

- → `aim` · `cancel` · `release` `[dx, dy, dz]` `target`
- ← `throw` `[kind, x, y, z, nx, ny, nz, flight, move]` `mobs` the mob, if one: the hook flies to x, y, z in `flight`
  seconds (46 blocks a second). `kind` 0 a mob, 1 a wall with the normal nx, ny, nz, 2 a boss. `move` is how long the
  pull will take. Sound: trident thrown.
- ← `hit` `[x, y, z]` `mobs`: `flight` after `throw`. The hook holds; a mob takes ×0.8. Sound: chain.
- After 0.1 s more the pull: a mob slides to the floor 2.3 blocks in front of the player in 0.35 s with a hop of 1.1;
  or the player flies to the wall in 0.2 s + 0.035 s a block (0.9 off it, the hook 1.5 above their feet, at most 4.4
  over the floor) with a hop of 0.5. Both slow at the ends: t² (3 - 2t). The server moves them; the chain's ends are
  the hook and the player.
- ← `land` `[x, y, z]` `mobs`: the pull is over, the chain comes off. A mob is dazed 1.2 s. Sound: chain breaking.
- A boss is hurt and tugged a little; no `land` follows its `hit`.
- *Mod*, in G minor: a waiting bass while aiming, for the player only; the chain runs out on the banjo for as long as
  the hook flies; the bite is an anvil and a chord of E flat; the chain is reeled in on the guitar for as long as the
  pull, and the horns' long note comes with the landing. A boss gets no pull, the chain just comes off.

### piercing_eye · 꿰뚫는 눈
Held. At most 6.5 s. Cooldown 30 s, from when it closes (none if it was open for less than 0.2 s).

- → `aim` · `release`
- ← `aim`, and when it closes `end`. Sound of `aim`: ender eye set in a frame.
- ← `see` *user* `[side, what, ox, oy, oz, x, y, z, x, y, z, …]` `mobs` `text`: 0.2 s after `aim` and whenever the
  player looks at another wall of the room. `side` 0 north, 1 east, 2 south, 3 west. `what` 0 nothing but wall, 1 a
  room, 2 a secret room behind a cracked wall. ox, oy, oz is the lowest corner of that room's box (21 × 9 × 21, walls
  and floor included). Then the feet of each mob in it. `text` has one line with what the room is, then one line for
  each mob in the same order: its vanilla entity type, with a `*` after it for an elite. `mobs` has their entity ids
  if they already live; the mobs of a fight not begun yet do not, but these are the ones the fight will begin with.
- ← `found` *user* `[side]`: right after `see` with `what` 2, the first time. The wall glows for everyone for a
  minute and the room is on the map. Sound for the user: amethyst chime.
- *Mod*, in E with an A sharp for the unknown: a wet blink and a low hum for everyone; for the user a harp up in whole
  tones, then what is behind each new wall: a dull tap, a fifth for an empty room, C sharp minor on horns that grows
  with its mobs, a question on crystals for a secret, and a fanfare in E major when it is found. The closing runs back
  down.

### blood_brush · 피의 붓
Hold to paint, let go. At most 4 s. Cooldown 20 s.

- → `aim`. While it is held the mobs within 14 blocks of the room are slowed heavily, a boss a little. Sound: brush.
- → `draw` `[shape, dx, dy, dz, …]`: `shape` 0 ring, 1 cut, 2 bolt, as the mod read it; then 6 to 40 points of the
  stroke in order, each as the direction from the player's eyes. Less than a view wide (every point within 72° of
  the middle).
- → `cancel`: nothing was painted, or nothing that can be read. Costs 5 s of cooldown after more than 0.3 s.
- ← `draw` `[shape, ex, ey, ez, dx, dy, dz, …]` `mobs` touched: the stroke as it counts, from the eyes ex, ey, ez.
  A ring whose ends are farther apart than 0.3 of its length counts as a cut.
  - ring, range 16: the mobs inside take ×0.5 and stand still for 2.6 s, a boss 0.85 s. Sound: evoker's spell.
  - cut, range 14: 0.1 s after `draw` ×2, and they are pushed back a little. Sound: sweep.
  - bolt, range 18, over pillars too: 0.1 s after `draw` lightning strikes each for ×1.8. Sound: lightning impact.
- *Mod*, in G minor: the brush plucks a harp as it paints, the higher the stroke the higher the note. A ring closes
  with a chord of horns that holds as long as the bonds, a cut is a bare G and D, lightning leaps down into C minor.

### rewind_glass · 되감는 모래시계
One press. Cooldown 45 s.

- → `use`. The trail goes back 4 s at most and is forgotten when a fight begins and when the player is moved.
- ← `use` `[seconds 0.95, move 0.5, health, health then, x, y, z, yaw, pitch, …]` `mobs` slowed: the path from here
  back to there, up to 20 points evenly over the time. The server moves the player `move` after `use`: the mod should
  not show their real view between `use` and `land`. Nothing hurts them meanwhile. Sound: beacon off.
- ← `land` `[x, y, z, health]`: 0.95 s after `use`. The health is set. Sound: beacon on.
- ← `forget` *user*: the trail so far is gone; for the shadow that shows where it leads.
- *Mod*, in D major: a scale that runs backwards on vibraphone and harp with ticks and sand, fastest in the middle,
  while a breath, a bell and a deep horn on A swell up from where the way ends. All of it breaks off at the landing
  into one bright chord, then a breath and a last tick.

### puppet_string · 꼭두각시 실
One press on a mob within 18 blocks. Not on bosses, riders or mounts. Cooldown 40 s.

- → `use` `[dx, dy, dz]` `target`
- ← `use` `[travel 0.75, hold 5, return 0.45, reach 3.1]` `mobs` the mob, `text` its name (may be empty): the thread
  flies there and takes the view along. The mob stands still from now on.
- ← `tie` `[x, y, z]` `mobs`: 0.75 s after `use`. The player steers. The mod shows the mob's view and holds the
  player's own body still.
- → `steer` `[yaw, pitch, forward, left, jump]`: every tick while tied. `forward` and `left` -1 to 1, `jump` 0 or 1.
  0.18 blocks a tick.
- → `hit`: a blow with the mob's arms, at most every 0.4 s.
- ← `swing` `mobs` struck: 0.1 s after the blow, everything within 3.1 blocks in front, ×0.8.
- → `stop`: let go early.
- ← `out` `[return 0.45, burst 0.55]` `mobs` the mob: 5 s after `tie` or after `stop`. The view flies home; the mob
  can be hurt again and stands still.
- ← `burst` `[x, y, z, radius 3.4]` `mobs` hit: 0.55 s after `out`. An ordinary mob dies, an elite takes ×4, the
  others in the radius ×2 and are thrown. Sound: a small explosion.
- While tied, the other mobs turn on the puppet, nothing hurts it, and the player's own body takes half damage.
- *Mod*, in B minor: a plucked string flies up with the thread; a music box runs down in the player's ears, a step
  lower and thinner with every thread that snaps; at the burst all strings break over a low B and horns.

### beating_heart · 뛰는 심장
No cooldown: five cells to fill.

- The beat runs in the mod: every 1.05 s, from when the relic is put on.
- → `beat`: sent right before the attack itself when the player attacks (melee), looses an arrow or trident, or
  releases the cannon within 0.13 s of a beat. The plugin takes a hit whose attack lies within 3 ticks of a `beat` as
  one on the beat. It takes no more beats than there are.
- ← `beat` `[cells, of 5]` `mobs` the mob: a hit on the beat, ×1.4 (every hit of that attack), one cell more. Sound:
  warden's heartbeat, higher with every cell.
- ← `miss` `[cells, of 5]`: a hit beside the beat; one cell fewer. Not sent when there was none to lose.
- → `use`: with five cells.
- ← `use` `[x, y, z, radius 7, 0.045]` `mobs` in the radius: the heart bursts and is empty. The wave reaches a mob
  0.045 s for every block later: ×1.6, thrown, dazed 1 s. The player is healed by 3. Sound: heartbeat, explosion.
- *Mod*, from D minor to D major: a soft drum on the beat, only in the player's own ears while a mob is near or a cell
  is full, with a note more for every cell; blows on the beat climb D, F, A, C to a D major chord; the burst is three
  horn chords, B flat, C and D, one for each wave.

### torn_map · 찢어진 지도
Press, pick a room. Cooldown 60 s, from `tear`. Not while anybody of the party fights.

- → `use`
- ← `open` *user*: the map may be shown. The rooms are those of `Wire.Floor`. Sound for the user: a page turned.
- → `go` `[x, z]`: the room's place on the floor's grid, `Wire.Room.x` and `z`. One somebody of the party has been in.
- ← `tear` `[seconds 1.25, x, y, z, tx, ty, tz, yaw]`: space tears at x, y, z; the player will stand at tx, ty, tz
  looking along `yaw`. Sound: a page, a portal.
- ← `arrive` `[tx, ty, tz, yaw]`: 1.25 s after `tear`. Sound: enderman.
- `end` instead of `arrive`: a fight began meanwhile. The cooldown is given back.
- Closing the map needs no message.
- *Mod*, in C with an F sharp: every room has its own note on the harp; paper rips faster and faster under a swell
  that ends as the player goes through, and five horns open a wide C major chord with the view.

### black_star · 검은 별
Hold to aim, let go to throw. Cooldown 35 s.

- → `aim` · `cancel` · `release` `[dx, dy, dz]`
- For the line drawn while aiming: the star starts 0.5 ahead of and 0.2 below the eyes with 20.7 blocks a second along
  the look and 2.7 upwards, falls by 29.16 blocks a second², and stops 0.5 over the floor, 0.9 before a block or at
  the room's walls, after 2 s at the latest.
- ← `throw` `[x, y, z, vx, vy, vz, gravity, ex, ey, ez, flight]`: flies from x, y, z and stops at ex, ey, ez after
  `flight` seconds. Sound: ender pearl thrown.
- ← `open` `[x, y, z, seconds 3, radius 7]`: 0.05 s after the flight. It hangs there, risen to at least 1.9 over the floor.
  Sounds: portal, then a beacon humming every second.
- ← `pull` `mobs`: caught just now. They circle the star, closer and faster. Bosses are not.
- ← `burst` `[x, y, z, radius 7]` `mobs` hit: 3 s after `open`. ×3, bosses too; the others are thrown and dazed
  1.2 s. Sound: explosion.
- *Mod*: air drawn in until it opens; then horns that sink, wings that beat faster and faster and two charges that grow.
  0.18 s before the burst everything breaks off, the server's portal and beacon too, so the star has to go out on time.
  The burst is a blow and a C major chord of six horns.
