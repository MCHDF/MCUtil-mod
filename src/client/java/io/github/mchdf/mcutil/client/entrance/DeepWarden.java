package io.github.mchdf.mcutil.client.entrance;

import static io.github.mchdf.mcutil.client.fx.Maths.clamp;
import static io.github.mchdf.mcutil.client.fx.Maths.ease;
import static io.github.mchdf.mcutil.client.fx.Maths.hash;
import static io.github.mchdf.mcutil.client.fx.Maths.lerp;
import static io.github.mchdf.mcutil.client.fx.Maths.noise;
import static io.github.mchdf.mcutil.client.fx.Maths.ramp;
import static io.github.mchdf.mcutil.client.fx.Maths.rnd;

import io.github.mchdf.mcutil.client.fx.Body;
import io.github.mchdf.mcutil.client.fx.Burst;
import io.github.mchdf.mcutil.client.fx.Draw;
import io.github.mchdf.mcutil.client.fx.Light;
import io.github.mchdf.mcutil.client.fx.Maths;
import io.github.mchdf.mcutil.client.fx.Post;
import io.github.mchdf.mcutil.client.fx.Scene;
import io.github.mchdf.mcutil.client.fx.Scenery;
import io.github.mchdf.mcutil.client.fx.Stage;
import io.github.mchdf.mcutil.client.fx.Style;
import io.github.mchdf.mcutil.client.sound.Clip;
import net.minecraft.client.renderer.entity.state.WardenRenderState;
import net.minecraft.world.entity.AnimationState;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.SculkSensorPhase;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4d;
import org.jspecify.annotations.Nullable;

/**
 * 심연의 파수꾼: a heart beats under the floor. With every beat sculk creeps further up the walls and light runs through the
 * cracks of the floor, until the ground breaks open and the warden digs itself out, takes two steps and roars. How it climbs
 * out and roars is the game's own animation, only quicker.
 *
 * <p>The heart is too large for this room: with every beat walls and ceiling are pushed a little further apart, all together.
 * Before the roar they are drawn back in, as with a breath, and then it tears them away, and the {@link DeepCity} lies there.
 */
final class DeepWarden extends Entrance {
	private static final BlockState SCULK = Blocks.SCULK.defaultBlockState();
	private static final BlockState TILES = Blocks.DEEPSLATE_TILES.defaultBlockState();
	private static final BlockState WORN = Blocks.CRACKED_DEEPSLATE_TILES.defaultBlockState();
	private static final BlockState BRICKS = Blocks.DEEPSLATE_BRICKS.defaultBlockState();
	private static final BlockState SMOOTH = Blocks.POLISHED_DEEPSLATE.defaultBlockState();
	private static final BlockState CARVED = Blocks.CHISELED_DEEPSLATE.defaultBlockState();
	private static final BlockState ROUGH = Blocks.COBBLED_DEEPSLATE.defaultBlockState();
	private static final BlockState FRAME = Blocks.REINFORCED_DEEPSLATE.defaultBlockState();
	private static final BlockState FEELER = Blocks.SCULK_SENSOR.defaultBlockState();
	private static final BlockState FEELING = FEELER.setValue(BlockStateProperties.SCULK_SENSOR_PHASE, SculkSensorPhase.ACTIVE);
	private static final Light SOUL = Light.of(0x29DFEB, 2.6);
	private static final Light PALE = Light.of(0xB4FFF8, 3.4);
	private static final Light DUST = Light.of(0x4C6470, .12);
	private static final Light NIGHT = Light.rgb(.001, .006, .009);

	/** When the heart beats, quicker and quicker, and how far from the hole the sculk has come with each beat. */
	private static final double[] BEATS = {.25, .85, 1.35, 1.85, 2.4, 2.95, 3.5, 4.05, 4.6, 5.1, 5.6, 6.1};
	private static final double[] REACH = {0, 5, 10, 16, 24};
	private static final double BREAK = 1.35;
	/** How much quicker than the game it digs itself out, which takes 6.68 s there, and roars, which takes 4.2 s. */
	private static final double DIGGING = 1.85;
	private static final double ROARING = 1.85;
	private static final double WALK = 4.75;
	private static final double HALT = 5.85;
	private static final double ROAR = 5.7;
	/** The moment in that at which it throws itself forward. */
	private static final double OUT = ROAR + 1.5 / ROARING;
	private static final double STRIDE = 1.7;
	private static final int CLODS = 16;

