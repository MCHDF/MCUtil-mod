# Effects

`client/fx` draws light into the world: the engine of the relic and weapon designs (`core.js`, `stage.js`, `shapes.js`)
on the game's own graphics classes. An effect says what there is to see at a moment; the engine hides it behind walls,
lets it bloom, bends the picture and leaves the HUD alone. While nothing plays it does nothing.

`client/relic/ChargeHorn` is a whole relic and the example to copy from. `EffectGallery` in `src/dev` shows every piece.

## Writing one

```java
final class Gust implements Effect {
	public boolean step(Scene scene, double dt) {   // the design's step(w, dt, I)
		if (scene.t < dt * 1.5) {
			scene.wave(scene.me().floor(), 7, MINT).bend(.08);
			scene.shake(.6);
		}
		return scene.t < 2;                         // false: it is over
	}

	public void draw(Scene scene, Draw d, Post post) {  // the design's draw(w, D, P, X)
		d.dome(scene.me().chest(), 2, MINT.fade(.5), Style.SHIELD, 1, 22, 0, -.5);
		post.tint(.75, 1.12, 1.08, .5);
	}
}
```

- `Effects.start(effect, entityId)` plays it for whoever it belongs to. `Effects.find(Gust.class, entityId)` gives the
  one still playing, to tell it what the server says next. `Effects.stop(effect)` ends it at once.
- `step` moves things on, `draw` only looks. `dt` is at most 1/30 s; a slow picture gets several steps. Things that
  happen at random use `Maths.chance(perSecond, dt)`, or `count` for how many, never once per step.
- When `step` returns false, sparks, waves and the risen relic still burn out by themselves, and the view goes back.
- An exception ends only the effect it came from (it is in the log). All of them end when the player leaves the dungeon,
  the level or the server.
- The server moves, hurts and throws. Port only what is seen: leave out the design's `m.vx`, `m.hp`, `m.stun`, `me.x`.
  `setup`, `auto`, `w.dusk` and `roomLight` are the demo's stage, not the relic; the world has its own light.
- An effect that waits for the server ends when `scene.gone()`. Bodies may vanish: `scene.body(id)` is null then.
- Relics: add a line to `Relics.EFFECTS`. What `act`, `n` and `mobs` of `RelicFx` mean is in `relics.md`. What the relic
  makes of its key is a `Handling`, listed in `Relics.HANDLINGS`: `Handling.once` and `Handling.aimed` do for most.
- `Fading` in `client/relic` is a relic's effect that fades out where it is on `end`: write `begin` and `go` instead of
  `step`, multiply what you draw with `there`.

## Counting

