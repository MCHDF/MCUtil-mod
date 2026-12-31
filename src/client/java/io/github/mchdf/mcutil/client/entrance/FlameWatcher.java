package io.github.mchdf.mcutil.client.entrance;

import static io.github.mchdf.mcutil.client.fx.Maths.clamp;
import static io.github.mchdf.mcutil.client.fx.Maths.ease;
import static io.github.mchdf.mcutil.client.fx.Maths.hash;
import static io.github.mchdf.mcutil.client.fx.Maths.lerp;
import static io.github.mchdf.mcutil.client.fx.Maths.noise;
import static io.github.mchdf.mcutil.client.fx.Maths.out3;
import static io.github.mchdf.mcutil.client.fx.Maths.ramp;
import static io.github.mchdf.mcutil.client.fx.Maths.rnd;

import io.github.mchdf.mcutil.client.fx.Burst;
import io.github.mchdf.mcutil.client.fx.Draw;
import io.github.mchdf.mcutil.client.fx.Light;
import io.github.mchdf.mcutil.client.fx.Limbs;
import io.github.mchdf.mcutil.client.fx.Maths;
import io.github.mchdf.mcutil.client.fx.Post;
import io.github.mchdf.mcutil.client.fx.Scene;
import io.github.mchdf.mcutil.client.fx.Style;
import io.github.mchdf.mcutil.client.sound.Clip;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4d;
import org.joml.Vector3d;

/**
 * 화염 감시자: it is put together out of its parts. Its twelve rods shoot out of the corners of the room, stick in the air and
 * begin to circle, faster and faster, until a pillar of flame stands in their middle with a head in it whose eyes are shut.
 * They open, and for a moment everything stops while it looks at the party.
 */
final class FlameWatcher extends Entrance {
	private static final BlockState BRICKS = Blocks.NETHER_BRICKS.defaultBlockState();
	private static final BlockState CRACKED = Blocks.CRACKED_NETHER_BRICKS.defaultBlockState();
	private static final BlockState MASONRY = Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState();
	private static final BlockState CARVED = Blocks.CHISELED_POLISHED_BLACKSTONE.defaultBlockState();
	private static final BlockState GILDED = Blocks.GILDED_BLACKSTONE.defaultBlockState();
	private static final BlockState FLOOR = Blocks.SMOOTH_BASALT.defaultBlockState();
	private static final BlockState STONE = Blocks.BLACKSTONE.defaultBlockState();
	private static final BlockState SMOOTH = Blocks.POLISHED_BLACKSTONE.defaultBlockState();
	private static final BlockState PILLAR = Blocks.POLISHED_BASALT.defaultBlockState();
	private static final BlockState BASALT = Blocks.BASALT.defaultBlockState();
	private static final BlockState FENCE = Blocks.NETHER_BRICK_FENCE.defaultBlockState();
	private static final BlockState CHAIN = Blocks.IRON_CHAIN.defaultBlockState();
	private static final BlockState MAGMA = Blocks.MAGMA_BLOCK.defaultBlockState();
	private static final BlockState GLOW = Blocks.SHROOMLIGHT.defaultBlockState();
	private static final BlockState FIRE = Blocks.FIRE.defaultBlockState();
	private static final BlockState SKIN = Blocks.CONCRETE.pick(DyeColor.YELLOW).defaultBlockState();
	private static final BlockState LASH = Blocks.CONCRETE.pick(DyeColor.BLACK).defaultBlockState();
	private static final Light FLAME = Light.of(0xFF7A1C, 2.4);
	private static final Light GOLD = Light.of(0xFFB23C, 2.6);
	private static final Light HOT = Light.of(0xFFE7A0, 4);
	/** What it all lights up the room with: less red than the flames, for the walls are red enough. */
	private static final Light WARM = Light.of(0xFFB060, 1.9);
	private static final Light SOOT = Light.of(0x5A3018, .16);

	private static final int RODS = 12;
	private static final double FLY = .30;
	private static final double GATHER = 3.35;
	private static final double COLUMN = 4.05;
	private static final double HEAD = 4.35;
	/** Then the pillar sinks and lets one see what is in it. */
	private static final double SINK = 4.55;
	private static final double STOP = 5.62;
	private static final double BURST = 6.04;
	/** The blaze's rods as its model has them, in three rings: how far out, how deep, and how fast they go round, in sixteenths and ticks. */
	private static final double[] FAR = {9, 7, 5};
	private static final double[] DEEP = {-2, 2, 11};
	private static final double[] TURN = {-.1 * Math.PI, .03 * Math.PI, -.05 * Math.PI};
	private static final double[] BEGIN = {0, Math.PI / 4, .47123894};
	private static final double FEET = 24.016;

	/** Where the flames are that stay, seen from above, and when they are lit. */
	private record Fire(double x, double y, double z, double lit) {
	}

	private final List<Fire> corners = new ArrayList<>();
	private final List<Fire> bowls = new ArrayList<>();
	/** What the game's model goes by in this picture, and how large it is there: blocks for a sixteenth. */
	private double age;
	private double unit = 1.5 / 16;
	/** How much further each rod had come than the game would have it, when the flames burst. */
	private double[] ahead;

