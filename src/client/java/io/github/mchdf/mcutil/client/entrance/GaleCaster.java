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
import io.github.mchdf.mcutil.client.fx.Maths;
import io.github.mchdf.mcutil.client.fx.Post;
import io.github.mchdf.mcutil.client.fx.Scene;
import io.github.mchdf.mcutil.client.fx.Style;
import io.github.mchdf.mcutil.client.sound.Clip;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.WeatheringCopper.WeatherState;
import net.minecraft.world.level.block.WeatheringCopperCollection;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4d;

/**
 * 회오리 술사: a draught blows through the room and turns it into a trial chamber. A whirlwind comes down from the ceiling and
 * wanders towards the middle, tearing blocks out of the walls. It is the breeze's own wind, only far too large; when it has
 * drawn together all of them fly back to where they belong.
 */
final class GaleCaster extends Entrance {
	private static final BlockState BRICKS = Blocks.TUFF_BRICKS.defaultBlockState();
	private static final BlockState CARVED = Blocks.CHISELED_TUFF_BRICKS.defaultBlockState();
	private static final BlockState FACE = Blocks.CHISELED_TUFF.defaultBlockState();
	private static final BlockState SMOOTH = Blocks.POLISHED_TUFF.defaultBlockState();
	private static final BlockState TUFF = Blocks.TUFF.defaultBlockState();
	private static final BlockState DARK = Blocks.CONCRETE.pick(DyeColor.BLACK).defaultBlockState();
	private static final Light WIND = Light.of(0xC9DCFF, 1.5);
	private static final Light PALE = Light.of(0xEAF3FF, 3);
	private static final Light DEEP = Light.of(0x7F9CF0, 1.3);
	private static final Light DUST = Light.of(0xC4CCDA, .15);
	private static final Light HAZE = Light.of(0xB4C0D6, .06);

	private static final double DOWN = .7;
	private static final double LANDED = 1.35;
	private static final double WANDER = 1.25;
	private static final double TIGHT = 3.05;
	private static final double BURST = 3.8;
	private static final double CROUCH = 4.65;
	private static final double LEAP = 4.98;
	private static final double BLAST = 5.88;
	/** How high it hovers, and how high it leaps. */
	private static final double HOVER = .55;
	private static final double HIGH = 3.0;
	/** The breeze's wind as the game draws it, of a boss's size, is this high. Drawn out it fills the room. */
	private static final double USUAL = 1.97;
	private static final int TORN = 34;

	/** A block that the whirlwind tears out of the wall: where it belongs, which side it shows, and when it goes and is back. */
	private record Torn(BlockState block, double x, double y, double z, double outX, double outZ, double goes, double back, int n) {
	}

	private final List<Torn> torn = new ArrayList<>();

	GaleCaster() {
		super(6.5, 2.2);
	}

	private static BlockState copper(WeatheringCopperCollection<Block> kind, double n) {
		WeatherState[] ages = WeatherState.values();
		return kind.waxed().pick(ages[(int) (clamp(n, 0, .999) * ages.length)]).defaultBlockState();
	}

	/** How far the copper has weathered at a place: whole stretches of it alike, from the left to the right. */
	private static double age(double x, double z, double n) {
		return clamp(noise(x * .16 + z * .11 + 31) * 1.1 - .05 + (n - .5) * .22, 0, .999);
	}