| | Design | Here |
|---|---|---|
| Axes | x east, y up, z south, 1 = a block | the same, but places are the world's: the floor is `scene.me().feet().y`, not 0 |
| Place, direction | `[x, y, z]` | `Vec3`; `add(a, b, k)`, `mix`, `unit`, `across` in `Maths` |
| Look | `me.yaw`, `me.pitch` in radians, 0 = north | `Body.yaw()`, `pitch()`, the same numbers (not the game's degrees) |
| `forward(w)`, `mePos(w)`, `chest(m)` | | `me().look()`, `me().eye()`, `body.chest()`; along the ground: `me().ahead()`, `me().side()` (`D3x`) |
| Time | `w.t` | `scene.t`, seconds since this effect began, on the clock `Hud.now()` |
| Colour | `light('#FFB43C', 3)`, `[r, g, b]` | `Light.of(0xFFB43C, 3)`, `Light.rgb(r, g, b)` |
| Its alpha | `fade(c, a)`, `mulv(c, k)` | `c.fade(a)`, `c.times(k)` |
| `clamp lerp ramp ease out3 hash rnd noise1` | | the same names in `Maths` (`noise`) |
| Matrices | `chain(move, turnY, size)` | `new Matrix4d().translate().rotateY().scale()`, in the same order |

## Draw

| Design | Here |
|---|---|
| `D.glow(p, s, c, core)` | `d.glow(p, s, c, core)` |
| `D.smoke(p, s, c, life, dark, seed)` | `d.smoke(…)` |
| `D.streak(p, d, len, wide, c)` | `d.streak(…)` |
| `D.flat(p, r, c, st, a, b, q, x, y)` | `d.flat(p, r, c, Style, a, b, q[, x, y])` |
| `D.ribbon(pts, wide, c, st, a, b, q, side)` | `d.ribbon(List, u -> wide, u -> c, Style, a, b, q[, side])`; the design's defaults are `Style.ENERGY, 6, 2, 0` |
| the same with `side` along the ground | `d.trail(List, …)`, which lies flat whichever way it turns |
| `D.dome(p, r, c, st, a, b, q, low)` | `d.dome(…)`; defaults `Style.SHIELD, 1, 22, 0, -.5` |
| `D.bolt(a, b, seed, wide, c, twigs, rough)` | `d.bolt(…)`; defaults `3, .16` |
| `D.quad(o, a, b, c, st, …)` | `d.quad(…)` |
| `X.lamp(p, reach, c)` | `d.lamp(p, reach, c)`; the eight strongest of all effects count |
| `D.aura(m, c, power, waver)` | `d.aura(entityId, c, power, waver)` |
| `m.wash = [r, g, b, a]` | `d.wash(entityId, Light.rgb(r, g, b).fade(a))`, every picture while it holds |
| `D.mob(mine)` standing elsewhere | `d.ghost(entityId, feet, state -> …, c, power, waver)`, a shape of light |
| `D.sprite(id, m, lit, wash, gone)` | `d.sprite("mcutil:textures/relic/….png", matrix, lit, wash, gone)`: the relics' icons with their glowing pixels half clear, which is what makes them glow |
| `D.mesh(m, id, faces, lit, wash, gone)` | `d.solid(picture, Shape, matrix, lit, wash, gone)`, pictures up to 64×64 |
| `D.view(x, y, z)`, `D.cam` | `d.view(x, y, z)`, `d.viewSpace()` |
| `D.R`, `D.U`, `D.F` | `d.right()`, `d.up()`, `d.forward()`: the camera's, for boards that face it |
| `D.spot(p)`, `D.post(p)` | `d.spot(p)`: from the middle, y upwards, the screen 1 high; on the HUD `Effects.spot(p, view)` |
| `D.over = true` … `false` | `d.over().ribbon(…)`: before the player's own eyes, above the hand |
| `D.over` to show through walls | `d.through().aura(…)` |

Light in the world fades out within .7 blocks of the camera, so that a spark flying past does not fill the screen; `over()`
and `through()` do not.

`view` hangs on the eyes the effect belongs to. In first person that is the screen; in third person and on other players
the same things float before that player's face, and `over()` lets the world hide them as usual.

### Styles

| `st` | `Style` | a | b | c |
|---|---|---|---|---|
| 0 | `GLOW` | bright middle | | |
| 1 | `ENERGY` | how fine | how fast | seed |
| 2 | `LIGHTNING` | how fine | how wild | seed |
| 3 | `WAVE` | where the ring is, 0–1 | how thick | seed |
| 4 | `CIRCLE` | how much is drawn, 0–1 | turn | 0 clock, 1 and others six points, 2 eight, 3 five |
| 5 | `SHIELD` | strength | tiles | |
| 6 | `SMOKE` | age 0–1 | how dark | seed |
| 7 | `STREAK` | | | |
| 8 | `VORTEX` | strength | | |
| 9 | `CRACK` | how far, 0–1.15 | strength | seed |
| 10 | `SHADOW` | | | |
| 11 | `AURA` | fill | flicker | |
| 12 | `MIST` | | | seed |
| 13 | `SWEEP` | how fine | how faded | seed |
| 14 | `BLACK` | | | |
| 15 | `FRAME` | | | |
| 16 | `INK` | how ragged | how dry | seed |
| 18 | `WATER` | how murky, 1.5 for a bog | how much it glimmers | seed; only lying flat |

## Scene

| Design | Here |
|---|---|
| `burst(w, p, n, { v, up, dir, wide, from, life, size, c, drag, g, kind, dark, to, pull })` | `scene.burst(p, n, Burst.of(c…).speed(v).up().towards(dir, wide).from().life().size().drag().gravity(g).kind().dark().pull(pull, () -> to))` |
| `w.bits.push({ p, v: [0, 0, 0], … })` | `scene.burst(p, 1, ….speed(0)…)` |
| `wave(w, p, r, c, { life, bend, thick, crack, x, y })` | `scene.wave(p, r, c).life().bend().thick().crack().plane(x, y)`; `.facing(d)` for the weapons' `hoop` |
| `w.shake = .5` | `scene.shake(.5)` |
| `w.fov = lerp(w.fov, 98, …)` | `scene.fov = lerp(scene.fov, 98, …)` |
| `me.roll` | `scene.roll` |
| `summon(w, id)` | `scene.call(id, c)` |
| `swing(w, c, wide)` | `scene.swing(c, wide)` |
| `later(w, s, f)` | `scene.later(s, f)` |
| `w.stopBits` | `scene.stopped` |
| `w.eye = { x, y, z, yaw, pitch }`, `w.noHand` | `scene.seeFrom(at, yaw, pitch)`, in every step; the hand is gone meanwhile and the player's own body is there (the design's `D.mob(mine)`) |
| the same while `me` itself is moved | `scene.carry(at, yaw, pitch)`, in every step: only the eyes, the hand stays |
| `m.still` | `scene.hold(entityId)`, in every step |
| a mob the view is inside of | `scene.hide(entityId)`, in every step; only its owner misses it, and its aura is still drawn |
| `m.turn`, `m.tilt`, `m.roll` | `scene.tumble(entityId, turn, tilt, roll)`, in every step; only seen, the mob itself stays as the server has it |
| a mob that lies on a ceiling or a wall | `scene.tumble(body, by, turn, tall)`: moved by `by`, turned round its middle in the axes of the world, and `tall` times as high; also only seen |
| a mob that moves as the effect wants | `scene.pose(entityId, state, limbs)`, in every step: `state` changes the game's render state (its steps, its age, what it does), `limbs` the parts of its model after the game has posed them, by the names in the game's model classes; what it holds and wears goes along |
| `m.dead` | `!body.alive()`: still falling over |
| `I.hit && !me.swing` | `scene.struck()`: true in the one step in which they raise their weapon |
| `w.bits.push({ p, v, … })` with a speed of its own | `scene.burst(p, 1, ….speed(0).drift(v)…)` |
| so many in every sixtieth of a second | `for (int i = Maths.count(perSecond, dt); i > 0; i--)` |