	/** How far the light has run through the lines after each beat from {@link #BREAK} on, in blocks. */
	private static final double[] RUN = {5, 11, 17, 24, 36};
	/** The first beat that loosens a slab. */
	private static final int LOOSE = 5;
	/** What the beats push the walls away from. */
	private static final Vec3 HEART = new Vec3(0, 2.2, -.5);
	private static final Vec3 MOUTH = new Vec3(0, 2.4, 1);
	/** How fast the roar goes through the room, in blocks a second: slow enough to see it. */
	private static final double SOUND = 26;
	/** So many seconds later nothing is left of what it has torn away. */
	private static final double GONE = 3.1;
	/** How fast its echo goes through the city. */
	private static final double ECHO = 36;
	/** From one beat to the next once the fight has begun, in seconds. */
	private static final double REST = 2.8;

	private int steps;
	private DeepCity.@Nullable Life life;

	DeepWarden() {
		super(8.0, 2.2);
	}

	/** Where it comes out, so many blocks behind its place. */
	private double hole() {
		return Math.max(-2 * STRIDE, place.back + 2.6);
	}

	@Override
	void terrain() {
		terrain.turn(cell -> {
			if (cell.floor()) {
				double edge = Math.min(Math.min(cell.x() - place.left, place.rightWall - cell.x()), Math.min(cell.z() - place.back, place.front - cell.z()));
				// Out in the room sculk is what gives the players away, so there is none of it there now.
				return edge + noise(cell.x() * .7 + cell.z() * .9 + 50) * 1.2 < 1.7 ? SCULK : cell.from(0, hole()) < 1.9 ? ROUGH : cell.n() < .16 ? WORN : cell.n() < .3 ? SMOOTH : TILES;
			}
			if (cell.ceiling()) {
				return noise(cell.x() * .4 + 10) + noise(cell.z() * .4 + 80) > 1.05 ? SCULK : TILES;
			}
			double along = cell.z() < place.back || cell.z() > place.front ? cell.x() : cell.z() + 40;
			double grown = noise(along * .55 + 7) * 6.2 + cell.n() * 1.6;
			return cell.row() < grown ? SCULK : Math.floorMod((int) Math.round(along), 5) == 0 ? CARVED : cell.n() < .3 ? BRICKS : TILES;
		}, cell -> {
			double far = cell.from(0, hole()) * .8 + (cell.wall() ? cell.row() * .9 : cell.ceiling() ? 5 : 0);
			int i = 1;
			while (i < REACH.length - 1 && far > REACH[i]) {
				i++;
			}
			return BEATS[i - 1] + .30 * clamp((far - REACH[i - 1]) / (REACH[i] - REACH[i - 1])) + cell.other(1) * .12;
		});
		// Where the ground breaks open light wells out and runs into the lines, one surge with every beat.
		inlay = new Inlay("deep_warden", terrain, BREAK, 9, 0, hole()).runs(DeepWarden::run);
		breach = new Breach("deep_warden", DeepCity.LOOK, terrain, place);
		breach.cut(3.1, this::stays, this::loosens);
		breach.pieces.forEach(piece -> piece.until = blown(piece.middle));
		breach.flight(this::fly);
		breach.scenery((Scenery all) -> DeepCity.build(all, place));
	}

	private static double run(double t) {
		double far = 0;
		for (int i = 0; i < RUN.length; i++) {
			far += (RUN[i] - (i == 0 ? 0 : RUN[i - 1])) * Maths.out3(ramp(t, BEATS[i + 2], BEATS[i + 2] + .5));
		}
		return far;
	}