	@Override
	void terrain() {
		// Its storm cuts gusts and spirits of the winds into the floor when it bursts.
		inlay = new Inlay("gale_caster", terrain, BURST - .05, 11, 0, 0);
		List<Torn> loose = new ArrayList<>();
		terrain.turn(cell -> {
			double edge = Math.min(Math.min(cell.x() - place.left, place.rightWall - cell.x()), Math.min(cell.z() - place.back, place.front - cell.z()));
			if (cell.floor()) {
				double far = Math.max(Math.abs(cell.x()), Math.abs(cell.z()));
				return edge < 1 ? copper(Blocks.CUT_COPPER, .3) : edge < 2 ? SMOOTH : far > 2.6 && far < 3.6 ? cell.n() < .3 ? CARVED : SMOOTH
						: cell.n() < .12 ? TUFF : cell.n() < .2 ? SMOOTH : BRICKS;
			}
			if (cell.ceiling()) {
				return Math.floorMod((int) Math.round(cell.x()), 4) == 2 ? copper(Blocks.CUT_COPPER, age(cell.x(), cell.z(), cell.n())) : cell.n() < .2 ? SMOOTH : BRICKS;
			}
			double along = cell.z() < place.back || cell.z() > place.front ? cell.x() : cell.z();
			boolean pillar = Math.floorMod((int) Math.round(along), 5) == 0 && Math.abs(along) > 1;
			BlockState block = switch (cell.row()) {
				case 0 -> SMOOTH;
				case 1 -> pillar ? copper(Blocks.CUT_COPPER, age(cell.x(), cell.z(), cell.n())) : cell.n() < .16 ? FACE : BRICKS;
				case 5 -> copper(pillar ? Blocks.CHISELED_COPPER : Blocks.CUT_COPPER, age(cell.x(), cell.z(), cell.n()));
				default -> pillar ? copper(cell.row() == 3 ? Blocks.CHISELED_COPPER : Blocks.CUT_COPPER, age(cell.x(), cell.z(), cell.n()))
						: cell.n() < .12 ? CARVED : cell.n() < .2 ? copper(Blocks.COPPER_BLOCK, age(cell.x(), cell.z(), cell.n())) : BRICKS;
			};
			if (cell.row() >= 2 && cell.row() <= 5) {
				Vec3 out = cell.out().getUnitVec3();
				loose.add(new Torn(block, cell.x(), cell.y(), cell.z(), out.x * place.right.getStepX() + out.z * place.right.getStepZ(),
						out.x * place.ahead.getStepX() + out.z * place.ahead.getStepZ(), 0, 0, (int) (cell.other(6) * 1e6)));
			}
			return block;
		}, this::turned);
		// The same ones for everybody, and in the order in which the whirlwind comes by.
		loose.sort(Comparator.comparingInt(Torn::n));
		for (int i = 0; i < Math.min(TORN, loose.size()); i++) {
			Torn one = loose.get(i);
			double goes = Math.max(lerp(LANDED, TIGHT - .55, i / (double) TORN), blown(one.z) + .7);
			torn.add(new Torn(one.block, one.x, one.y, one.z, one.outX, one.outZ, goes, BURST + .42 + hash(i * 3.7) * .3, i));
		}
	}

	/** The blast at the end runs through the lines once more. */
	@Override
	void cues(double[] cues, double t) {
		cues[6] = Math.max(0, t - BLAST) * 13;
		cues[7] = ramp(t, BLAST, BLAST + .05) * (1 - ramp(t, BLAST + .3, BLAST + 1.8));
	}

	/** The draught turns the room from the doorway to the back, unlike any other. */
	private double turned(Cell cell) {
		return blown(cell.z()) + cell.other(1) * .3 + (cell.wall() ? cell.row() * .04 : cell.ceiling() ? .2 : 0);
	}

	private double blown(double z) {
		return .12 + (place.front - z) / 13;
	}

	/** Where the whirlwind is: down in one corner, past the other and round into the middle. */
	private Vec3 whirl(double t) {
		double u = ease(ramp(t, WANDER, BURST - .35));
		double v = 1 - u;
		double x = v * v * v * place.left * .5 + 3 * v * v * u * place.rightWall * .25 + 3 * v * u * u * place.rightWall * .85;
		double z = v * v * v * place.back * .62 + 3 * v * v * u * place.back * .95 + 3 * v * u * u * place.back * .10;
		return new Vec3(x, 0, z);
	}

	/** How far it has turned: faster and faster, until it bursts. */
	private static double spun(double t) {
		double u = Math.min(t, BURST) - DOWN;
		return u <= 0 ? 0 : 3.2 * u + 1.35 * u * u;
	}

	/** 1 while it is a whirlwind as high as the room, 0 when it is only the breeze's own wind. */
	private static double large(double t) {
		return 1 - ease(ramp(t, TIGHT, BURST - .05));
	}

	private double wide(double y, double t) {
		double k = large(t);
		return lerp(.75, .42 + Math.pow(clamp(y / place.top), 1.1) * 2.1, k);
	}