	FlameWatcher() {
		super(6.8, 2.6);
	}

	@Override
	void terrain() {
		// The pillar of flame presses its wheel into the ground. The lines stay cold until its flames burst.
		inlay = new Inlay("flame_watcher", terrain, COLUMN, 17, 0, 0);
		for (int i = 0; i < 4; i++) {
			// Crosswise, so that the rods come from another side each time.
			boolean right = i == 1 || i == 2;
			boolean front = i % 2 == 1;
			corners.add(new Fire(right ? place.rightWall - .85 : place.left + .85, 3.75, front ? place.front - .85 : place.back + .85, .45 + i * .13));
		}
		for (int i = 0; i < 6; i++) {
			bowls.add(new Fire(i % 2 == 0 ? place.left + 1.05 : place.rightWall - 1.05, place.top - 3.1, lerp(place.back, place.front, .22 + i / 2 * .28), 1.0 + i * .12));
		}
		terrain.turn(cell -> {
			if (cell.floor()) {
				// Black and grey: nether bricks would look red in this light, and red is what warns the players.
				double far = cell.from(0, 0);
				double edge = Math.min(Math.min(cell.x() - place.left, place.rightWall - cell.x()), Math.min(cell.z() - place.back, place.front - cell.z()));
				return edge < 1 ? BRICKS : far < 1.2 ? CARVED : far > 3.6 && far < 4.7 ? SMOOTH : cell.n() < .22 ? STONE : cell.n() < .3 ? SMOOTH : FLOOR;
			}
			if (cell.ceiling()) {
				return Math.floorMod((int) Math.round(cell.z()), 4) == 2 ? BASALT : cell.n() < .3 ? STONE : MASONRY;
			}
			double along = cell.z() < place.back || cell.z() > place.front ? cell.x() : cell.z();
			if (Math.floorMod((int) Math.round(along), 5) == 0 && Math.abs(along) > 1) {
				return cell.row() == 0 ? SMOOTH : PILLAR;
			}
			return switch (cell.row()) {
				case 0 -> STONE;
				case 1 -> cell.n() < .45 ? STONE : MASONRY;
				case 5 -> cell.n() < .3 ? GILDED : SMOOTH;
				default -> cell.n() < .22 ? CRACKED : cell.n() < .22 + .12 * (5 - cell.row()) ? MASONRY : BRICKS;
			};
		}, cell -> {
			double near = Math.hypot(Math.min(cell.x() - place.left, place.rightWall - cell.x()), Math.min(cell.z() - place.back, place.front - cell.z()));
			return .08 + near / 7 + cell.other(1) * .35 + (cell.wall() ? cell.row() * .05 : cell.ceiling() ? .3 : 0);
		});
	}

	/** With its own eyes all those in the room open; with its flames the lines catch fire, and the wheels go on like a clock. */
	@Override
	void cues(double[] cues, double t) {
		double burst = Math.max(0, t - BURST);
		cues[0] = burst * 22;
		cues[1] = ramp(t, BURST, BURST + .03) * lerp(1.2, .95, ramp(t, length, length + 1.5));
		cues[2] = open();
		// They turn with the rods, stand still when everything does, and then move on by one tick of sixty every other second.
		double ticks = Math.floor(burst / 2) + ease(ramp(burst % 2, 1.7, 2));
		cues[3] = t < STOP ? (spun(t) - spun(STOP)) * .25 / Maths.TAU : ticks / 60;
		cues[4] = open() * lerp(1.3, 1, ramp(t, BURST, length + 1));
		cues[6] = burst * 22;
		cues[7] = ramp(t, BURST, BURST + .04) * (1 - ramp(t, BURST + .4, BURST + 1.6));
	}

	// ---- its parts ----

	/** When a rod shoots out of its corner: they come quicker and quicker. */
	private static double shot(int i) {
		return .95 + 2.05 * (1 - Math.pow(1 - i / (RODS - 1.0), 1.25));
	}

	/** How far the ring has turned: slowly first, then faster and faster, until everything stops. */
	private static double spun(double t) {
		double u = Math.max(0, Math.min(t, STOP) - shot(0));
		double all = STOP - shot(0);
		return .8 * u + 11 * all / 4 * Math.pow(u / all, 4);
	}

	/** How high above the floor all of it floats. */
	private double lift() {
		return .75 * (1 - way(BURST + .1, length));
	}

	/** A place in the model as one in the room. */
	private Vec3 out(Vec3 p) {
		return new Vec3(p.x * unit, lift() + (FEET - p.y) * unit, -p.z * unit);
	}

	/** Where a rod belongs in the ring at a moment, in the model. */
	private static Vec3 slot(int i, double t) {
		double k = ease(ramp(t, GATHER, COLUMN + .6));
		// Turned so that no rod stands before its eyes when all of it stops.
		double h = Math.PI / 4 + i % 4 * Math.PI / 2 + i / 4 * Math.PI / 6 + spun(t) - spun(STOP);
		double far = lerp(21, FAR[i / 4], k);
		return new Vec3(Math.cos(h) * far, lerp(3.5 + (i % 3 - 1) * 2.5, DEEP[i / 4], k), Math.sin(h) * far);
	}