	/** Of the box that this room was only the corners are left, and a broken rim. */
	private boolean stays(Face face) {
		if (!face.wall()) {
			return false;
		}
		boolean across = face.side() == Face.LEFT || face.side() == Face.RIGHT;
		double corner = across ? Math.min(face.u() - place.back, place.front - face.u()) : Math.min(face.u() - place.left, place.rightWall - face.u());
		double seed = face.side() * 17.3;
		return face.v() < Math.max(1 + .82 * noise(face.u() * .7 + seed), 4.6 - corner * 1.7 + hash(face.u() * 3.1 + seed));
	}

	/** The cracks run out from the hole, further with every beat. */
	private double loosens(Breach.Piece piece) {
		double far = piece.middle.distanceTo(new Vec3(0, 0, hole()));
		return BEATS[LOOSE + (far < 8.5 ? 0 : far < 11.5 ? 1 : far < 15 ? 2 : 3)];
	}

	/** When the roar gets there. */
	private static double blown(Vec3 there) {
		return OUT + there.distanceTo(MOUTH) / SOUND;
	}

	/** How far something that has come loose at {@code when} has been pushed away by the beats since, as part of its way from the heart. */
	private static double swell(double t, double when) {
		double k = 0;
		for (int i = LOOSE; i < BEATS.length; i++) {
			double u = t - BEATS[i];
			if (BEATS[i] >= when - 1e-6 && u > 0) {
				// It jerks too far and settles back.
				k += (.016 + .0035 * (i - LOOSE)) * (ease(ramp(u, 0, .07)) + .9 * ramp(u, 0, .05) * Math.exp(-u * 9));
			}
		}
		// The breath before the roar.
		return k * (1 - .62 * ease(ramp(t, BEATS[BEATS.length - 1] + .12, OUT)));
	}

	private void fly(Breach.Piece piece, double u, Breach.Pose pose) {
		double now = piece.when + u;
		double k = swell(now, piece.when);
		Vec3 from = piece.middle.subtract(HEART);
		// Some give way more easily than others.
		pose.go(from, k * (.75 + .5 * piece.other(9)));
		pose.turnX = (piece.other(6) - .5) * 1.9 * k;
		pose.turnY = (piece.other(7) - .5) * 1.9 * k;
		pose.turnZ = (piece.other(8) - .5) * 1.9 * k;
		// Where it has fallen to dust it waits, so that it does not have too far home.
		double v = Math.min(now - piece.until, GONE);
		if (v <= 0) {
			return;
		}
		// Torn away, slowed down by the air, and then down into the depth.
		double far = (30 + 16 * piece.other(4)) * (1 - Math.exp(-v * 1.35));
		pose.go(piece.middle.subtract(MOUTH).normalize(), far);
		pose.y += (piece.ceiling() ? 0 : 3 * piece.other(5)) * ramp(v, 0, .6) - 5.5 * v * v;
		double spin = 1 - Math.exp(-v * .9);
		pose.turnX += (piece.other(6) - .5) * 9 * spin;
		pose.turnY += (piece.other(7) - .5) * 5 * spin;
		pose.turnZ += (piece.other(8) - .5) * 9 * spin;
		pose.gone = ramp(v, 1.7, GONE);
	}

	@Override
	void broke(Scene s, Breach.Piece piece) {
		// They come loose many at a time, so each does little.
		Vec3 at = place.at(piece.middle.x, piece.middle.y, piece.middle.z);
		if (piece.n < .4) {
			s.sound(at, piece.n < .2 ? Clip.ROCK : Clip.BASALT, rnd(.35, .5), rnd(.45, .6));
		}
		dust(piece, .22, 1);
	}

	private void dust(Breach.Piece piece, double share, double speed) {
		for (Face face : piece.faces) {
			if (face.cell().other(12) < share) {
				Vec3 spot = place.at(face.cell().x() + face.out().x * .7, face.cell().y() + face.out().y * .7, face.cell().z() + face.out().z * .7);
				crumbs(terrain.into(face.cell()), spot, 3, .4, 1.2, place.way(face.out().x, face.out().y, face.out().z).scale(speed));
			}
		}
	}