	@Override
	void play(Scene s, double dt) {
		sounds(s);
		draught(s, dt);
		Vec3 at = whirl(t);
		double leap = ramp(t, LEAP, BLAST);
		double y = t < LANDED ? (place.top + .3) * (1 - ease(ramp(t, DOWN, LANDED)))
				: HOVER * way(BURST - .5, BURST) * (1 - way(CROUCH, LEAP)) + (leap < 1 ? 4 * HIGH * leap * (1 - leap) : 0) + (during(BURST, CROUCH) ? .07 * Math.sin((t - BURST) * 7) : 0);
		stand(s, at.x, y, at.z, leap > 0 && leap < 1 ? Maths.TAU * ease(leap) : 0);
		breeze(s, leap);
		if (t < DOWN) {
			gone(s);
		}
		if (during(LANDED - .1, BURST)) {
			foot(s, dt, at);
		}
		if (at(BURST)) {
			bursts(s);
		}
		if (at(LEAP)) {
			Vec3 foot = place.at(0, .1, 0);
			s.wave(foot, 3.4, WIND.times(.3)).life(.45).bend(.04);
			s.burst(foot, 26, Burst.of(DUST).kind(Burst.Kind.SMOKE).speed(4).up(.4).from(.3).life(.9).size(.45).drag(3).gravity(0).dark(.7));
		}
		if (at(BLAST)) {
			blast(s);
		}
	}

	/** Nothing but its wind at first, as high as the room; then head and rods grow in it, spinning along until it bursts. */
	private void breeze(Scene s, double leap) {
		double k = large(t);
		double there = ease(ramp(t, TIGHT - .45, TIGHT + .2));
		double tall = place.top / USUAL;
		double crouch = way(CROUCH, LEAP - .04) * (1 - ramp(t, LEAP - .04, LEAP + .04));
		double stretch = ramp(t, LEAP, LEAP + .1) * (1 - ramp(t, LEAP + .15, LEAP + .5)) + .6 * ramp(leap, .75, .97) * (1 - ramp(t, BLAST - .02, BLAST + .02));
		double squash = ramp(t, BLAST - .02, BLAST + .05) * (1 - way(BLAST + .16, length - .1));
		double low = crouch + squash;
		double pop = ramp(t, BURST, BURST + .05) * (1 - way(BURST + .08, BURST + .45));
		double look = way(BURST + .2, BURST + .34) * -.62 + way(BURST + .46, BURST + .62) * 1.14 - way(CROUCH - .1, CROUCH + .05) * .52;
		// Its rods and its wind run faster as well; at the end they have gone round some whole times more, so nothing jumps.
		double more = 200 * (t < BURST ? .8 * Math.pow(ramp(t, 0, BURST), 1.6) : .8 + .2 * way(BURST, length));
		// The room's lamps would make its wind yellow; it has a light of its own until the fight begins.
		int light = (int) Math.round(12 * (1 - ramp(t, BLAST + .1, length)));
		move(s, 0, 0, state -> {
			state.ageInTicks += (float) more;
			state.lightCoords = LightCoordsUtil.max(state.lightCoords, LightCoordsUtil.pack(light, light));
		}, limbs -> {
			double broad = lerp(1, 2.5, k) * (1 + .32 * low - .18 * stretch + .35 * pop);
			limbs.size("wind_bottom", broad, lerp(1, tall, k) * (1 - .34 * low + .35 * stretch), broad);
			limbs.turn("wind_bottom", 0, -spun(t) * .5, 0);
			limbs.turn("wind_mid", 0, -spun(t) * .3, 0).move("wind_mid", Math.sin(t * 5) * .9 * k, 0, Math.cos(t * 4.2) * .9 * k);
			limbs.turn("wind_top", 0, -spun(t) * .2, 0).move("wind_top", Math.sin(t * 5 - 1.2) * 1.3 * k, 0, Math.cos(t * 4.2 - 1.2) * 1.3 * k);
			limbs.size("head", there, there, there).size("rods", there, there, there);
			limbs.turn("head", .42 * crouch - .40 * stretch + .30 * squash - .2 * pop, t < BURST ? (t - BURST) * 15 : look, 0);
			limbs.move("body", 0, 6 * crouch + 7 * squash - 5 * stretch - 3 * pop, 0);
		});
	}