	private Vec3 corner(int i) {
		Fire fire = corners.get(i % 4);
		return new Vec3(fire.x / unit, FEET - (fire.y + .7 - lift()) / unit, -fire.z / unit);
	}

	/** Where a rod is, before the flames burst. */
	private Vec3 rod(int i, double t) {
		double u = ramp(t, shot(i), shot(i) + FLY);
		Vec3 to = slot(i, t);
		if (u >= 1) {
			// It sticks in the air and trembles.
			double since = t - shot(i) - FLY;
			Vec3 way = to.subtract(corner(i)).normalize();
			return to.add(way.scale(Math.sin(since * 55) * 2.2 * Math.exp(-since * 9)));
		}
		return Maths.mix(corner(i), to, Math.pow(u, 1.25));
	}

	/** The game's own place of a rod. */
	private static Vec3 usual(int i, double age) {
		int ring = i / 4;
		double h = BEGIN[ring] + age * TURN[ring] + i % 4 * Math.PI / 2;
		double y = DEEP[ring] + (ring < 2 ? Math.cos((i * 2 + age) * .25) : Math.cos((i * 1.5 + age) * .5));
		return new Vec3(Math.cos(h) * FAR[ring], y, Math.sin(h) * FAR[ring]);
	}

	private void parts(Limbs limbs) {
		if (t >= BURST && ahead == null) {
			ahead = new double[RODS];
			for (int i = 0; i < RODS; i++) {
				Vec3 now = slot(i, STOP);
				Vec3 usual = usual(i, age);
				double off = Math.atan2(now.z, now.x) - Math.atan2(usual.z, usual.x);
				ahead[i] = off - Maths.TAU * Math.round(off / Maths.TAU);
			}
		}
		double home = way(BURST + .15, length - .05);
		double flung = ramp(t, BURST, BURST + .07) * (1 - way(BURST + .10, BURST + .62));
		for (int i = 0; i < RODS; i++) {
			String name = "part" + i;
			Vec3 usual = usual(i, age);
			if (t >= BURST) {
				double h = Math.atan2(usual.z, usual.x) + ahead[i] * (1 - home);
				double far = FAR[i / 4] * (1 + 1.1 * flung);
				limbs.move(name, Math.cos(h) * far - usual.x, (DEEP[i / 4] - usual.y) * (1 - home) - flung * 3, Math.sin(h) * far - usual.z);
				continue;
			}
			if (t < shot(i)) {
				limbs.size(name, 0, 0, 0);
				continue;
			}
			// It flies with its bright end first and stands upright in the ring.
			Vec3 way = corner(i).subtract(slot(i, shot(i) + FLY)).normalize();
			double lying = 1 - ease(ramp(t, shot(i) + FLY - .06, shot(i) + FLY + .22));
			double x = Math.asin(clamp(way.z, -1, 1)) * lying;
			double z = Math.atan2(-way.x, way.y) * lying;
			Vector3d middle = new Vector3d(1, 4, 1).rotateX(x).rotateZ(z);
			Vec3 at = rod(i, t);
			limbs.to(name, x, 0, z, 1).move(name, at.x + 1 - middle.x - usual.x, at.y + 4 - middle.y - usual.y, at.z + 1 - middle.z - usual.z);
		}
		double there = headThere();
		limbs.size("head", there, there, there);
		limbs.to("head", bowed(), turned(), 0, 1 - way(BURST + .2, length));
	}

	/** Its head grows out of the flames, a little too large for a moment. */
	private double headThere() {
		double u = ramp(t, HEAD, HEAD + .45);
		return u <= 0 ? 0 : 1 + 1.9 * Math.pow(u - 1, 3) + .9 * Math.pow(u - 1, 2);
	}

	/** It comes up turned away and with its chin on its chest. */
	private double turned() {
		return -2.4 * (1 - way(HEAD + .1, STOP - .5));
	}

	private double bowed() {
		return .48 * (1 - way(STOP - .55, STOP - .2)) - .22 * ramp(t, BURST, BURST + .06) * (1 - way(BURST + .15, BURST + .5));
	}

	private double open() {
		return ramp(t, STOP - .06, STOP + .03);
	}

	/** Everything holds its breath: the flames duck. */
	private double hush(double t) {
		return ramp(t, STOP - .02, STOP + .05) * (1 - ramp(t, BURST - .02, BURST + .05));
	}

	// ---- what happens ----