	/** The heart as the city hears it: the beats of the scene, and slow ones for as long as the fight lasts. */
	private double heart(double t) {
		if (t < length + .6) {
			return beat(t);
		}
		double u = (t - length - .6) % REST;
		return .55 * Math.max(Math.exp(-u * 3.4) * ramp(u, 0, .08), .7 * Math.exp(-(u - .34) * 3.4) * ramp(u, .34, .42));
	}

	@Override
	void cues(double[] cues, double t) {
		cues[0] = heart(t);
		// The shell of light: out of the roar, and later a faint one with every beat.
		double since = t - OUT;
		double fades = OUT + 5;
		if (t < fades) {
			cues[1] = Math.max(0, since) * ECHO;
			cues[2] = 1.25 * ramp(since, 0, .1) * (1 - ramp(t, OUT + 2.2, fades));
		} else {
			double u = (t - length - .6) % REST;
			cues[1] = u * 58;
			cues[2] = .34 * ramp(t, fades, fades + REST) * (1 - ramp(u, REST * .55, REST));
		}
		cues[3] = ramp(t, BEATS[LOOSE] - .1, BEATS[LOOSE]) * (1 - ramp(t, OUT + .05, OUT + .7)) * (.22 + .78 * beat(t));
		double last = -9;
		for (double when : BEATS) {
			last = when <= t ? when : last;
		}
		double u = t - last;
		cues[6] = u * 20;
		cues[7] = last < BREAK ? 0 : .55 * Math.exp(-u * 2.6);
		if (since > 0) {
			cues[6] = since * SOUND;
			cues[7] = 1.4 * ramp(since, 0, .05) * (1 - ramp(t, OUT + .5, length + .4));
		}
	}

	@Override
	void far(Stage stage, double t, double there) {
		if (life == null) {
			life = new DeepCity.Life();
		}
		life.draw(stage, t, there, heart(t));
	}

	/** 1 at a beat of the heart, then dying away. */
	private double beat() {
		return beat(t);
	}

	private static double beat(double t) {
		double k = 0;
		for (double when : BEATS) {
			if (t >= when) {
				k = Math.max(k, Math.exp(-(t - when) * 5.5));
			}
		}
		return k;
	}

	@Override
	void play(Scene s, double dt) {
		sounds(s);
		double from = hole();
		double k = glide(WALK, HALT);
		stand(s, 0, 0, from * (1 - k), 0);
		if (t < BREAK) {
			gone(s);
		}
		double walked = -from * k;
		warden(s, walked, Math.min(ramp(t, WALK, WALK + .25), 1 - ramp(t, HALT - .25, HALT)));
		int step = (int) Math.floor(walked / STRIDE + .02);
		if (step != steps && t < HALT + .2) {
			steps = step;
			footfall(s, place.at(step % 2 == 0 ? .45 : -.45, .05, from + walked + .2));
		}
		dig(s, dt);
		if (at(BREAK)) {
			breaks(s);
		}
		if (at(OUT)) {
			roar(s);
		}
		push(s);
	}

	/** What it sounds like when all the slabs move at once, and when the roar takes them. */
	private void push(Scene s) {
		for (int i = LOOSE; i < BEATS.length; i++) {
			if (at(BEATS[i] + .02)) {
				for (int side = -1; side <= 1; side += 2) {
					s.sound(place.at(side * 8, 4, rnd(-6, 6)), Clip.ROCK, .34 + .04 * (i - LOOSE), rnd(.42, .52));
				}
				s.sound(place.at(0, 6, rnd(-5, 5)), Clip.HEAVY_CORE, .30, .5);
				s.shake(.10 + .02 * (i - LOOSE));
				for (Breach.Piece piece : breach.pieces) {
					if (t >= piece.when + .1 && piece.other(20) < .4) {
						dust(piece, .10, .7);
					}
				}
			}
		}
		if (t < OUT || t > OUT + 1) {
			return;
		}
		for (Breach.Piece piece : breach.pieces) {
			if (at(piece.until)) {
				dust(piece, .35, -2.5);
				if (piece.other(21) < .3) {
					Vec3 there = place.at(piece.middle.x, piece.middle.y, piece.middle.z);
					s.sound(there, piece.n < .5 ? Clip.ROCK : Clip.BASALT, rnd(.5, .7), rnd(.42, .55));
					s.sound(there, Clip.HEAVY_CORE, .35, rnd(.5, .6));
				}
			}
		}
	}