A burst whose sparks fall finds the ground below itself; other rings and circles lie where you put them
(`Ground.below(p)`). `Ground.free(from, way, most)` says how far something may stand off before a wall is in the way,
`Ground.wall(from, way, most)` how far that wall is. With `plane` the cracks of a wave lie on a wall or ceiling too.

## Sound

`client/sound` plays the game's own recordings; the mod brings none. `assets/mcutil/sounds.json` gives those it uses a name
of their own, so that all variants behind a name are alike; the game picks one of them each time.

They are sound effects, not music: no instruments, no chords, no pitches that climb or fall in steps. Ask what the thing is
made of and let that be heard: something that announces it, the blow, and what trickles down afterwards.

- `scene.sound(at, Clip.BRANCH, .5, .7)` plays branches breaking. Volume is 0 to 1, pitch .5 to 2: low makes it big and
  heavy, high small and light. How far it is heard is in `sounds.json`.
- What repeats varies by chance, `Maths.rnd(.92, 1.08)` times the same pitch, and does not come in an even rhythm.
- `.glide(.5, 3)` on what it returns slides to pitch .5 within 3 seconds, `.fade(2)` lets it die away within 2. With `.move`
  and `.loud` in every step it follows what moves, and swells.
- `scene.cue(seconds, () -> scene.sound(…))` plays it later. Not `later`: if the game stands still for a moment, everything
  missed would be heard at once.
