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
same again; *Mod* says which it adds. Those are heard by everyone with the mod, from where the act is. They are sound
effects, never music; a sound of the server's that is a note is left out by the mod, which plays its own *in place* of it.

## The eight that work without the mod too

### charge_horn · 돌진의 뿔
Hold to gather, let go to charge ahead. Cooldown 12 s.

- → `aim` · `cancel` · `release` `[dx, dy, dz, strength]`: strength 0-1, full after 1.1 s. The plugin counts for
  itself and believes at most 0.15 beside that.
- ← `dash` `[strength, distance, seconds, x, y, z, dx, dz]`: at once. The player moves `distance` blocks (6 to 10,
  less before a wall) from x, y, z along dx, dz in 0.4 s, the way done being 1 - (1 - t)³. Sound: goat horn.
- ← `hit` `[x, y, z]` `mobs` the one mob struck, within 1.6 blocks of the way: ×1, thrown sideways, dazed 1.4 s.
- ← `land` `[x, y, z]`: 0.45 s after `dash`. Sound: mace on the ground.
- *Mod*: a beast paws the ground, snorts, and stamps when the horns have closed; it roars, in place of the goat horn,
  and gallops off with the wind in the player's ears, rams every mob skull first and lands so that the ground cracks
  and stones fall.

### gust_rod · 돌풍 막대
One press. Cooldown 15 s. No damage.

- → `use`
- ← `use` `[x, y, z, radius 5, seconds 1]`: a wall of wind runs out to the radius, its distance being
  radius · (1 - (1 - t)³). Sound: breeze wind burst.
- ← `hit` `mobs`: whom the wall has just reached, thrown outwards and up, dazed 1.2 s. A boss is only nudged.
- *Mod*: a wall of air rolls away, lower and lower, with flapping clothes, grit and leaves; mobs whoosh past and drop
  with a thud; the air is drawn back in and everything trickles down.

### echo_shard · 메아리 조각
One press. Cooldown 20 s.

- → `use`
- ← `use` `[x, y, z, speed 13, damage radius 8, gap 2, rings 5]`: a wave runs through the room at 13 blocks a second.
  Sound: sonic boom.
- ← `heard` `mobs`: whom the wave has just touched; ×0.8 within the damage radius. They are seen through everything
  from now until the last ring.
- ← `ring` `[i, of]` `mobs` all still alive that were heard: 2, 4, 6, 8 and 10 s after `use`, i from 1. Every one
  takes ×0.1. Sound: amethyst, higher each time.
- *Mod*: the shard cracks, the wave thuds against the walls and comes back as a dull echo; every mob it finds crackles
  dryly. Bodies creak up to each ring, then crack inside with a dull thump, in place of the amethyst.

### thorn_shell · 가시 껍데기
One press. Cooldown 25 s.

- → `use`
- ← `use` `[seconds 3]`: half of every blow is blocked. Sound: turtle shell put on.
- ← `block` `[amount]` `mobs` the attacker or nobody: a blow was caught. The thorns hit the attacker 0.1 s later for
  the same amount. Sound: shield.
- *Mod*: branches bend, crack and lock with a clack of wood; every blow is a dry crack, answered by thorns that pierce
  the attacker; before the end the wood groans, then it breaks into splinters and leaves.

### blood_tear · 핏빛 눈물
One press. Cooldown 30 s.

- → `use`
- ← `use` `[seconds 5]`: 30 % of what the player's weapon takes heals them. Sound: respawn anchor.
- ← `flow` `[healed, x, y, z]` `mobs` the mob hit: blood flows from there to the player. The healing has happened.
- *Mod*: a heavy drop bursts and blood gushes out, in place of the respawn anchor; flesh throbs wetly with the veins
  (user only); every cut tears, is sucked in and swallowed with a gulp; at the end it drips away and dries.

### greed_idol · 탐욕의 우상
One press, once a room. Worn, it gives +20 % silver.

- → `use`
- ← `use` `[x, y, z, silver, seconds 2.7]`: the silver is paid and the idol rises from the floor at x, y, z, 5.4
  blocks ahead of the player or nearer before a wall. It faces the player. Sound: respawn anchor humming.
