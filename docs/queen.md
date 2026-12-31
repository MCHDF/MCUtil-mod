# 공허의 여왕

The one boss whose whole fight belongs to the mod: the room opens into the void, the black sun over it is an eye, and the eye
comes down and puts on the pieces of the room as her dress. At a fifth of her health she awakens, and the void turns white.

The plugin has the rules: who meets her, her health, what she does next, who is hit. The mod has everything one sees and
hears. What both have to agree on to the hundredth of a second, so that nobody is hurt by what they could not see, is one
file that is the same in both repositories: `net/QueenActs`. It says how long each act takes, and where and when it hurts.

## The fight

Her entrance is the first four acts, 19 seconds; after it one act follows the other without a pause.

| Act | Seconds | What she does | What helps | Damage |
|---|---|---|---|---|
| `OPEN` | 6.2 | the room opens like a puzzle box | | |
| `WAKE` | 3.8 | the black sun opens its eye | | |
| `DRESS` | 6.6 | it comes down and puts on the pieces of the room | | |
| `GREET` | 2.4 | she bows | | |
| `BELLS` | 9.2 | twelve crystals fall where the hours of a clock are, the last where somebody stands | leave the circle; strike a crystal that sticks in the floor, and it flies back to her | .86 |
| `RING` | 5.0 | two rings of light run outwards over the floor | jump | 1 |
| `FOLD` | 5.6 | a box folds up round somebody and crushes them | strike the wall with the crack, or let somebody do it from outside | 1.57 |
| `GAZE` | 7.4 | the light of her eye goes round once | stand behind a pillar | 1.43 |
| `HEART` | 9.0 | her dress is broken, her heart lies bare | strike it | |
| `AWAKEN` | 8.2 | total eclipse; the white void comes out of her eye | | |
| `STAR` | 9.6 | light joins the twelve crystals to a star, three times another one | stand between the lines; strike the crystals afterwards | 1.14 |
| `PETALS` | 8.8 | petals pour out of her and run outwards in turning arms | walk between the arms; strike the teal ones back | .57 |
| `RAIN` | 8.8 | the stars of the sky come down | leave the circles; strike the crystals among them | 1 |
| `HORIZON` | 10.6 | she becomes a black hole and draws everybody to her, then bursts | stand in the teal circle close to her; her heart is open afterwards | 2.14 |
| `HANDS` | 9.2 | three hands of light go round the floor, and three crystals fall | jump over the hands; strike the crystals | 1 |
| `SLEEP` | 5.2 | the eye closes and the colours go back into it | | |

Damage is a factor of her attack. Teal is what is safe or on the players' side, also in the white void.

- **What comes next.** From `BELLS`, `RING`, with 75 % of her health or less also `FOLD`, with 50 % or less also `GAZE`, always
  the next one after the last. When the third crystal has flown back to her, `HEART` comes after the act that is going on, and
  with it the count begins anew. With 25 % or less the bells come together with two rings.
- **At 20 %** nothing can take more from her. `AWAKEN` follows as soon as the act is over that is going on; if that is
  `HEART`, at once. After it `STAR`, `PETALS`, `RAIN`, `HORIZON`, `HANDS` and again from the beginning, until she is dead.
- **What hurts her.** Only what the table says; she cannot be struck otherwise. A crystal takes 2 % of her health, awake
  1.2 %; a petal 1.1 %; the heart twice what weapons do, so that one `HEART` takes a fifth to a quarter and one `HORIZON` about
  5 %. What still flies towards her when `AWAKEN` or `SLEEP` begins is lost.
- **She always awakens**, whatever the run, and does not heal then.

## What the plugin does

Everybody who can see the fight needs a mod that can draw it. So she comes only if every one of them has said so
(`Wire.Hello.draws` has `void_queen`), and somebody without it cannot be let into her room.

### Messages

All places are the world's. `QueenActs.Room` makes them into those of the room and back; her body is not where she is drawn.

1. `Entrance`, as every boss (docs/entrances.md): `id` `void_queen`, `awakened` true, `bodies` her one body, 19 `seconds`.
2. `Boss`, as every boss, for her bar: `state` `INTRO` and so on; `bounds` .75 .5 .25 .2; the phase after the last bound is the
   awakened one and begins 1.37 s into `AWAKEN`. `stagger` is how many of the three crystals have flown back, 0 to 1. While
   her heart is open `stunned` is the seconds that are left of it.
3. `BossAct`, a state, when an act begins after the entrance: `act` is its name, `count` one more than before. `n` has one number
   in `BELLS`, 1 if rings come with them, and none elsewhere. `age` must not count as news. Send it again with the same
   `count` when the plugin's clock of the act has gone wrong by more than .05 s against what it said, as after a hitch; if the
   next act begins at the same time, before that one, because what is still in the air goes by it.