	private void warden(Scene s, double walked, double stride) {
		double heart = beat();
		move(s, 0, 0, state -> {
			if (!(state instanceof WardenRenderState warden)) {
				return;
			}
			// A warden swings its legs to a measure of its own.
			warden.walkAnimationPos = (float) (walked / STRIDE * Math.PI / .8662);
			warden.walkAnimationSpeed = (float) (stride * .16);
			warden.heartAnimation = (float) heart;
			warden.tendrilAnimation = (float) Math.max(0, Math.max(ramp(t, 4.2, 4.5) * (1 - ramp(t, 5.0, 5.4)), ramp(t, OUT - .1, OUT) * (1 - ramp(t, OUT + .6, OUT + 1))));
			double out = (t - BREAK) * DIGGING;
			if (out < 6.68) {
				run(warden, warden.emergeAnimationState, out);
			} else if (t > ROAR) {
				run(warden, warden.roarAnimationState, (t - ROAR) * ROARING);
			}
		}, limbs -> {
		});
	}

	/** Shows this moment of an animation. The game counts whole ticks from its start, so what is left over goes into the age. */
	private static void run(WardenRenderState state, AnimationState animation, double seconds) {
		int start = (int) Math.floor(state.ageInTicks - seconds * 20);
		animation.start(start);
		state.ageInTicks = (float) (start + seconds * 20);
	}

	private void sounds(Scene s) {
		for (int i = 0; i < BEATS.length; i++) {
			if (at(BEATS[i])) {
				double loud = i < 3 ? .75 + i * .12 : .55;
				Vec3 at = place.at(0, 0, hole());
				s.sound(at, Clip.LUB, loud, .8);
				s.cue(.14, () -> s.sound(at, Clip.DUB, loud * .8, .8));
				s.sound(at, Clip.THUD, loud * .6, .5);
				if (i < 4) {
					s.wave(place.at(0, .06, hole()), 4 + i * 4, SOUL.times(.055)).life(.7).thick(.05);
					s.shake(.10 + i * .03);
					for (int n = 0; n < 4; n++) {
						s.cue(rnd(.05, .4), () -> s.sound(place.at(rnd(-8, 8), rnd(0, 5), rnd(-8, 8)), Clip.SCULK, rnd(.3, .5), rnd(.5, .75)));
					}
				}
			}
		}
		if (at(.05)) {
			s.sound(place.at(0, 1, hole()), Clip.OMEN, .4, .5);
		}
		if (at(4.25)) {
			s.sound(place.at(0, 3, hole()), Clip.SCULK_CLICK, .6, .6);
			s.sound(place.at(0, 3, hole()), Clip.SNIFF, .5, .5);
		}
		if (at(ROAR + .15)) {
			s.sound(place.at(0, 3, 0), Clip.INHALE, .5, .6);
		}
	}

	/** The floor bursts open. */
	private void breaks(Scene s) {
		Vec3 at = place.at(0, .06, hole());
		s.sound(at, Clip.EMERGE, 1, 1.15);
		s.sound(at, Clip.SMASH, .7, .5);
		s.sound(at, Clip.ROCK, .8, .5);
		s.shake(.55);
		s.wave(at, 6, SOUL.times(.16)).life(.8).bend(.03).crack(2.8);
		crumbs(TILES, place.at(0, .3, hole()), 50, .9, 3.2, new Vec3(0, 4, 0));
		crumbs(SCULK, place.at(0, .3, hole()), 26, .8, 2.6, new Vec3(0, 4, 0));
		s.burst(at.add(0, .3, 0), 34, Burst.of(DUST).kind(Burst.Kind.SMOKE).speed(3).up(1.6).from(.8).life(1.6).size(.75).drag(2.2).gravity(0).dark(.85));
		s.burst(at.add(0, .3, 0), 40, Burst.of(SOUL).speed(2.6).up(3).life(1.3).size(.04).gravity(1.5));
	}