	private void sounds(Scene s) {
		if (at(.03)) {
			s.sound(place.at(0, 2, place.front - 1), Clip.BREEZE, .6, .55);
			s.sound(place.at(0, 3, -2), Clip.RIPTIDE, .28, .5);
			for (double w = .1; w < 1.7; w += .2) {
				s.cue(w, () -> s.sound(place.at(rnd(-8, 8), rnd(0, 6), lerp(place.front, place.back, ramp(t, 0, 1.6))), Clip.ROCK_PLACE, rnd(.25, .4), rnd(.6, .8)));
			}
			s.cue(.45, () -> s.sound(place.at(place.left, 4, 0), Clip.IRON_TRAPDOOR, .3, .55));
			s.cue(.72, () -> s.sound(place.at(place.rightWall, 4, -3), Clip.IRON_TRAPDOOR, .3, .6));
		}
		if (at(DOWN)) {
			s.sound(place.at(whirl(t).x, 5, whirl(t).z), Clip.UPDRAFT, .7, .5);
			s.sound(place.at(whirl(t).x, 5, whirl(t).z), Clip.SAIL, .6, .5);
		}
		for (double w = LANDED; w < BURST - .5; w += .43) {
			if (at(w)) {
				Vec3 at = whirl(t);
				s.sound(place.at(at.x, 1.5, at.z), Clip.BREEZE, .55, rnd(.55, .7));
				s.sound(place.at(at.x, 3, at.z), Clip.FLAP, .35, rnd(.8, 1));
			}
		}
		for (Torn one : torn) {
			if (at(one.goes)) {
				Vec3 at = place.at(one.x + one.outX * .6, one.y, one.z + one.outZ * .6);
				s.sound(at, one.n % 3 == 0 ? Clip.IRON_TRAPDOOR : Clip.ROCK, rnd(.22, .34), rnd(.55, .75));
				crumbs(one.block, at, 6, .3, 1.2, place.way(one.outX * 2, 0, one.outZ * 2));
			}
			if (at(one.back)) {
				Vec3 at = place.at(one.x + one.outX * .55, one.y, one.z + one.outZ * .55);
				s.sound(at, one.n % 3 == 0 ? Clip.IRON_HIT : Clip.ROCK_PLACE, rnd(.25, .4), rnd(.55, .8));
				crumbs(one.block, at, 7, .3, 1.4, place.way(one.outX * 2, .4, one.outZ * 2));
				s.burst(at, 3, Burst.of(DUST).kind(Burst.Kind.SMOKE).speed(1.2).life(.8).size(.4).drag(3).gravity(0).dark(.7));
			}
		}
		if (at(BURST - Clip.INHALING)) {
			s.sound(place.at(0, 2, 0), Clip.INHALE, .75, 1);
		}
		if (at(BURST + .22)) {
			s.sound(place.at(0, 2, 0), Clip.BREEZE, .5, .9);
		}
		if (at(CROUCH + .05)) {
			s.sound(place.at(0, 1, 0), Clip.BREATH, .6, .6);
		}
		if (at(LEAP)) {
			s.sound(place.at(0, 1, 0), Clip.UPDRAFT, .8, .8);
		}
	}

	/** Dust that runs along the floor to the back and into the whirlwind. */
	private void draught(Scene s, double dt) {
		double k = ramp(t, .05, .3) * (1 - ramp(t, BURST - .5, BURST - .1));
		Vec3 at = whirl(t);
		for (int i = Maths.count(46 * k, dt); i > 0; i--) {
			double x = rnd(place.left, place.rightWall);
			double z = lerp(place.back, place.front, Math.pow(rnd(0, 1), .6));
			Vec3 way = place.way((at.x - x) * .35, 0, Math.min(-3, at.z - z)).normalize();
			s.burst(place.at(x, rnd(.1, .5), z), 1, Burst.of(HAZE).kind(Burst.Kind.SMOKE).towards(way, .12).speed(rnd(6, 10)).up(.3).life(1.2).size(.95).drag(.9).gravity(0).dark(.22));
			if (i % 2 == 0) {
				crumbs(TUFF, place.at(x, .15, z), 1, .2, .4, way.scale(6).add(0, 1.4, 0));
			}
		}
	}

	/** Where it touches the floor. */
	private void foot(Scene s, double dt, Vec3 at) {
		for (int i = Maths.count(54, dt); i > 0; i--) {
			double h = rnd(0, Maths.TAU);
			double r = rnd(.4, 1.3);
			Vec3 way = new Vec3(-Math.sin(h), .22, Math.cos(h));
			s.burst(place.at(at.x, .12, at.z).add(Math.cos(h) * r, 0, Math.sin(h) * r), 1,
					Burst.of(DUST).kind(Burst.Kind.SMOKE).towards(way, .15).speed(rnd(3, 5.5)).up(.8).life(.8).size(.42).drag(2.4).gravity(-1).dark(.8));
		}
		if (Maths.chance(5, dt)) {
			s.shake(.10);
		}
	}