	@Override
	void play(Scene s, double dt) {
		sounds(s);
		stand(s, 0, lift(), 0, 0);
		move(s, 0, 0, state -> {
			age = state.ageInTicks;
			unit = state.scale / 16;
		}, this::parts);
		if (t < shot(0)) {
			gone(s);
		}
		for (int i = 0; i < RODS; i++) {
			if (at(shot(i))) {
				shoots(s, i);
			}
			if (at(shot(i) + FLY)) {
				sticks(s, i);
			}
			if (during(shot(i), shot(i) + FLY)) {
				s.burst(world(middle(i, t)), Maths.count(90, dt), Burst.of(FLAME, GOLD).speed(.9).life(.5).size(.035).gravity(-1));
			}
		}
		s.stopped = during(STOP, BURST);
		if (during(COLUMN, STOP)) {
			double k = ramp(t, COLUMN, COLUMN + .3) * (1 - .5 * ramp(t, STOP - .7, STOP));
			for (int i = Maths.count(80 * k, dt); i > 0; i--) {
				double h = rnd(0, Maths.TAU);
				double r = rnd(.2, .8);
				s.burst(place.at(Math.cos(h) * r, rnd(0, 1), Math.sin(h) * r), 1, Burst.of(FLAME, GOLD).speed(.5).up(rnd(4, 7)).life(.9).size(.04).gravity(-3).drag(.6));
			}
			if (Maths.chance(9, dt)) {
				s.shake(.12);
			}
		}
		if (at(COLUMN)) {
			column(s);
		}
		if (at(STOP)) {
			s.hush();
			s.sound(place.at(0, 2.2, 0), Clip.THUD, .7, .5);
		}
		if (at(BURST)) {
			bursts(s);
		}
	}

	private Vec3 middle(int i, double t) {
		return out(rod(i, t).add(1, 4, 1));
	}

	private Vec3 world(Vec3 p) {
		return place.at(p.x, p.y, p.z);
	}

	private void sounds(Scene s) {
		if (at(.05)) {
			s.sound(place.at(0, 2, -3), Clip.OMEN, .35, .55);
			for (double w = .05; w < 1.9; w += .2) {
				s.cue(w, () -> s.sound(place.at(rnd(-8, 8), rnd(0, 6), rnd(-8, 8)), Maths.rnd(0, 1) < .6 ? Clip.NETHER_BRICKS : Clip.BASALT, rnd(.3, .45), rnd(.5, .65)));
			}
		}
		for (List<Fire> fires : List.of(corners, bowls)) {
			for (Fire fire : fires) {
				if (at(fire.lit)) {
					Vec3 at = place.at(fire.x, fire.y + .2, fire.z);
					s.sound(at, Clip.IGNITE, .35, rnd(.55, .7));
					s.sound(at, Clip.FLAME, .25, rnd(.6, .75));
					s.burst(at, 14, Burst.of(FLAME, GOLD).speed(1.2).up(2.2).life(.8).size(.04).gravity(-1.5));
				}
			}
		}
		// The ring rushes by.
		for (double w = 2.2; w < STOP - .1; w += .34 - .035 * w) {
			if (at(w)) {
				double h = spun(w);
				double loud = lerp(.15, .55, ramp(w, 2.2, STOP));
				s.sound(place.at(Math.cos(h) * 1.5, 2, Math.sin(h) * 1.5), Clip.SWEEP, loud, rnd(.5, .65));
			}
		}
		if (at(HEAD + .1)) {
			s.sound(place.at(0, 2.5, 0), Clip.BLAZE_BREATH, .7, .55);
		}
	}

	private void shoots(Scene s, int i) {
		double loud = lerp(.25, .8, i / (RODS - 1.0));
		Vec3 at = world(out(corner(i)));
		s.sound(at, Clip.FLAME, loud, rnd(.65, .8));
		s.sound(at, Clip.THROW, loud * .8, rnd(.55, .7));
		s.burst(at, 10 + i * 2, Burst.of(FLAME, GOLD).speed(3).up(1).life(.6).size(.045).gravity(-1));
	}

	private void sticks(Scene s, int i) {
		double loud = lerp(.25, .85, i / (RODS - 1.0));
		Vec3 at = world(middle(i, t));
		s.sound(at, Clip.TRIDENT_GROUND, loud * .7, rnd(.75, .9));
		s.sound(at, Clip.IGNITE, loud, rnd(.6, .75));
		s.shake(.05 + .012 * i);
		s.burst(at, 14 + i * 2, Burst.of(GOLD, HOT).speed(3.2 + i * .15).life(.5).size(.035).gravity(4));
		Vec3 way = out(slot(i, t)).subtract(out(corner(i)));
		s.wave(at, .45 + i * .035, GOLD.times(.18 + i * .012)).life(.3).facing(place.way(way.x, way.y, way.z));
	}

	private void column(Scene s) {
		Vec3 at = place.at(0, .1, 0);
		s.sound(at, Clip.FLAME, 1, .5);
		s.sound(at, Clip.EXPLOSION, .45, .5);
		s.sound(at, Clip.ROCKET, .45, .5);
		s.cue(.5, () -> s.sound(place.at(0, 3, 0), Clip.FLAME, .6, .55));
		s.cue(1.0, () -> s.sound(place.at(0, 3, 0), Clip.FLAME, .5, .6));
		s.shake(.45);
		s.wave(at, 6, FLAME.times(.30)).life(.6).bend(.05);
		s.burst(at, 60, Burst.of(FLAME, GOLD).speed(4).up(9).life(.9).size(.05).gravity(2));
		// It strikes the ceiling and spreads there.
		s.later(.12, () -> {
			for (int i = 0; i < 26; i++) {
				double h = i / 26.0 * Maths.TAU;
				s.burst(place.at(0, place.top - .35, 0), 2, Burst.of(FLAME.times(.10), SOOT).kind(Burst.Kind.SMOKE).towards(new Vec3(Math.cos(h), -.03, Math.sin(h)), .1)
						.speed(rnd(3, 6)).life(1.2).size(.6).drag(2.2).gravity(0).dark(.6));
			}
		});
	}

