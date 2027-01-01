# Boss entrances

How the fourteen bosses of the dungeon make their appearance. The room turns into a place that suits the boss, and the
boss walks in, rises out of the ground or is simply there all at once, always towards the doorway the party came in
through and facing it. Nobody's camera or legs are held meanwhile, and the scene plays every time, on the spot, with the
boss's own model. What the room has turned into stays until the fight is over; then it turns back.

`client/entrance` holds it: `Entrance` is one boss's scene, `Entrances` knows all of them by the plugin's boss id.

For 공허의 여왕 the scene is only the beginning: `VoidQueen` goes on as her fight, and [queen.md](queen.md) has all of that.

## What the plugin does

Everything here is shown by the mod alone. The plugin decides which way, how long, and that the boss cannot be hurt.

- It sends `Wire.Entrance` as a state message to every viewer with the mod when the fight begins, again to whoever comes
  in later (with `age` counted on), and with `id` null when the fight is over, whichever way.
  `age` must not count as news: leave it out of the state's key, as `ModBoss.withoutTime` does for the 그로기.
- `awakened`: whether it is the stronger form. The scene has to know at once, and the boss itself may come after the message.
- `bodies`: entity ids, first the boss, then whoever rides on it. `x y z`: the spot where it stands, its feet.
- `towardX towardZ`: one step in the direction of the doorway the first of the party came in through, (0, 1) for south.
  The boss is turned that way for everybody, players without the mod too: they see it stand there and face them.
- `seconds`: how long the boss stays in `INTRO`, in which it cannot be hurt. The scenes are written for the lengths
  below; with another number they run faster or slower, so nothing breaks if the two are not the same.
- `roomX roomY roomZ size height`: lowest corner and measures of the room's box, walls, floor and ceiling included.
- During `INTRO` the body stands still, without AI, and should not be solid: its picture is somewhere else.
- It waits that long only if somebody there has a mod that knows entrances; a mod that does not is treated as none.
- Whoever is brought in after the others comes in by the same doorway.
- The title and the sound of a wither are for players without the mod only. The mod brings up the boss's bar 1.1 s before
  the end of the scene by itself, the queen's 3.6 s before.

| Boss | id | Seconds | It comes |
|---|---|---|---|
| 늪의 사수 | `bog_archer` | 6.8 | under the water of a bog, only the top of its head to be seen; it rises and shoots into the ceiling |
| 모래 무덤 왕 | `sand_king` | 7.3 | out of the ground in a coffin; the lid falls, the king walks out |
| 끈적 군주 | `slime_lord` | 6.5 | in dozens of small blobs that melt into one, and then falls flat from the ceiling; the magma cube likewise |
| 회오리 술사 | `gale_caster` | 6.5 | out of a whirlwind that has torn blocks out of the walls; it leaps and lands in a blast of wind |
| 늪지 마녀 | `swamp_witch` | 7.2 | out of the smoke of a cauldron that has boiled over |
| 서리 사냥꾼 | `frost_hunter` | 7.3 | frozen in a block of ice that a blizzard leaves behind; it bursts, the hunter walks out and looses one arrow |
| 약탈단 두목 | `raid_chief` | 7.1 | rams the palisade three times, breaks through it, brakes and roars; its rider shoots into the roof |
| 송곳니 대사제 | `fang_priest` | 7.2 | out of a pair of jaws in a chapel that turns out to be a mouth, gliding, and lets fangs snap shut around it |
| 성채 투사 | `bastion_champion` | 6.9 | onto a gallery high up, beats its shield, leaps down with its axe above its head and cracks the floor |
| 화염 감시자 | `flame_watcher` | 6.8 | put together out of its rods, which shoot out of the corners one by one; its eyes open, everything stops, and the flames burst |
| 검은 성의 기사 | `black_knight` | 7.4 | through a gate that opens in the far wall, dragging its sword; where it plants it, walls and ceiling break, and the ruins of a giant castle stand around |
| 창백한 고목 | `pale_tree` | 6.8 | nearer each time the lights go out, and each time more of the walls has turned to dust: behind them is a forest without end |
| 심연의 파수꾼 | `deep_warden` | 8.0 | digs itself out of the floor to the beat of a heart that pushes the walls apart, takes two steps and roars them away: the room lay between the ribs of something enormous, in a city in the deep |
| 공허의 여왕 | `void_queen` | 19 | the room opens like a puzzle box into the void; the black sun there turns out to be an eye, which comes down, puts on the pieces of the room as its dress, and bows |