	private void bursts(Scene s) {
		Vec3 at = place.at(0, 1.6, 0);
		s.sound(at, Clip.GUST, 1, .6);
		s.sound(at, Clip.SMASH_AIR, .7, .6);
		s.sound(at, Clip.SAIL, .7, .7);
		s.shake(.45);
		s.wave(at, 8, WIND.times(.30)).life(.6).bend(.07).facing(place.way(0, 0, 1));
		s.wave(place.at(0, .06, 0), 7, WIND.times(.16)).life(.7).bend(.03);
		s.burst(at, 60, Burst.of(PALE, WIND).speed(9).life(.6).size(.035).gravity(0).drag(2));
		for (int i = 0; i < 46; i++) {
			double h = i / 46.0 * Maths.TAU;
			Vec3 way = new Vec3(Math.cos(h), rnd(.05, .55), Math.sin(h));
			s.burst(at.add(way.x * .7, rnd(-1, .8), way.z * .7), 1, Burst.of(DUST).kind(Burst.Kind.SMOKE).towards(way, .12).speed(rnd(7, 12)).life(1.0).size(.6).drag(2.2).gravity(0).dark(.7));
		}
	}

	/** It comes down, and the wind runs over the floor to the walls. */
	private void blast(Scene s) {
		Vec3 at = place.at(0, .06, 0);
		s.sound(at, Clip.GUST, 1, .5);
		s.sound(at, Clip.SMASH, .6, .8);
		s.cue(.05, () -> s.sound(at, Clip.RIPTIDE, .5, .6));
		s.cue(.22, () -> s.sound(at, Clip.SWEEP, .5, .5));
		s.shake(.8);
		s.wave(at, 12, WIND.times(.26)).life(.95).bend(.06);
		s.later(.14, () -> s.wave(at, 9, DEEP.times(.14)).life(.8).bend(.03));
		for (int i = 0; i < 72; i++) {
			double h = i / 72.0 * Maths.TAU;
			// Not straight outwards but in a whirl.
			Vec3 way = new Vec3(Math.cos(h) - Math.sin(h) * .5, .05, Math.sin(h) + Math.cos(h) * .5);
			s.burst(at.add(Math.cos(h) * .8, .2, Math.sin(h) * .8), 2, Burst.of(DUST).kind(Burst.Kind.SMOKE).towards(way, .10).speed(rnd(8, 14)).life(1.3).size(.62).drag(1.7).gravity(0).dark(.75));
		}
		crumbs(TUFF, at, 40, .8, 6, new Vec3(0, 1.4, 0));
	}

	@Override
	public void draw(Scene s, Draw d, Post post) {
		double k = ramp(t, .1, 1.2) * (1 - ramp(t, BLAST + .3, length + after));
		post.tint(1.12, 1.22, 1.42, k * .8);
		streaks(d);
		Vec3 at = whirl(t);
		if (t < BURST) {
			double there = ease(ramp(t, DOWN, LANDED));
			funnel(d, at, place.top * (1 - there), ramp(t, DOWN, DOWN + .3));
			d.lamp(place.at(at.x, lerp(place.top - 1, 2.6, there), at.z), 10, WIND.times(.34 * there * (1 + ramp(t, TIGHT, BURST))));
		}
		double seen = ramp(t, TIGHT - .3, TIGHT + .4) * (1 - ramp(t, length, length + 1.6));
		shine(s, d, WIND, .36 * seen, 0);
		double hit = ramp(t, BURST - .03, BURST) * (1 - ramp(t, BURST, BURST + .4));
		if (hit > 0) {
			d.glow(place.at(0, 1.8, 0), 3.4, PALE.times(.35).fade(hit), 0);
		}
		leaping(d);
		blastArcs(d);
	}