4. `BossFx`, for what only the plugin knows:

| `act` | `n` | `who` | When |
|---|---|---|---|
| `drop` | hour (0 to 11), x, z, seconds it falls, seconds it stays | -1 | a crystal of her crown sets out, in whatever act |
| `back` | hour | who struck it | a crystal that stuck in the floor flies back to her |
| `star` | slot, x, z | -1 | an `aimed` star of `RAIN` sets out |
| `petal` | id, 1 if it was struck back, 0 if it hit somebody | who | a petal does not fly on |
| `box` | x, z of its middle | whom it is meant for | at `BOX_AT` in `FOLD` |
| `open` | x, z, 1 if it crushed somebody | who struck it, -1 if nobody did | the box is no longer there |
| `heart` | x, y, z where | who struck it | a blow on the open heart |
| `clock` | | -1 | twice a second; `age` is how long the act has been going on |

   Everything else in an act happens by itself, on both sides at the same moment. A crystal that is not in her crown when it
   should fall does not fall, and no `drop` is sent. To the rim in `STAR` go those that are in her crown .1 s after it has begun.

   `clock` is there because any message may come later than the others, and if that is the one with which an act begins, all of
   the act would be seen too late. None can come too early, so the mod sets the clock of the act forward by it, but never back.
5. When she is dead `BossAct` `SLEEP`, and 5.2 s later, or at once if the fight ends otherwise, `Boss`, `Entrance` and `BossAct`
   with `id` null. Then the mod closes the room again. Whoever leaves the dungeon hears only that (`Dungeon` with `in` false), and
   for them all of it is gone at once.

Whoever comes in later, or has just got the mod's greeting through, is sent all the states with their age, and every `BossFx`
that still goes on with its `age`:

- `drop` until the crystal is struck back or in her crown again, and `back` until it is there again;
- `star` until 1.25 s after it has landed, and `petal` as long as it would have been in the air;
- `box` and `open` until 1.7 s after the box has opened, because its pieces still fly, and `heart` for .3 s.

The mod cannot know which crystals were not in her crown when `STAR` began, so whatever befell one of those goes on until the
others leave the rim.

### Time and blows

- Acts go by the clock, not by ticks, or they would run apart when the server is slow. A step takes in at most a quarter of a
  second.
- What hurts is looked at in every tick, and for all of the time since the last look: a ring runs .36 blocks in a tick, and a
  hand .3 at its end. Somebody whom one act has hit is not hit again by the same ring, line, star or hand.
- A player sees an act later than the plugin begins it, by the way there, and is seen later by the way back. So every one is
  judged by the act's `age` less their ping, at most .3 s.
- When the server has stood still for longer than a step, the mods have shown already what the plugin then goes on with, and show
  it once more. Nobody is hurt by that, nor by the half second after it: they have got out of its way before.
- The entrance and `AWAKEN` hurt nobody, and nothing hurts her then.

### Her body, and what can be struck

- Her body is one mob without a shape: invisible, silent, without AI and gravity, and nobody runs into it. It is where her heart
  is while that is open, so that every weapon finds it, and out of reach at all other times.
- A swing counts with any weapon of the dungeon in the main hand, and meets one thing: the crack in the box, or else the nearest
  petal, or else the nearest crystal; inside the box nothing but the crack.
- A crystal that sticks in the floor: by somebody nearer than 3.3 blocks along the ground, whose eyes are
  within 3.9 blocks of a point 1.3 above its foot and look there to about 55° either way (cosine above .55). Arrows and all
  that flies have to find it too.
- A petal: `calm` ones, .7 s after they were born; nearer than 3.7 along the ground, 4.2 from the eyes, cosine above .2.
- The crack in the box: from inside any swing while `boxCrack` is above .2 that looks towards her (the room's z of the look less
  than -.6); from outside a swing as at a crystal that stands there, 1.75 before the middle of the box.

### Blocks

- The pillars are columns of barriers where `PILLARS` says, 7 high, from `PILLARS_FROM` on, unless somebody stands there:
  they are pushed aside first. They go with the fight.
- The box is a cage of barriers round the 3 by 3 blocks it closes in on, 4 high, each wall from when it has folded up .4 of its way
  (`boxWall`) until the box opens.
- Nothing is to be seen of either, nor of the room's own walls: the mod covers them.

### What the mod does by itself

It draws players to the middle in `HORIZON` and keeps them out of her dress, because only there does that go smoothly. The
plugin throws those who are outside when it bursts away from the middle, by .5 along the floor and .3 upwards.

It also lets one swing follow another. The game knows nothing of crystals and petals, takes every swing at them for a miss, and
would let none follow for half a second.

## How the mod shows her