	private void bursts(Scene s) {
		Vec3 at = place.at(0, .06, 0);
		Vec3 heart = place.at(0, 1.9, 0);
		s.sound(heart, Clip.EXPLOSION, .7, .6);
		s.sound(at, Clip.SMASH, .7, .6);
		s.sound(heart, Clip.FLAME, 1, .5);
		s.sound(heart, Clip.BLAZE_BREATH, 1, .5);
		s.cue(.12, () -> s.sound(at, Clip.IGNITE, .8, .5));
		s.cue(.3, () -> s.sound(at, Clip.FIZZ, .3, .55));
		s.shake(.9);
		s.wave(at, 12, FLAME.times(.22)).life(.9).bend(.06);
		s.burst(heart, 90, Burst.of(FLAME, GOLD, HOT).speed(10).life(.9).size(.045).gravity(2).drag(1.6));
		for (int i = 0; i < 52; i++) {
			double h = i / 52.0 * Maths.TAU;
			Vec3 way = new Vec3(Math.cos(h), .10, Math.sin(h));
			s.burst(at.add(way.x * .8, .25, way.z * .8), 2, Burst.of(SOOT, SOOT, FLAME.times(.05)).kind(Burst.Kind.SMOKE).towards(way, .12).speed(rnd(6, 11)).life(1.2).size(.6).drag(1.9).gravity(-.4).dark(.6));
		}
	}

	// ---- its light ----

	@Override
	public void draw(Scene s, Draw d, Post post) {
		double k = ramp(t, .1, 1.2) * (1 - ramp(t, BURST + .4, length + after));
		double hush = hush(t);
		post.tint(1.22, 1.04, .86, k * .7 * (1 - hush));
		post.tint(.62, .56, .60, hush * .9);
		double end = 1 - ramp(t, length, length + after);
		double flare = 1 + 1.4 * ramp(t, BURST, BURST + .05) * (1 - ramp(t, BURST + .1, BURST + .9));
		for (int i = 0; i < 4; i++) {
			Fire fire = corners.get(i);
			double lit = ease(ramp(t, fire.lit, fire.lit + .25)) * end * (1 - .8 * hush);
			// It flares up whenever a rod leaves it.
			double leaves = 0;
			for (int n = i; n < RODS; n += 4) {
				leaves = Math.max(leaves, ramp(t, shot(n) - .05, shot(n)) * (1 - ramp(t, shot(n) + .05, shot(n) + .4)));
			}
			Vec3 at = place.at(fire.x, fire.y + .5, fire.z);
			d.lamp(at, 9, WARM.times(.55 * lit * flare * (1 + leaves) * (.85 + .3 * noise(t * 7 + i * 5))));
			d.glow(at, 1.3 + .9 * leaves, FLAME.times(.16 + .25 * leaves).fade(lit), 0);
		}
		rods(d);
		pillar(d, 1 - hush);
		double seen = ramp(t, HEAD, HEAD + .5) * (1 - ramp(t, length, length + 1.6));
		d.aura(boss(), GOLD.fade(.012 * seen), 0, .3);
		eyes(d);
	}

	/** Fire that the rods trail behind them, until the whole ring burns. */
	private void rods(Draw d) {
		// They fade a little before it looks up, so that its shut eyes are seen.
		double left = (1 - .6 * ramp(t, STOP - .55, STOP - .25)) * (1 - ramp(t, STOP - .02, STOP + .06));
		if (left <= 0) {
			return;
		}
		double bright = 0;
		for (int i = 0; i < RODS; i++) {
			if (t < shot(i)) {
				continue;
			}
			boolean flies = t < shot(i) + FLY;
			bright++;
			List<Vec3> points = new ArrayList<>();
			for (int j = 10; j >= 0; j--) {
				points.add(world(middle(i, Math.max(shot(i), t - j * (flies ? .018 : .026)))));
			}
			double strong = lerp(.45, .95, i / (RODS - 1.0)) * left;
			Light c = i % 3 == 0 ? GOLD : FLAME;
			d.ribbon(points, u -> .05 + .17 * u, u -> c.fade(strong * u * (flies ? 1 : .75)), Style.ENERGY, 6, 2, i * 3.1);
			d.glow(points.getLast(), flies ? .75 : .48, c.times(.22).fade(strong), 0);
		}
		d.lamp(place.at(0, 2.4, .6), 9, WARM.times(.05 * bright * left));
	}