- ← `heal` `[amount]`: 2.7 s after `use`. The player is healed fully. Sound: amethyst chime.
- `end` before that: the silver has been given back.
- *Mod*: in place of both of the plugin's sounds the floor cracks and a stone block scrapes up and sets down, sniffs
  greedily while coins pour into its mouth, and bites; with `heal` it gulps them down and the player breathes out; then
  it crumbles.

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
- *Mod*: in place of the bell a catch falls in and ticks run up with the hands, until the works jam and all is still;
  ice creeps, a slow dull tick, dry blows; the gears catch, and with `go` everything shatters loose.

### lightning_rod · 벼락 피뢰침
Hold to choose the place, let go. Range 24. Cooldown 35 s.

- → `aim` · `cancel` · `release` `[dx, dy, dz]` `target`
- ← `fall` `[x, y, z, first 0.3, gap 0.4, strikes 3, radius 2]`: the rod falls to that place; the first strike comes
  0.3 s later, the others 0.4 s apart. The plugin has settled the place: a mob's feet, the point on the floor, or, for
  a wall, the floor 0.5 blocks before it. `LightningRod.ground` in the mod finds the same place for the mark.
- ← `strike` `[i, x, y, z]` `mobs` hit, ×2 each: i from 0. The vanilla lightning is hidden from players with the
  mod; they hear impact and thunder.
- *Mod*: static that thickens and far thunder while aiming, for the player only; iron rams into the stone and draws
  sparks; every strike snaps, hisses and jumps to the mobs; at last the ground sizzles and the iron ticks as it cools.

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
- *Mod*: while aiming a chain swings, for the player only; its links rattle out for as long as the hook flies, iron
  bites into stone or armour, a winch hauls, and body and chain slam down in a heap. A boss gets no pull, the chain
  just falls.

### tumbling_weight · 뒤집는 추
Hold, flick the mouse. Range 9. Cooldown 22 s from the flick, none for letting go without one. From depth 1. The player
can walk meanwhile, but the mouse belongs to the weight.

- → `aim` · `cancel` · `flick` `[dx, dy, dz]`: one of the six directions along the axes; up, down, or to the wall nearest
  to the left or right of the view. `cancel` is letting go without a flick, and is answered with `end`.
- ← `heavy` *user* `mobs`: right after `aim`, the bosses in range. They do not fall, so the mod marks no place for them.
- ← `fall` `[x, y, z, radius 9, dx, dy, dz, seconds 2, …]` `mobs`: everybody in range falls that way. The numbers go on
  with four for each mob, in the same order: px, py, pz is where its soles will hit, then how long it takes to get there.
  Sound: mace swung through the air.
  - Up: the ceiling straight above it. Sideways: the first wall or pillar on a line from the middle of its body, at the
    height floor + 0.6 + 2.9 · frac(entity id · 0.618034), so that they do not all hit the same spot. Down: where it stands.
  - It falls with 25 blocks/s², each mob with that times 0.86 to 1.12 of its own, so that they do not hit all at once.
    What it has done of the way after t seconds is u = (t / flight)²; what it still has to go across that, to the height of
    its place on the wall, it has done to 1 - (1 - 1.6u)³. Down it is 0.1 s.
  - `Fallen.landing` in the mod finds the same places for the marks while aiming.
  - Mobs turn over only on the screen. On the server they stand upright as ever: under the ceiling with their head at the
    place, at a wall half their width off it, their feet at most half their height below the place and never under the floor.
- ← `tug` `mobs`: with `fall`, the bosses. ×1; they do not move.
- ← `crash` `mobs`: those that have hit just now. Ceiling ×0.8, wall or pillar ×1.2, floor ×0.4. They stay there until
  `back` and have no will. Sound with the first of a use: mace on the ground.