- For what grows and breaks off to end at a moment, start `Clip.INHALING / pitch` or `Clip.CHARGING / pitch` seconds before it.
- A sound outlasts its effect. `scene.hush()` breaks all of them off at once, `scene.mute()` lets them die away; `Fading`
  does that on `end`.
- `Sounds.inside` is for the player's own ears, `Sounds.window(side, …)` for a window on the screen.
- The server plays its own sounds, listed in `relics.md`. Add to them, don't play them again. Those that are notes, such as
  the goat horn and the amethyst, `Sounds.instead(…)` leaves out for the moment a message tells of; the mod fills it then.
- `tools/play` starts silent. `do "volume 1"` turns it up, `heard` lists every sound that was played, and
  `MCUTIL_SOUND=file.wav tools/play start` records what comes out of the speakers. Without a server `PluginSounds` plays
  its sounds for every relic, so `RelicFilms`, `SpaceRelicFilms` and `RelicPlays` are heard as in the dungeon;
  `ShopPlays#open` opens the merchant's window.

## Post

Give the design's numbers. The engine softens them as `stage.js` does, and where two effects want the same the stronger
one gets it.

`P.shock.push(…)` → `post.shock(place, radius, strength)` (or `wave.bend`), round the middle of the screen
`post.ripple(radius, strength)` · `P.hole` → `hole(place, radius, k)` ·
`P.scan`, `P.scanC` → `scan(place, radius, c)` · `P.tear`, `P.tearC` → `tear(open, seed, c)` ·
`P.tint` → `tint(r, g, b, k)` · `P.vig` → `vignette(c, k)` · `P.flash` → `flash(c, k)` ·
`P.sword` → `hand(c, k)` · `uShine` → `shine(c, k)` · `P.grey speed rew vein ice chroma slow` → `grey speed rewind veins ice
chroma slow`.

- Shock, hole and scan are places in the world and seen by everybody. All others, and shake, `fov` and `roll`, reach only
  the player whose effect it is.