Without the message a boss stands there from the start, as before.

## Writing one

A scene is a class with four parts, told by `t`, the seconds since it began. `SandKing` is the example to copy from.

```java
final class SandKing extends Entrance {
	SandKing() { super(7.3, 2.5); }              // until the boss stands ready; until its light has burned out after that

	void terrain() { terrain.turn(into, when); } // which block turns into what, and after how many seconds
	void play(Scene s, double dt) { … }          // where the boss is, how it moves, sounds and sparks: in every step
	public void draw(Scene s, Draw d, Post p) { … } // its light
	void build(Things things, double t, double there) { … } // what is built up in the room, in every picture
}
```

- **Places** are counted from the boss's spot as seen from the doorway: x to the right, y up, z towards the doorway.
  `place.back` (less than 0) `front left rightWall top` are the inner sides of the walls and the ceiling.
  `place.at` makes a place in the world out of them, `place.way` a direction, `place.frame` a matrix to put blocks at.
  The doorway may be on any side and the spot need not be the middle of the room: never write a number for a wall.
- **Terrain** only turns whole solid blocks into whole solid blocks without light, that are neither slippery, slow nor
  bouncy (no ice, slime, honey, soul sand, mud, magma): the server knows nothing of it, and nobody may stumble. Another
  block throws at once. Lamps stay. No red and no lime on the floor: in those colours the plugin marks danger and safety.
  Nor may the floor out in the room be made of what the fight itself lays there to hurt (`puddle` and `tempBlock` in the
  plugin's `Boss…`): sand for the king, black powder for the knight, pale moss for the tree, sculk for the warden, moss for
  the archer, slime for the witch, blue ice for the hunter, orange glass and gilded blackstone for the champion. Along the
  walls it may.
- **Things** cannot be touched either. What stays during the fight stands along the walls, in the corners or hangs from
  the ceiling. Whatever is in the way of the players has to be gone when the boss stands ready. `there` goes from 1 to 0
  when the room turns back: multiply sizes and heights with it.
- **The boss**: call `stand` in every step (`y` below 0 is under the floor) and `move` for its steps and limbs, or `gone`
  while it is not to be seen. At `length` it stands at 0, 0, 0 with no turn, in a pose that goes over into the game's own.
  Limbs go by the names in the game's models (`HuskModel` and so on); `limbs.to(name, x, y, z, k)` with `k` from 0 to 1
  goes over from the game's pose to that one. `bend` bows somebody with legs from the hips, and `stand` can lean the boss
  about its feet, riders and all. The bodies that ride on it are `others()`: they follow it and take limbs of their own.
- **Light**: rooms are dim. `shine` lights the boss from the front, so that it can be seen; do not darken the room with
  `post.tint` below about .75 or `post.vignette` above .35 for long. Smoke adds light: .12 to .17 for bright dust with
  `.dark(.8)`, or it burns out to white. Waves on the floor: `EYES.times(.16)` and thereabouts.
- **Shaking** is slight: .1 to .2 for steps, .9 for the strike at the end. With `흔들림 제거` the engine leaves it out.
- **Sound** is made of the game's own sounds and is only ever a noise: nothing that has a pitch one could hum, no
  scales, no chords. `Clip` has the names.
- It ends in a gesture of its own (a slam, a strike, a scream) about half a second before `length`.

## Lines in floor, walls and ceiling

From the bosses of the middle zone on, a light runs through the room and leaves lines behind: splendid ones on the floor, a
few on the walls and the ceiling. A scene makes them in `terrain()`:

```java
inlay = new Inlay("gale_caster", terrain, BURST - .05, 11, 0, 0); // when it sets out, how many blocks a second, from where
```

What they look like is the boss's own `shaders/fx/ink_<boss>.fsh`: `Ink inlay(vec2 p, int side)` says for every place, in
pixels as large as those of the blocks, which metal is let in there and what shines by itself. `include/inlay.glsl` has
everything for it: `inset` for a line in its groove, `lay`, `shine`, shapes (`ring`, `star`, `ngon`, `box`, `seg`), `fold`
for whatever repeats round the middle, `runes`, `edge` and `corner` for borders along the walls. With `RAGGED(p, side)`
defined before the include the light does not come on in a round front but as raggedly as that says, like brew running over a
floor. A new boss's name goes into `Pipelines.INKED`.

- The light starts where and when the scene has a reason for it: the burst of the whirlwind carves the rose into the floor,
  the fires of the castle come out of the gate together with it. `runs` lets it go by fits and starts, as with the beats of
  the warden's heart.
- `cues` hands eight numbers to the shaders in every picture. The last two mean the same everywhere: a wave of light that
  runs through the lines, how far it has come and how strong it is. Use it for the strike at the end.
- Lines stay for the whole fight and must not outshine it: no red and no lime on the floor here either, and after the
  scene nothing on the floor glows much more than .3 over a large area. What the fight lays on the floor covers them by
  itself, because lines lie only on what the scene has made of the room.

## Walls that come apart

In the deepest zone a room does not end at its walls: at the moment that suits the boss they come apart and show a space that
has been hidden behind them. `BlackKnight` is the example.

```java
breach = new Breach("black_knight", LOOK, terrain, place);
breach.cut(3.3, this::stays, piece -> STRIKE + …); // slabs so many blocks wide; what never goes; when each one goes
breach.flight(BlackKnight::fall);                  // where a slab is so many seconds after it broke loose
breach.scenery(this::castle);                      // what is built out there, once, away from the game's own thread
```

- The world's blocks stay, unseen. Nobody can walk out, the room's light does not change, and there is nothing to put
  back. So the lowest row always stays, and the frames of the doorways; let a jagged rest of one to three blocks stand, or
  people run against nothing. Close to a hole there is a faint glimmer in the air (`pane` in `inlay.glsl`).
- `Stage` paints what lies beyond before the game draws its blocks and then lays a lid without colour over the hole, so
  that everything in the room stands before it. Whoever is outside sees the room whole.
- A slab may come loose long before it goes: set its `until`, and it keeps the light and the lines of the room till then. The
  warden's are pushed apart with every beat, and the roar takes them. With `quiet` no light shows in the cracks around it
  before it goes: what the pale tree's room loses in the dark nobody is to see coming.
- `Voxels` is a grid of blocks that are nowhere in the world: `box`, `limb`, `set`, `shine`, `dye`. `Scenery.add` puts it
  anywhere, in any size; `lamp` lights it up once and for all. Far things are built in blocks two or three metres large.
  What shows its back to the whole room is left out by itself; some 35,000 sides that are left are fine.
- `far` draws what moves out there, with `stage.blocks`, anew in every picture: a few thousand sides at most.
- `include/beyond_<boss>.glsl` has the sky (`sky`) and the mist (`air`) of that space, and with `#define LIVING` light that
  runs over what is built there (`living`). The names go into `Pipelines.OPENED`.
- A room that was lit by its ceiling keeps that light. Make the space brighter than seems right: it is behind a HUD and a
  bar, and things in it should stand dark against a lighter sky.
- When the room turns back the slabs fly home by themselves.
- With a shader pack all this is drawn over its finished picture (`Stage.late`).

## Looking at it

```
tools/play start
tools/play do world
tools/play do < tools/boss-room
tools/boss-film sand_king                        # from the doorway, build/dev/films/sand_king-door.mp4
tools/boss-film sand_king side --rate 6 --sheet  # a sheet of pictures, one every half second
tools/boss-film pale_tree round                  # all round in the finished room, and up
tools/play stop
```

Look at it from the doorway, from the side and from near by, with `calm true`, and with `--over`, which lets the room turn
back at the end.