	private void pillar(Draw d, double calm) {
		double k = ease(ramp(t, COLUMN - .05, COLUMN + .15)) * calm * (1 - .72 * ease(ramp(t, SINK, SINK + .4))) * (1 - ramp(t, BURST, BURST + .1));
		if (k <= 0) {
			return;
		}
		double top = place.top * ease(ramp(t, COLUMN - .05, COLUMN + .14));
		// Less of it where the head is.
		double free = .85 * ease(ramp(t, SINK, SINK + .4));
		for (int i = 0; i < 9; i++) {
			double h = i * Maths.TAU / 9 + t * 2.2;
			List<Vec3> points = new ArrayList<>();
			for (int j = 0; j <= 10; j++) {
				double u = j / 10.0;
				double r = (.75 + .28 * u * u) * k + Math.sin(u * 7 - t * 11 + i * 2) * .10;
				points.add(place.at(Math.cos(h + u * 1.7) * r, top * u, Math.sin(h + u * 1.7) * r));
			}
			Light c = i % 3 == 0 ? GOLD : FLAME;
			d.ribbon(points, u -> .26, u -> c.fade(.42 * k * (1 - .5 * u) * (1 - free * Math.sin(clamp(u * 1.6) * Math.PI))), Style.ENERGY, 5, 5, i * 2.3);
		}
		d.glow(place.at(0, 1.0, 0), 2.4, FLAME.times(.20).fade(k), 0);
		d.lamp(place.at(0, 2.2, 0), 11, WARM.times(.75 * k * (.85 + .3 * noise(t * 13))));
	}

	/** The place of an eye on its face, in the room. */
	private Matrix4d face() {
		return place.frame(0, lift() + FEET * unit, 0).rotateY(-turned()).rotateX(bowed()).scale(unit * headThere());
	}

	/** What there is to see while everything else stands still. */
	private void eyes(Draw d) {
		double k = open() * (1 - ramp(t, length, length + 1.0));
		if (k <= 0) {
			return;
		}
		double flash = ramp(t, STOP - .04, STOP + .02) * (1 - ramp(t, STOP + .06, BURST + .1));
		double gaze = open() * (1 - ramp(t, BURST, BURST + .25));
		d.lamp(place.at(0, 1.4, place.front - 2.2), 5, GOLD.times(.30 * gaze));
		Matrix4d face = face();
		for (int i = -1; i <= 1; i += 2) {
			Vector3d p = face.transformPosition(new Vector3d(i * 2, .5, 4.35));
			Vec3 eye = new Vec3(p.x, p.y, p.z);
			d.glow(eye, .095 + .05 * flash, HOT.fade(k), 1);
			d.glow(eye, .28 + .2 * flash, GOLD.times(.14).fade(k), 0);
			// Its look falls on whoever has come in.
			List<Vec3> look = new ArrayList<>();
			for (int j = 0; j <= 6; j++) {
				look.add(Maths.mix(eye, place.at(i * .9, .9, place.front - .5), j / 6.0));
			}
			d.ribbon(look, u -> .03 + .34 * u, u -> GOLD.fade(.26 * gaze * (1 - u * .75)), Style.MIST, 3, 1, i);
		}
		d.lamp(place.at(0, lift() + FEET * unit, 1.6), 7, HOT.times(.16 * k * (1 + flash)));
	}

	// ---- what is built up ----

	@Override
	void build(Things things, double t, double there) {
		cornerPillars(things, t, there);
		hanging(things, t, there);
		windows(things, t, there);
		cracks(things, t, there);
		embers(things, t, there);
		if (t < length && t > COLUMN - .05) {
			lids(things);
			fires(things, t);
		}
	}

	/** How high a flame burns just now. */
	private double burning(Fire fire, double t, int n) {
		return ease(ramp(t, fire.lit, fire.lit + .2)) * (1 - .7 * hush(t)) * (1 + .10 * Math.sin(t * 9 + n * 3)) * (1 + .9 * ramp(t, BURST, BURST + .06) * (1 - ramp(t, BURST + .1, BURST + .8)));
	}

	private void cornerPillars(Things things, double t, double there) {
		for (int i = 0; i < 4; i++) {
			Fire fire = corners.get(i);
			double k = ease(ramp(t, fire.lit - .45, fire.lit)) * there;
			if (k <= 0) {
				continue;
			}
			Matrix4d m = place.frame(fire.x, -fire.y * (1 - k), fire.z);
			things.block(SMOOTH, m, 1.5, .4, 1.5);
			for (int y = 0; y < 3; y++) {
				things.block(y == 1 ? CARVED : BRICKS, new Matrix4d(m).translate(0, .4 + y * .9, 0), 1.0 - y * .05, .9, 1.0 - y * .05);
			}
			things.block(SMOOTH, new Matrix4d(m).translate(0, 3.1, 0), 1.35, .3, 1.35);
			for (int side = 0; side < 4; side++) {
				things.block(BASALT, new Matrix4d(m).translate(0, 3.3, 0).rotateY(side * Math.PI / 2).translate(0, 0, .58), 1.35, .45, .2);
			}
			things.bright(MAGMA, new Matrix4d(m).translate(0, 3.35, 0), 1.0, .28, 1.0);
			if (t > fire.lit) {
				double leaves = 0;
				for (int n = i; n < RODS; n += 4) {
					leaves = Math.max(leaves, ramp(t, shot(n) - .05, shot(n)) * (1 - ramp(t, shot(n) + .05, shot(n) + .4)));
				}
				things.bright(FIRE, new Matrix4d(m).translate(0, 3.6, 0), 1.05, 1.25 * burning(fire, t, i) * (1 + .7 * leaves) * there, 1.05);
			}
		}
	}