- ← `back` `[seconds, …]` `mobs`: 2 s after `fall`. Everybody drops to the floor; each takes as long as the number at its
  place says, 0 if it never left it. From the ceiling it takes ×0.8 again as it lands. Then they lie for 0.5 s and get up in
  0.5 s: dazed for 1 s after landing. If no `back` comes within 0.6 s, the mod lets them go by itself.
- Players do not fall. A mob that dies on the way is left out of what follows. Mobs must not be pulled back into the room or
  take damage from the fall by themselves meanwhile.
- *Mod*: a chain runs out and jerks tight, and creaks as the weight swings; masonry groans and loose stones rattle to where
  down is now; bodies slam into stone, which crumbles; the chain goes slack, and bones crack on the floor.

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
- *Mod*: a wet brush is dipped and its bristles drag, louder and denser the faster the stroke; a ring swirls shut with
  a slam and boils, in place of the evoker; a cut tears wetly, bolts stab and splatter, a failed stroke slaps to the
  ground.

### rewind_glass · 되감는 모래시계
One press. Cooldown 45 s.

- → `use`. The trail goes back 4 s at most and is forgotten when a fight begins and when the player is moved.
- ← `use` `[seconds 0.95, move 0.5, health, health then, x, y, z, yaw, pitch, …]` `mobs` slowed: the path from here
  back to there, up to 20 points evenly over the time. The server moves the player `move` after `use`: the mod should
  not show their real view between `use` and `land`. Nothing hurts them meanwhile. Sound: beacon off.
- ← `land` `[x, y, z, health]`: 0.95 s after `use`. The health is set. Sound: beacon on.
- ← `forget` *user*: the trail so far is gone; for the shadow that shows where it leads.
- *Mod*: in place of the beacon glass and brass clunk over and sand streams past, fastest in the middle, with steps and
  blows of the past that swell and break off; all of it stops dead, then a dull thump, the glass is set down and the
  last grains trickle.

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
- *Mod*: a thread whips out, winds round the mob and is pulled tight, in place of the evoker, and its limbs clack into
  the pose; joints creak with every step while the threads fray and snap in the player's ears; at the end they tear one
  after another, and wood and bones clatter to the ground.

### beating_heart · 뛰는 심장
No cooldown: five cells to fill.

- The beat runs in the mod: every 1.05 s, from when the relic is put on.
- → `beat`: sent right before the attack itself when the player attacks (melee), throws a dagger or a trident, calls the
  daggers back, or releases the cannon within 0.2 s of a beat. The plugin takes a hit whose attack lies within 3 ticks of a `beat` as
  one on the beat. It takes no more beats than there are: a `beat` less than 10 ticks after the first on a beat is another attack
  on that same beat, which hurts more as well but fills no second cell.
- ← `beat` `[cells, of 5]` `mobs` the mob: a hit on the beat, ×1.4 (every hit of that attack), one cell more. Sound:
  warden's heartbeat, higher with every cell.
- ← `miss` `[cells, of 5]`: an attack beside the beat has hit; one cell fewer. Not sent when there was none to lose, nor for a
  thrown dagger: those come too often to keep to the beat. Calling the daggers back is an attack like any other.
- → `use`: with five cells.
- ← `use` `[x, y, z, radius 7, 0.045]` `mobs` in the radius: the heart bursts and is empty. The wave reaches a mob
  0.045 s for every block later: ×1.6, thrown, dazed 1 s. The player is healed by 3. Sound: heartbeat, explosion.
- *Mod*: a wet heartbeat in the player's own ears while a mob is near or a cell is full, heavier with every cell, its
  sinews creaking when full; blows thump into flesh, with a beat that is always the same in place of the plugin's
  rising one; the burst tears open, blood rains down and the heart beats once more, weakly.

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
- *Mod*: a big sheet unfolds and a pen scratches in every room; paper rips, slowly at first and then all at once, while
  wind is sucked through; feet land in dust and scraps of paper flutter down.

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
- *Mod*: something heavy rushes off and tears the air away as it opens; in place of the beacon a growing rumble, gulps
  of air and dragged stones, ever faster. 0.18 s before the burst everything breaks off, the server's portal too, so
  the star has to go out on time. Then rock and ground burst and rubble rains.