- Whatever stands much nearer than the hole hides it, so from behind it stays behind the player's back.
- 흔들림 제거 is handled here: no shake, tilt or width. Call `post.rush()` while the player is carried along quickly (the
  design's `w.R.dash`, `w.flying`), and `post.cut(k)` where the design sets `w.cut`; both show only then. Ask
  `Settings.calm()` yourself only if the design does (`w.steady`).
- Another place inside a tear cannot be drawn before the player is there. Call `post.keep()` from before the teleport until
  the tear is open: what is torn is then the picture from before, and behind it lies the world as it is now.

## On the HUD

The design's `ui(w, U)`: implement `Marked` instead of `Effect`. `marks` draws in GUI pixels, only for the effect's owner and
below the chat. `U.cx, U.cy` are `view.width() / 2, view.height() / 2`; `U.text` is centred on its middle, `Pixels.centered`
stands on a line: add 4 to y. Where `ui` returns false there is no crosshair: `Marked.crosshair()`. `U.arc` is `px.arc`, always clockwise from the smaller angle; with a `shine` it glows as in the
design.

For lines as fine as the screen, or marks that stay for long and fill little of it, implement `Placed` and draw canvases of
your own: `BeatingHeart` and `TornMap` do.

## The player's mouse and keys

An effect that needs them implements `Reins`: while `holds()` is true the player's body neither turns, walks, attacks nor uses
anything, the mouse goes to `turn` and the attack key to `attack`. Nothing is switched off for that, so the body has them back
as soon as the effect is gone, however it ended. With `walks()` they can still walk. `BloodBrush` moves its brush with it,
`PuppetString` the puppet, `TumblingWeight` its weight. If a cursor is needed, open a screen that draws nothing, as `TornMap`
does with `MapScreen`: the HUD stays behind it.

## Looking at it

```
tools/play start
tools/play do world 'send Dungeon {"in":true}' 'call io.github.mchdf.mcutil.dev.EffectGallery#lights' 'wait 500' 'shot lights'
tools/play do freeze 'call io.github.mchdf.mcutil.dev.EffectGallery#horn' 'film horn 2.8 20' thaw
tools/play stop
```

`film` moves the clock by the same step for every picture, however slow the machine: picture 32 of 20 a second is the
moment 1.6 s. Entities still move in real time, so a test that needs them somewhere puts them there itself, as
`EffectGallery.horn` does. `RelicPlays` and `RelicFilms` play the plugin's part of whole relics on the same clock. The design
at the same moments: `node shot.js out.png "charge_horn:0.9,1.6,2.15" 640 360 3`.
Look at everything in third person (`view 1`) and with `calm true` as well.

## Inside

`Effects` moves everything on before the camera is placed (`GameRendererMixin`, `CameraMixin`). After the world, `Renderer`
draws solid things into the game's picture and copies the depth. After the hand and before the HUD it draws the light
(`light.fsh`) into a picture of its own, blooms it (`down`, `up`), lays it over the game's picture with the lamps, scans and
the look of the hand (`merge`) and bends and colours the result (`post`). The game's picture goes through the inverse of the
design's tone curve first, so without an effect in it every pixel comes out as it went in.

A shader pack of Iris finishes its picture between these two moments and knows none of our pipelines before it has
(`ShaderPack`). While one is in use the solid things are therefore drawn together with the light, against the copied depth.
Anything new that is drawn with a pipeline of its own while the world is drawn needs such a way too, or it is missing or in
shreds. Nor can the depth it leaves behind be taken at its word: many packs draw every picture a little aside, by less than a
pixel, to smooth its edges over several of them, and then a wall is now before and now behind what was meant to lie just on it
(`Renderer.loosen`). To try it, put Iris and its Sodium into `run/mods` and a pack into `run/shaderpacks`, one that does so, such
as MakeUp Ultra Fast; `key k` switches it on and off.

`Stage` is the other thing that is drawn into the world: lines let into the blocks of a room, and what lies beyond walls that
have broken open (`entrances.md`). It needs no light of its own, so it takes part in the game's own pass
(`LevelRendererMixin`): holes with all that is in them before the blocks, lines after them. Under a shader pack it is drawn
over the finished picture instead, against the copied depth (`Stage.late`). What does not move is put down once and kept
(`inkAnew`, `holesAnew`); it is made on the processor, and a room has some two thousand sides.

`Realm` is a whole other place that is to be seen where a room is (`Effects.realm`), for as long as the effect goes on that it
belongs to; there is one at most, and 공허의 여왕 has it (`queen.md`). It is painted into a picture of its own before the game
draws anything, and that is laid under the world with its depth: whoever stands in the room stands before it or behind its
pillars, and the walls of the room, a hair's breadth behind it, are hidden by it. Its light joins that of the effects at the end,
so that both bloom together, and then the realm puts the picture together itself in place of `merge`. In the light of such a
place nobody is lit by the lamps of the world, nor do the edges of the picture grow dark with it (`Realm.shines`). Under a
shader pack nothing of it is laid under the world, only over the finished picture, wherever nothing stands before it.

`Uniforms` and `include/frame.glsl` list the same fields in the same order; change both. No texture is read while it is drawn
into, and depths are compared in the shader, with the projection's own numbers, so that both Vulkan and OpenGL can do it.