	/** Bowls of fire on chains along both sides. */
	private void hanging(Things things, double t, double there) {
		for (int i = 0; i < bowls.size(); i++) {
			Fire fire = bowls.get(i);
			double k = ease(ramp(t, fire.lit - .8, fire.lit - .1)) * there;
			if (k <= 0) {
				continue;
			}
			// They are let down from the ceiling and swing until they come to rest.
			double swing = .22 * Math.exp(-Math.max(0, t - fire.lit) * .9) + .02 + .16 * ramp(t, BURST, BURST + .1) * Math.exp(-Math.max(0, t - BURST) * .8);
			double long_ = place.top - fire.y;
			Matrix4d m = place.frame(fire.x, place.top + long_ * (1 - k), fire.z).rotateX(swing * Math.sin(t * 2.7 + i * 1.7)).rotateZ(swing * .6 * Math.cos(t * 2.3 + i));
			for (int y = 0; y < 3; y++) {
				things.block(CHAIN, new Matrix4d(m).translate(0, -(y + 1) * (long_ - .5) / 3, 0), 1, (long_ - .5) / 3, 1);
			}
			Matrix4d bowl = new Matrix4d(m).translate(0, -long_, 0);
			things.block(SMOOTH, new Matrix4d(bowl).translate(0, -.22, 0), .7, .16, .7);
			things.bright(MAGMA, new Matrix4d(bowl).translate(0, -.08, 0), .8, .14, .8);
			for (int side = 0; side < 4; side++) {
				things.block(STONE, new Matrix4d(bowl).rotateY(side * Math.PI / 2).translate(0, -.12, .43), .98, .30, .12);
				things.block(FENCE, new Matrix4d(bowl).rotateY(side * Math.PI / 2 + Math.PI / 4).translate(0, .06, .56).rotateX(-.86), .28, .74, .28);
			}
			if (t > fire.lit) {
				things.bright(FIRE, new Matrix4d(bowl).translate(0, .02, 0), .78, .95 * burning(fire, t, i + 4) * there, .78);
			}
		}
	}

	/** Barred openings, with the glow of the lava behind them. */
	private void windows(Things things, double t, double there) {
		double midX = (place.left + place.rightWall) / 2;
		double midZ = (place.back + place.front) / 2;
		for (int i = 0; i < 8; i++) {
			int wall = i / 2;
			double off = (wall < 2 ? place.front - place.back : place.rightWall - place.left) * (i % 2 == 0 ? -.27 : .27);
			double x = wall == 0 ? place.left : wall == 1 ? place.rightWall : midX + off;
			double z = wall == 2 ? place.back : wall == 3 ? place.front : midZ + off;
			double k = ease(ramp(t, .5 + i * .09, 1.2 + i * .09)) * there;
			if (k <= 0) {
				continue;
			}
			Matrix4d m = place.frame(x, 1.5, z).rotateY(new double[] {Math.PI / 2, -Math.PI / 2, 0, Math.PI}[wall]);
			double wide = 1.7;
			double high = 2.3 * k;
			things.bright(MAGMA, new Matrix4d(m).translate(-wide / 4, 0, .02), wide / 2, high, .04);
			things.bright(MAGMA, new Matrix4d(m).translate(wide / 4, 0, .02), wide / 2, high, .04);
			for (int bar = -1; bar <= 1; bar++) {
				things.block(FENCE, new Matrix4d(m).translate(bar * .48, 0, .16), .62, high, .62);
			}
			things.block(SMOOTH, new Matrix4d(m).translate(0, -.24, .16), wide + .5, .28, .34);
			things.block(CARVED, new Matrix4d(m).translate(0, high - .02, .14), wide + .5, .34, .30);
			for (int side = -1; side <= 1; side += 2) {
				things.block(BRICKS, new Matrix4d(m).translate(side * (wide / 2 + .11), 0, .13), .26, high, .27);
			}
		}
	}