	/** As long as it works itself out, the ground keeps giving way around it. */
	private void dig(Scene s, double dt) {
		if (!during(BREAK, 4.3)) {
			return;
		}
		double k = 1 - ramp(t, 3.4, 4.3);
		for (int i = Maths.count(34 * k, dt); i > 0; i--) {
			double h = rnd(0, Maths.TAU);
			Vec3 rim = place.at(Math.cos(h) * 1.2, .15, hole() + Math.sin(h) * 1.2);
			crumbs(Maths.chance(.4, 1) ? SCULK : ROUGH, rim, 2, .2, 1.3, new Vec3(0, 2.4, 0));
			if (Maths.chance(10, 1 / 30.0)) {
				s.burst(rim, 1, Burst.of(DUST).kind(Burst.Kind.SMOKE).speed(.7).up(.9).life(1.3).size(.55).drag(2).gravity(0).dark(.8));
			}
		}
		for (int i = Maths.count(9 * k, dt); i > 0; i--) {
			s.burst(place.at(rnd(-1.2, 1.2), .2, hole() + rnd(-1.2, 1.2)), 1, Burst.of(SOUL).speed(.3).up(1.4).life(1.5).size(.05).gravity(-.6).drag(.8));
		}
		if (Maths.chance(5 * k, dt)) {
			s.sound(place.at(0, .2, hole()), Maths.chance(.5, 1) ? Clip.ROCK_PLACE : Clip.GRAVEL, rnd(.3, .5), rnd(.5, .65));
			s.shake(.12);
		}
	}

	private void footfall(Scene s, Vec3 foot) {
		s.sound(foot, Clip.WARDEN_STEP, 1, .75);
		s.sound(foot, Clip.RAVAGER_STEP, .6, .5);
		s.shake(.24);
		s.wave(foot, 2.6, SOUL.times(.12)).life(.5);
		crumbs(TILES, foot, 8, .3, 1.3, new Vec3(0, 1.4, 0));
		s.burst(foot, 9, Burst.of(DUST).kind(Burst.Kind.SMOKE).speed(1.9).up(.3).life(1).size(.45).drag(3).gravity(0).dark(.8));
	}

	private void roar(Scene s) {
		Vec3 mouth = place.at(0, 2.4, 1.1);
		s.sound(mouth, Clip.WARDEN_ROAR, 1, .9);
		s.sound(mouth, Clip.SONIC_BOOM, .35, .5);
		s.sound(mouth, Clip.THUNDER, .25, .5);
		for (int i = 0; i < 5; i++) {
			int n = i;
			s.later(i * .13, () -> {
				s.wave(mouth, 4.5 + n * 1.4, SOUL.times(.30 - n * .04)).life(.75).thick(.05).bend(.05).facing(place.way(0, -.08, 1));
				s.wave(place.at(0, .06, 0), 6 + n * 2.2, SOUL.times(.10)).life(.9).thick(.05);
				s.shake(.7 - n * .1);
			});
		}
		for (int i = 0; i < 44; i++) {
			double h = i / 44.0 * Maths.TAU;
			Vec3 way = new Vec3(Math.cos(h), .10, Math.sin(h));
			s.burst(place.at(0, .2, 0).add(way.scale(.9)), 1, Burst.of(DUST).kind(Burst.Kind.SMOKE).towards(way, .12).speed(rnd(6, 10)).life(1.4).size(.7).drag(2).gravity(0).dark(.8));
		}
		for (int i = 0; i < 30; i++) {
			crumbs(i % 3 == 0 ? SCULK : TILES, place.at(rnd(place.left, place.rightWall), place.top - .1, rnd(place.back, place.front)), 2, .2, .3, new Vec3(0, -1, 0));
		}
	}