`client/entrance/VoidQueen` is where the game and the fight meet: it passes on what the plugin says, moves everything on, and
lets the pictures, sounds and sparks of it out into the world. The rest is in `client/queen`, in three parts that know as little
of each other as they can.

### What happens: `Fight`

`Fight` is the fight as it stands at this moment, and knows nothing of the game: it can be played, asked and compared with the
design without either. It counts in blocks of the room, as `QueenActs` does: x to the right as seen from the doorway, 0 to 19,
y up from the floor, z towards the doorway.

- What the plugin says goes in with `hear` and is dealt with in the next `step`; `VoidQueen` sees to it that this begins at the
  moment at which the message came. A step may be as long as it wants to be: it is cut into pieces of a sixtieth of a second, or
  whatever falls and settles would depend on how fast the computer is.
- Everything that follows from the seconds of an act alone is worked out from them, in `Acts`, `AwakeActs` and `Opening`. Whoever
  comes in later is told the act and its age, and sees the same as the others; what must have happened before is played unseen.
- What has a life of its own has a class: `Crystals`, `Wreck` for what breaks, `Storm` for the petals and stars in the air,
  `Parting` for how she goes if the fight ends in the middle of an act.
- They write down what is to be seen: `Queen` everything about her that can move, `Space` how far the room has turned to glass and
  come apart, `Floor` what light draws on the floor, `Awake` how far the white void has come.
- `Around` is the way out: sparks, waves, shaking, and a `Cue` for each sound that does not follow from the clock.

### What one sees: `Painter`

It paints the void into a picture of its own, which then takes the place of the room (`Realm` in `effects.md`). So the room's own
blocks are still there, only not to be seen, and nobody has to put anything back.

- **Colours.** Everything in the void is a place on one ramp of ten colours, `Void`: those of the Warden's face on its health bar.
  The last pass (`compose.fsh`, `merge.fsh`) puts another ramp in its place when she awakens, and by that alone black becomes
  white and light becomes ink. Who stands in the room is not part of that picture, so players and what they hold keep their
  own colours. The teal that means safe keeps its colour too: it is written as pure red, `Void.calm` or `calmed` in the
  shaders, and the last pass knows it by that. Nothing else in the void may be red.
- **Glass.** The room (`Shell`) and she (`Body`, put together with `Glass`, `Strip`, `Blades` from what `Shape` says) are flat
  pieces that take their faces from two sheets of engravings, lines of light in dark glass (`Engraving`, `void_engraving.glsl`).
  The sheets are drawn anew some 26 and 11 times a second, because the light in the lines runs. The room's pieces never change;
  the shader moves them. Hers are built anew for every picture.
- **Sky.** Its night, six faces of a cube, is painted once (`vault.fsh`), piece by piece while the room is still closed; stars,
  the black sun and everything that moves come on top in every picture (`void_sky.glsl`). The white void has a sky of its own that
  moves all over: as much of it as can be seen is painted anew for every picture, in its own texels (`awake_vault.fsh`), and only
  looked up after that (`awake_sky.fsh`). It has a floor of its own too (`awake_floor.fsh`), and her wave brings both.
- **Light.** `Pen` draws it, with the helpers and the numbers of the design's looks; `Lights`, `SpaceLights`, `AwakeLights` and
  `PetalLights` say what there is. In the white void light would not be seen, so there it is drawn as ink.
- **Order.** Everything in the void is drawn in texels as large as those of blocks, and in the order in which one looks through
  it: there is no sorting. If something has to come before or behind something else, it needs a batch of its own in `Pen`.
- **흔들림 제거** (`Fight.calm`) takes the shaking, the tilting and most of the pull; light and colours stay.

A graphics card that cannot do one of her programs says so when the game loads (`Painter.works`). Then the mod does not tell the
plugin that it can draw her, and she does not come.

### What one hears: `QueenSounds`

It goes by the fight's clock and its `Cue`s, and plays the game's own recordings, only ever as noises. `Hall` holds all that
sounds, so that everything can break off at once: before the white void breaks out, and when the black hole has swallowed all.

### Changing something

- When and where something hurts is in `QueenActs`, and in both repositories.
- Shaders share `include/queen.glsl` with `Block`: the same fields in the same order.
- Nobody is to be hurt by what they could not see, so look at a change with `calm true`, in third person, and in the white void.

## Looking at her

```
tools/play start
tools/play do world
tools/play do < tools/boss-room
tools/boss-film void_queen --after 97             # the whole fight from the doorway, with the plugin's part played by QueenFilms
tools/boss-film void_queen --age 26 --after 11    # four seconds out of the middle, as somebody who comes in then sees them
tools/boss-film void_queen --after 3 --over       # and how the room closes again
tools/play stop
```