	/** Cracks in the walls that glow from behind. */
	private void cracks(Things things, double t, double there) {
		for (int i = 0; i < 12; i++) {
			int wall = i % 4;
			double from = wall < 2 ? place.back : place.left;
			double to = wall < 2 ? place.front : place.rightWall;
			// Between the doors, the windows and the corners.
			double u = lerp(from, to, new double[] {.13, .37, .87}[i / 4]) + (hash(i * 3.1) - .5) * .8;
			double x = wall == 0 ? place.left : wall == 1 ? place.rightWall : 0;
			double z = wall == 2 ? place.back : wall == 3 ? place.front : 0;
			Matrix4d m = (wall < 2 ? place.frame(x, .2, u) : place.frame(u, .2, z)).rotateY(new double[] {Math.PI / 2, -Math.PI / 2, 0, Math.PI}[wall]);
			double grown = ramp(t, .5 + hash(i * 2.3) * .9, 1.6 + hash(i * 2.3) * 1.4) * 7;
			double pulse = (.8 + .25 * Math.sin(t * 1.7 + i)) * (1 - .6 * hush(t)) * there;
			double off = 0;
			for (int part = 0; part < 7 && part < grown; part++) {
				// Never far to one side, or it would run into the windows.
				double side = Math.abs(off) > .12 ? Math.signum(off) : hash(i * 11 + part * 2.7) < .5 ? 1 : -1;
				double bend = side * (.12 + hash(i * 7 + part * 1.3) * .95);
				double long_ = (.55 + hash(i * 5 + part * 2.9) * .5) * Math.min(1, grown - part);
				double wide = (.15 - part * .014) * pulse;
				off -= Math.sin(bend) * long_;
				m.rotateZ(bend);
				things.bright(GLOW, m, wide, long_ + .04, .05);
				if (part % 3 == 1) {
					things.bright(MAGMA, new Matrix4d(m).translate(0, long_ * .5, 0).rotateZ(-bend * 1.9), wide * .7, long_ * .8, .04);
				}
				m.translate(0, long_, 0).rotateZ(-bend);
			}
		}
	}

	/** Embers that rise along the walls as long as the room is the watcher's. */
	private void embers(Things things, double t, double there) {
		double k = ramp(t, .8, 1.8) * there;
		// They hang still as well while it looks.
		double now = t < STOP ? t : t < BURST ? STOP : t - (BURST - STOP);
		for (int i = 0; i < 40 && k > 0; i++) {
			double u = (now * (.16 + hash(i * 2.1) * .16) + hash(i * 1.7)) % 1;
			double off = .2 + hash(i * 3.7) * 1.1;
			double along = hash(i * 5.3);
			double x = i % 4 == 0 ? place.left + off : i % 4 == 1 ? place.rightWall - off : lerp(place.left, place.rightWall, along);
			double z = i % 4 == 2 ? place.back + off : i % 4 == 3 ? place.front - off : lerp(place.back, place.front, along);
			double size = (.035 + hash(i * 9.1) * .035) * k * Math.min(1, Math.min(u * 10, (1 - u) * 3));
			things.bright(i % 3 == 0 ? SKIN : GLOW, place.frame(x + Math.sin(now * 2 + i) * .18, .1 + u * place.top * .85, z + Math.cos(now * 1.6 + i) * .18).rotateY(now * 2 + i).rotateX(now + i),
					size, size, size);
		}
	}

	/** Its eyelids: skin over the eyes, with a dark line where they are shut. */
	private void lids(Things things) {
		double shut = 1 - open();
		if (shut <= 0 || headThere() < .05) {
			return;
		}
		for (int i = -1; i <= 1; i += 2) {
			Matrix4d lid = face().translate(i * 2, 1.05 - 1.1 * shut, 4.08);
			things.bright(SKIN, lid, 2.1, 1.1 * shut, .16);
			things.bright(LASH, new Matrix4d(lid).translate(0, -.02, .02), 2.1, .42, .18);
		}
	}

	/** The game's own fire: the pillar, and the ring of flames that runs outwards when it bursts. */
	private void fires(Things things, double t) {
		double k = ease(ramp(t, COLUMN - .05, COLUMN + .15)) * (1 - .25 * ease(ramp(t, SINK, SINK + .5))) * (1 - .75 * hush(t)) * (1 - ramp(t, BURST, BURST + .08));
		if (k > .02) {
			double part = place.top / 4;
			double up = ease(ramp(t, COLUMN - .05, COLUMN + .14)) * lerp(4, .55, ease(ramp(t, SINK, SINK + .4)));
			for (int y = 0; y < up; y++) {
				double wide = (1.5 + y * .12) * k;
				things.bright(FIRE, place.frame(0, y * part * .9, 0).rotateY(t * 2 + y * .8), wide, part * 1.25 * Math.min(1, up - y) * (.4 + .6 * k), wide);
			}
		}
		double u = ramp(t, BURST, BURST + .7);
		if (u > 0 && u < 1) {
			double far = .9 + out3(u) * 8.6;
			for (int i = 0; i < 30; i++) {
				double h = i * Maths.TAU / 30;
				double x = Math.cos(h) * far;
				double z = Math.sin(h) * far;
				if (x > place.left + .3 && x < place.rightWall - .3 && z > place.back + .3 && z < place.front - .3) {
					double size = (1 - u) * (.95 + hash(i) * .5);
					things.bright(FIRE, place.frame(x, 0, z).rotateY(-h + Math.PI / 2), 1.0 * Math.min(1, size * 1.6), 1.1 * size, .8 * size);
				}
			}
		}
	}
}