	@Override
	public void draw(Scene s, Draw d, Post post) {
		double end = 1 - ramp(t, length, length + after);
		double dusk = ramp(t, 0, 1.2) * end;
		double heart = beat() * end;
		post.tint(.88, 1.0, 1.08, dusk * .8);
		// It gets dark between the beats, as it does near a warden, but never so dark that one could not see.
		post.vignette(NIGHT, dusk * (.34 - .20 * heart));
		veins(d, heart, dusk);
		Vec3 pit = place.at(0, .4, hole());
		double open = ramp(t, BREAK - .5, BREAK) * (1 - ramp(t, 4.4, 5.6));
		if (open > 0) {
			d.lamp(pit.add(0, .6, 0), 6.5, SOUL.times((.35 + .55 * heart) * open));
			d.flat(place.at(0, .04, hole()), 1.7, SOUL.times(.05 + .05 * heart).fade(open), Style.GLOW, 0, 0, 0);
		}
		double seen = ramp(t, BREAK + .3, BREAK + 1.2) * (1 - ramp(t, length, length + 1.6));
		shine(s, d, SOUL, (.20 + .16 * heart) * seen, 0);
		Body body = s.body(boss());
		if (body != null && t > 4 && t < length + 1) {
			double k = ramp(t, 4, 4.6) * (1 - ramp(t, length, length + 1)) * (.25 + .75 * heart);
			d.glow(body.feet().add(place.way(0, 1.75, .55)), .75, SOUL.times(.16).fade(k), 0);
		}
	}

	/** Light that runs through the joints of the floor and the sculk on the walls with every beat, away from the hole. */
	private void veins(Draw d, double heart, double dusk) {
		for (int i = 0; i < 46; i++) {
			double a = hash(i * 1.7) * Maths.TAU;
			double far = 1.5 + hash(i * 3.1) * 11;
			double x = Math.cos(a) * far;
			double z = hole() + Math.sin(a) * far;
			if (x < place.left + .3 || x > place.rightWall - .3 || z < place.back + .3 || z > place.front - .3) {
				continue;
			}
			double k = 0;
			for (double when : BEATS) {
				double since = t - when - far * .035;
				if (since > 0) {
					k = Math.max(k, Math.exp(-since * 4.5));
				}
			}
			d.flat(place.at(x, .03, z), .10 + .16 * hash(i * 5.3), SOUL.times(.34).fade(k * dusk), Style.GLOW, 0, 0, 0);
		}
		for (int i = 0; i < 6; i++) {
			double z = lerp(place.back + 1.5, place.front - 2, (i / 2) / 2.0);
			Vec3 at = place.at(i % 2 == 0 ? place.left + .7 : place.rightWall - .7, 1.2, z);
			d.lamp(at, 5.5, SOUL.times((.16 + .34 * heart) * dusk * ramp(t, .8 + i * .12, 1.4 + i * .12)));
		}
	}

	@Override
	void build(Things things, double t, double there) {
		clods(things, t);
		frame(things, t, there);
		// Feelers along the walls, in clumps, which sway and lean towards every noise.
		for (int i = 0; i < 26; i++) {
			double k = ease(ramp(t, 1.0 + hash(i * 2.3) * 1.4, 1.5 + hash(i * 2.3) * 1.5)) * there;
			if (k <= 0) {
				continue;
			}
			double u = hash(i * 4.7);
			double off = .45 + hash(i * 6.1) * .5;
			double x = i % 3 == 0 ? place.left + off : i % 3 == 1 ? place.rightWall - off : lerp(place.left + .6, place.rightWall - .6, u);
			double z = i % 3 == 2 ? place.back + off : lerp(place.back + .6, place.front - .6, u);
			if (i % 3 == 2 && Math.abs(x) < 4.4) {
				continue;
			}
			double size = (.75 + hash(i * 8.3) * .5) * k;
			things.block(noise(t * 1.4 + i * 3) > .62 ? FEELING : FEELER, place.frame(x, 0, z).rotateY(hash(i) * 6.28).rotateZ(Math.sin(t * 1.1 + i * 2) * .03), size, size, size);
		}
		// Sculk hanging down from the ceiling in tongues.
		for (int i = 0; i < 22; i++) {
			double k = ease(ramp(t, 1.6 + hash(i * 3.7) * 1.2, 2.6 + hash(i * 3.7) * 1.6)) * there;
			if (k <= 0) {
				continue;
			}
			boolean side = i % 2 == 0;
			double x = side ? (i % 4 == 0 ? place.left + .5 : place.rightWall - .5) : lerp(place.left + .5, place.rightWall - .5, hash(i * 5.9));
			double z = side ? lerp(place.back + .5, place.front - .5, hash(i * 7.3)) : i % 4 == 1 ? place.back + .5 : place.front - .5;
			// They ride on the ceiling until it is torn away.
			Vec3 root = new Vec3(x, place.top, z);
			double up = (place.top - HEART.y) * swell(t, BEATS[LOOSE + 2]);
			k *= 1 - ramp(t, blown(root), blown(root) + .18);
			if (k <= 0) {
				continue;
			}
			double high = (.7 + hash(i * 9.1) * 1.9) * k;
			things.block(SCULK, place.frame(x, place.top + up - high, z).rotateY(hash(i) * 1.5), .55 + hash(i * 1.9) * .3, high, .5 + hash(i * 2.9) * .3);
			things.block(SCULK, place.frame(x, place.top + up - high * 1.35, z).rotateY(hash(i) * 1.5), .28, high * .4, .28);
		}
	}