	/** Lines of wind that run through the room to the back, later into the whirlwind. */
	private void streaks(Draw d) {
		for (int i = 0; i < 20; i++) {
			double began = .02 + hash(i * 1.7) * 2.3;
			double u = (t - began) / .75;
			if (u <= 0 || u >= 1) {
				continue;
			}
			double x = lerp(place.left + 1, place.rightWall - 1, hash(i * 3.3));
			double y = .4 + hash(i * 5.1) * 3.4;
			Vec3 to = whirl(t);
			List<Vec3> points = new ArrayList<>();
			for (int j = 0; j <= 10; j++) {
				double v = clamp(u * 1.35 - .35 + j * .035);
				double bend = began < DOWN ? 0 : ease(v);
				points.add(place.at(lerp(x, to.x, bend) + Math.sin(v * 7 + i) * .25, y + Math.sin(v * 9 + i * 2) * .18, lerp(place.front, began < DOWN ? place.back : to.z, v)));
			}
			d.ribbon(points, q -> .045, q -> WIND.fade(.8 * Math.sin(u * Math.PI) * Math.sin(q * Math.PI)), Style.SWEEP, 4, .1, i);
		}
	}

	/** The light in the whirlwind, from {@code low} up to the ceiling. */
	private void funnel(Draw d, Vec3 at, double low, double k) {
		double tight = 1 - large(t);
		double top = lerp(place.top, 2.7, tight);
		double turn = spun(t);
		for (int i = 0; i < 16; i++) {
			double from = hash(i * 2.7) * .72;
			double faster = 1.1 + hash(i * 4.3) * .5;
			List<Vec3> points = new ArrayList<>();
			for (int j = 0; j <= 14; j++) {
				double y = lerp(low, top, clamp(from + j * .020));
				double r = wide(y, t) * (.92 + hash(i * 6.1) * .30);
				double h = turn * faster + i * 2.4 + j * .15;
				double lean = Math.sin(t * 5 - y * .4) * .10 * y * (1 - tight);
				points.add(place.at(at.x + lean + Math.cos(h) * r, y, at.z + Math.sin(h) * r));
			}
			double wide = i % 3 == 0 ? .16 : .06;
			Light c = i % 4 == 0 ? PALE.times(.6) : WIND;
			d.ribbon(points, q -> wide * Math.sin(q * Math.PI), q -> c.fade(.75 * k * q), Style.SWEEP, 5, .1, i);
		}
	}

	/** A twist of wind that it draws up after itself. */
	private void leaping(Draw d) {
		double u = ramp(t, LEAP, BLAST);
		double k = Math.sin(clamp(u * 1.15) * Math.PI);
		if (u <= 0 || k <= 0) {
			return;
		}
		double top = 4 * HIGH * u * (1 - u) + .4;
		for (int i = 0; i < 5; i++) {
			List<Vec3> points = new ArrayList<>();
			for (int j = 0; j <= 16; j++) {
				double h = -t * 13 + i * Maths.TAU / 5 + j * .32;
				double r = .28 + j * .035;
				points.add(place.at(Math.cos(h) * r, top * j / 16 + .05, Math.sin(h) * r));
			}
			d.ribbon(points, q -> .07, q -> WIND.fade(.9 * k * q), Style.SWEEP, 4, .1, i);
		}
	}

	/** Bows of wind that race outwards over the floor. */
	private void blastArcs(Draw d) {
		double u = ramp(t, BLAST, BLAST + .9);
		if (u <= 0 || u >= 1) {
			return;
		}
		for (int i = 0; i < 9; i++) {
			double r = 1 + out3(u) * (6 + hash(i * 3.1) * 5);
			double h = i * Maths.TAU / 9 * 2 + u * 1.6;
			List<Vec3> points = new ArrayList<>();
			for (int j = 0; j <= 12; j++) {
				points.add(place.at(Math.cos(h + j * .07) * r, .25 + hash(i) * .7, Math.sin(h + j * .07) * r));
			}
			d.ribbon(points, q -> .10 * Math.sin(q * Math.PI), q -> PALE.fade(.6 * (1 - u) * Math.sin(q * Math.PI)), Style.SWEEP, 5, .1, i);
		}
	}

	@Override
	void build(Things things, double t, double there) {
		for (Torn one : torn) {
			fly(things, one, t);
		}
		chips(things, t);
		vents(things, t, there);
		chains(things, t, there);
		corners(things, t, there);
	}