	/** Pieces of the floor around the hole, thrown up on edge by what comes out from under them, and sinking back once it has gone. */
	private void clods(Things things, double t) {
		double up = Maths.out3(ramp(t, BREAK, BREAK + .35)) * (1 - ease(ramp(t, 4.5, 5.5)));
		if (up <= 0) {
			return;
		}
		double heave = Math.sin(ramp(t, BREAK, 4.4) * 9) * .05;
		for (int i = 0; i < CLODS; i++) {
			double a = (i + hash(i * 1.3) * .6) / CLODS * Maths.TAU;
			double far = i % 2 == 0 ? 1.25 : 1.85;
			double size = (i % 2 == 0 ? .8 : .6) * (.8 + hash(i * 3.3) * .4);
			double lean = (i % 2 == 0 ? .95 : .5) * up + heave;
			things.block(i % 5 == 0 ? SCULK : i % 3 == 0 ? ROUGH : TILES, place.frame(Math.cos(a) * far, -size * .8 + size * (i % 2 == 0 ? .75 : .45) * up, hole() + Math.sin(a) * far)
					.rotateY(-a + Math.PI / 2).rotateX(lean).rotateY((hash(i * 7.9) - .5) * .8), size * 1.25, size, size * .8);
		}
	}

	/** The great frame in the middle of the ancient city, against the far wall. Nobody knows what for. */
	private void frame(Things things, double t, double there) {
		double up = ease(ramp(t, .6, 2.3)) * there;
		if (up <= 0) {
			return;
		}
		double high = Math.min(6, place.top - 1.4);
		double wide = Math.min(3.6, place.rightWall - 1.5);
		Matrix4d m = place.frame(0, -(high + 1.2) * (1 - up), place.back);
		// Block by block, so that its grain is the same as that of the walls. It covers a doorway there may be.
		int across = (int) Math.ceil(wide * 2);
		for (int x = 0; x < across; x++) {
			for (int y = 0; y < high; y++) {
				double at = (x + .5) / across * wide * 2 - wide;
				// The roar tears it away together with the wall, and what is left there is the doorway, if there is one.
				if (t < blown(new Vec3(at, y + .5, place.back))) {
					things.block(SCULK, new Matrix4d(m).translate(at, y, 0), wide * 2 / across, Math.min(1, high - y), .07);
				}
			}
		}
		for (int side = -1; side <= 1; side += 2) {
			for (int y = 0; y < high; y++) {
				things.block(FRAME, new Matrix4d(m).translate(side * wide, y, .38), .95, Math.min(1, high - y), .8);
			}
		}
		int n = (int) Math.ceil(wide * 2 + .95);
		for (int i = 0; i < n; i++) {
			// A piece is missing where it has crumbled away.
			if (i != n - 3) {
				things.block(FRAME, new Matrix4d(m).translate(lerp(-wide, wide, i / (n - 1.0)), high, .38), (wide * 2 + .95) / n, .95, .8);
			}
		}
	}
}