	/** Out of the wall, round and round in the whirlwind, and back into its gap. */
	private void fly(Things things, Torn one, double t) {
		if (t < one.goes || t > one.back) {
			return;
		}
		// The gap it leaves.
		things.block(DARK, place.frame(one.x + one.outX * .014, one.y - .49, one.z + one.outZ * .014), .98, .98, .98);
		double out = t < BURST ? ease(ramp(t, one.goes, one.goes + .85)) : 1 - Math.pow(ramp(t, BURST, one.back), .85);
		Vec3 in = round(one, Math.min(t, BURST));
		// First straight out of the wall, whichever way it is to go then.
		double pulled = Math.sin(out * Math.PI) * 1.2;
		double x = lerp(one.x, in.x, out) + one.outX * pulled;
		double y = lerp(one.y, in.y, out) + (t < BURST ? 0 : Math.sin(out * Math.PI) * 1.1);
		double z = lerp(one.z, in.z, out) + one.outZ * pulled;
		// Small enough in the end not to hide what spins there.
		double size = lerp(1, t < BURST ? lerp(.62, .40, 1 - large(t)) : .40, out);
		double turn = (t < BURST ? t - one.goes : (BURST - one.goes) * out) * (2.2 + hash(one.n * 2.1) * 3) * ramp(out, 0, .4);
		Vec3 p = place.at(x, Math.min(y, place.top - .5), z);
		things.block(one.block, new Matrix4d().translate(p.x, p.y, p.z).rotateY(turn).rotateX(turn * .7).scale(size * .995).translate(-.5, -.5, -.5));
	}

	private Vec3 round(Torn one, double t) {
		Vec3 at = whirl(t);
		double tight = 1 - large(t);
		double y = lerp(.9 + hash(one.n * 1.9) * (place.top - 1.8), .4 + hash(one.n * 1.9) * 2.9, tight);
		double r = wide(y, t) + lerp(.35, .60, tight) + hash(one.n * 5.7) * .7;
		double h = spun(t) * (.85 + hash(one.n * 7.7) * .3) + one.n * 2.4;
		return new Vec3(at.x + Math.cos(h) * r, y + Math.sin(t * 6 + one.n) * .12, at.z + Math.sin(h) * r);
	}

	/** Small loose bits that tumble over the floor with the draught. */
	private void chips(Things things, double t) {
		for (int i = 0; i < 26; i++) {
			double began = .05 + hash(i * 2.2) * 1.5;
			double u = (t - began) / (1.0 + hash(i * 1.2) * .5);
			if (u <= 0 || u >= 1) {
				continue;
			}
			double z = lerp(lerp(0, place.front - .5, hash(i * 3.9)), place.back + 1, u * u * .6 + u * .4);
			double y = .06 + Math.abs(Math.sin(u * 9 + i)) * (.15 + hash(i) * .5) * (1 - u * .4);
			double size = (.07 + hash(i * 7.1) * .11) * Math.min(1, Math.min(u, 1 - u) * 8);
			things.block(i % 4 == 0 ? copper(Blocks.CUT_COPPER, hash(i * 9.1)) : TUFF, place.frame(lerp(place.left + 1, place.rightWall - 1, hash(i * 4.7)) + Math.sin(u * 5 + i) * .3, y, z)
					.rotateX(-u * 16).rotateZ(u * 7 + i), size, size, size);
		}
	}

	/** Shafts behind copper grates, two in every wall on both sides of the doors. */
	private void vents(Things things, double t, double there) {
		double midX = (place.left + place.rightWall) / 2;
		double midZ = (place.back + place.front) / 2;
		for (int i = 0; i < 8; i++) {
			int wall = i / 2;
			double off = (wall < 2 ? place.front - place.back : place.rightWall - place.left) * (i % 2 == 0 ? -.27 : .27);
			double x = wall == 0 ? place.left : wall == 1 ? place.rightWall : midX + off;
			double z = wall == 2 ? place.back : wall == 3 ? place.front : midZ + off;
			double k = ease(ramp(t, blown(z) + .5, blown(z) + 1.0)) * there;
			if (k <= 0) {
				continue;
			}
			double age = hash(i * 1.37 + .4);
			Matrix4d m = place.frame(x, 2.1, z).rotateY(new double[] {Math.PI / 2, -Math.PI / 2, 0, Math.PI}[wall]);
			double wide = 2.4 * k;
			double high = 1.8;
			things.block(DARK, new Matrix4d(m).translate(0, 0, .02), wide, high, .04);
			// They rattle in the wind.
			double wind = ramp(t, .8, 1.4) * (1 - ramp(t, BURST, BURST + .5)) + ramp(t, BLAST, BLAST + .05) * (1 - ramp(t, BLAST + .2, BLAST + .9));
			for (int p = 0; p < 4; p++) {
				things.block(copper(Blocks.COPPER_GRATE, age), new Matrix4d(m).translate((p % 2 - .5) * wide / 2, p / 2 * high / 2, .10 + Math.sin(t * 47 + i * 3) * .012 * wind),
						wide / 2, high / 2, .07);
			}
			BlockState frame = copper(Blocks.CUT_COPPER, age);
			things.block(frame, new Matrix4d(m).translate(0, -.18, .09), wide + .36, .2, .2);
			things.block(frame, new Matrix4d(m).translate(0, high - .02, .09), wide + .36, .2, .2);
			for (int p = -1; p <= 1; p += 2) {
				things.block(frame, new Matrix4d(m).translate(p * (wide / 2 + .08), 0, .09), .2, high, .2);
			}
		}
	}

	/** How strongly the air moves at a moment: what hangs from the ceiling swings with it. */
	private static double gusts(double t) {
		return .05 + .30 * ramp(t, .2, .9) * (1 - ramp(t, BURST, BURST + 1.6)) + .35 * ramp(t, BURST, BURST + .1) * (1 - ramp(t, BURST + .1, BURST + 1.4))
				+ .45 * ramp(t, BLAST, BLAST + .12) * (1 - ramp(t, BLAST + .15, BLAST + 2.6));
	}

	/** Copper chains, away from the middle of the room. */
	private void chains(Things things, double t, double there) {
		for (int i = 0; i < 12; i++) {
			double k = ease(ramp(t, .4 + hash(i * 2.9) * .8, 1.2 + hash(i * 2.9) * .9)) * there;
			if (k <= 0) {
				continue;
			}
			double u = (i / 4 + .5) / 3;
			double off = 1.0 + hash(i * 6.7) * .9;
			double x = i % 4 == 0 ? place.left + off : i % 4 == 1 ? place.rightWall - off : lerp(place.left, place.rightWall, u) + .8;
			double z = i % 4 == 2 ? place.back + off : i % 4 == 3 ? place.front - off : lerp(place.back, place.front, u) + .8;
			// The draught holds them slanting to the back first.
			double slant = -.35 * ramp(t, .2, .9) * (1 - ramp(t, 1.6, 2.6));
			Matrix4d m = place.frame(x, place.top, z).rotateX(gusts(t) * Math.sin(t * 3.1 + i * 1.9) - slant).rotateZ(gusts(t) * .7 * Math.cos(t * 2.6 + i));
			int long_ = 1 + (int) (hash(i * 3.3) * 2.2);
			for (int y = 0; y < long_; y++) {
				things.block(copper(Blocks.COPPER_CHAIN, hash(i * 8.8)), new Matrix4d(m).translate(0, -(y + 1) * k, 0), 1, k, 1);
			}
			things.block(copper(Blocks.CUT_COPPER, hash(i * 8.8)), new Matrix4d(m).translate(0, -(long_ + .3) * k, 0), .34 * k, .34 * k, .34 * k);
		}
	}

	private void corners(Things things, double t, double there) {
		for (int i = 0; i < 4; i++) {
			double z = i < 2 ? place.back + .7 : place.front - .7;
			double k = ease(ramp(t, blown(z) + .1, blown(z) + 1.1)) * there;
			if (k <= 0) {
				continue;
			}
			Matrix4d m = place.frame(i % 2 == 0 ? place.left + .7 : place.rightWall - .7, -(place.top + .2) * (1 - k), z);
			double age = hash(i * 5.3 + 2);
			double high = (place.top - 1) / 5;
			things.block(SMOOTH, m, 1.3, .5, 1.3);
			for (int y = 0; y < 5; y++) {
				BlockState block = y == 1 ? copper(Blocks.CHISELED_COPPER, age) : y == 3 ? copper(Blocks.COPPER_BULB, age) : y == 2 ? copper(Blocks.CUT_COPPER, age) : CARVED;
				things.block(block, new Matrix4d(m).translate(0, .5 + y * high, 0), .96, high, .96);
			}
			things.block(SMOOTH, new Matrix4d(m).translate(0, place.top - .5, 0), 1.3, .5, 1.3);
		}
	}
}
