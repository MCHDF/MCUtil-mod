package io.github.mchdf.mcutil.client.entrance;

import static io.github.mchdf.mcutil.client.fx.Maths.clamp;
import static io.github.mchdf.mcutil.client.fx.Maths.ease;
import static io.github.mchdf.mcutil.client.fx.Maths.hash;
import static io.github.mchdf.mcutil.client.fx.Maths.lerp;
import static io.github.mchdf.mcutil.client.fx.Maths.noise;
import static io.github.mchdf.mcutil.client.fx.Maths.ramp;
import static io.github.mchdf.mcutil.client.fx.Maths.rnd;

import io.github.mchdf.mcutil.client.fx.Burst;
import io.github.mchdf.mcutil.client.fx.Draw;
import io.github.mchdf.mcutil.client.fx.Light;
import io.github.mchdf.mcutil.client.fx.Maths;
import io.github.mchdf.mcutil.client.fx.Post;
import io.github.mchdf.mcutil.client.fx.Scene;
import io.github.mchdf.mcutil.client.fx.Style;
import io.github.mchdf.mcutil.client.mixin.LivingEntityAccessor;
import io.github.mchdf.mcutil.client.sound.Clip;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4d;

/**
 * 늪의 사수: the room sinks into a drowned bog and murky water wells up. Something drifts through it in a slow curve like a
 * crocodile, only the top of its head above the water. It stops, looks, rises dripping, and shoots straight up into the
 * ceiling, from which spores come raining down.
 */
final class BogArcher extends Entrance {
	private static final BlockState MUD = Blocks.PACKED_MUD.defaultBlockState();
	private static final BlockState BRICKS = Blocks.MUD_BRICKS.defaultBlockState();
	private static final BlockState ROOTS = Blocks.MUDDY_MANGROVE_ROOTS.defaultBlockState();
	private static final BlockState DIRT = Blocks.ROOTED_DIRT.defaultBlockState();
	private static final BlockState EARTH = Blocks.COARSE_DIRT.defaultBlockState();
	private static final BlockState MOSS = Blocks.MOSS_BLOCK.defaultBlockState();
	private static final BlockState WOOD = Blocks.MANGROVE_WOOD.defaultBlockState();
	private static final BlockState LOG = Blocks.MANGROVE_LOG.defaultBlockState();
	private static final BlockState BROWN_CAP = Blocks.BROWN_MUSHROOM_BLOCK.defaultBlockState().setValue(BlockStateProperties.DOWN, false);
	private static final BlockState RED_CAP = Blocks.RED_MUSHROOM_BLOCK.defaultBlockState().setValue(BlockStateProperties.DOWN, false);
	private static final BlockState STEM = Blocks.MUSHROOM_STEM.defaultBlockState();
	private static final BlockState HANGING = Blocks.HANGING_ROOTS.defaultBlockState();
	private static final BlockState VINE = Blocks.CAVE_VINES_PLANT.defaultBlockState();
	private static final BlockState VINE_TIP = Blocks.CAVE_VINES.defaultBlockState();
	private static final BlockState REED = Blocks.SUGAR_CANE.defaultBlockState();
	private static final BlockState PAD = Blocks.LILY_PAD.defaultBlockState();
	private static final BlockState SMALL_BROWN = Blocks.BROWN_MUSHROOM.defaultBlockState();
	private static final BlockState SMALL_RED = Blocks.RED_MUSHROOM.defaultBlockState();
	private static final BlockState FEATHER = Blocks.WOOL.pick(DyeColor.WHITE).defaultBlockState();
	private static final Light WATER = Light.of(0x5E5A34, .20);
	private static final Light FOAM = Light.of(0xCBCFA6, .30);
	private static final Light DROPS = Light.of(0xB9D08A, .7);
	private static final Light SPORES = Light.of(0xC6EE5A, 2.4);
	private static final Light SPORE_MIST = Light.of(0x8FAE4A, .16);
	private static final Light EYES = Light.of(0xD6FF6A, 3);
	private static final Light GLOOM = Light.of(0xC6CC98, 1);

	private static final double WELL = .35;
	private static final double SURFACE = 1.15;
	private static final double GLIDE = 1.45;
	private static final double STOP = 3.95;
	private static final double RISE = 4.4;
	private static final double UP = 5.05;
	private static final double DRAW = 5.3;
	private static final double SHOT = 6.12;
	private static final double HIT = SHOT + .09;
	/** How deep the water is, and how far under the floor its feet are while only the top of its head looks out. */
	private static final double DEEP = .42;
	private static final double LOW = -1.80;
	/** How high its eyes are above its feet. */
	private static final double EYE = 2.23;
	/** How far it turns its side to the doorway while it aims. */
	private static final double SIDEWAYS = 1.15;
	/** Where the point of its arrow is while it aims at the ceiling. */
	private static final double TIP_X = -.66;
	private static final double TIP_Y = 2.88;
	private static final double TIP_Z = .15;
	private static final int BUBBLES = 14;
	/** How long a bubble lasts on the water until it pops. */
	private static final double BUBBLE = .42;

	BogArcher() {
		super(6.8, 2.6);
	}

	// ---- where it swims ----

	/** Where it comes along, u being how much of the way is behind it: from the back on the left round to the right. */
	private Vec3 drift(double u) {
		double v = 1 - u;
		double a = v * v * v;
		double b = 3 * v * v * u;
		double c = 3 * v * u * u;
		return new Vec3(place.left * .40 * a + place.rightWall * .34 * b + place.rightWall * .52 * c, 0,
				place.back * .74 * a + place.back * .92 * b + place.front * .04 * c);
	}

	private static double swum(double t) {
		double u = ramp(t, GLIDE, STOP);
		return lerp(ease(u), 1 - (1 - u) * (1 - u), .5);
	}

	/** Which way it swims, as a turn to the left out of the direction to the doorway. */
	private double heading(double u) {
		Vec3 way = drift(Math.min(1, u + .02)).subtract(drift(Math.max(0, u - .02)));
		return Math.atan2(way.x, way.z);
	}

	/** The same, until it has turned to the doorway in the end. */
	private double turn() {
		return heading(swum(t)) * (1 - way(STOP - .35, STOP + .25));
	}

	/** How far it has risen out of the water, from 0 to 1. */
	private double risen() {
		return Maths.out3(ramp(t, RISE, UP)) * .55 + way(RISE, UP) * .45;
	}

	/** How high its feet are, under the floor until it stands. */
	private double feet() {
		double r = risen();
		return t >= UP ? 0 : lerp(lerp(-2.9, LOW, way(SURFACE, GLIDE + .15)) + Math.sin(t * 3.1) * .035 * (1 - r), 0, r);
	}

	/** How high the water stands above the floor. */
	private double level() {
		return -.05 + (DEEP + .05) * way(WELL, 1.9) * (1 - way(5.25, 6.55));
	}

	@Override
	void terrain() {
		terrain.turn(cell -> {
			double patch = noise(cell.x() * .42 + 13) * .5 + noise(cell.z() * .42 + 57) * .5 + (cell.n() - .5) * .3;
			if (cell.floor()) {
				double edge = Math.min(Math.min(cell.x() - place.left, place.rightWall - cell.x()), Math.min(cell.z() - place.back, place.front - cell.z()));
				// Moss only right along the walls: farther in, the fight marks its spores with it.
				return edge < 1 && cell.n() < .7 ? MOSS : patch > .60 ? ROOTS : patch > .47 ? MUD : cell.n() < .5 ? DIRT : cell.n() < .75 ? EARTH : MUD;
			}
			if (cell.ceiling()) {
				return patch > .5 ? MOSS : cell.n() < .5 ? ROOTS : DIRT;
			}
			double damp = 1.2 + patch * 3.4;
			return cell.row() < damp - 1.4 ? ROOTS : cell.row() < damp ? cell.n() < .6 ? MOSS : MUD : cell.row() > 5 && cell.n() < .6 ? MOSS : cell.n() < .78 ? BRICKS : MUD;
		}, cell -> {
			// The wet comes up out of the floor in patches and climbs the walls.
			double patch = noise(cell.x() * .30 + 4) + noise(cell.z() * .30 + 31);
			return (cell.floor() ? patch * .62 : cell.ceiling() ? .75 + patch * .35 : .35 + patch * .3 + cell.row() * .11) + cell.other(1) * .28;
		});
	}

	@Override
	void play(Scene s, double dt) {
		water(s, dt);
		Vec3 p = drift(swum(t));
		stand(s, p.x, feet(), p.z, turn());
		if (t < SURFACE) {
			gone(s);
		}
		archer(s);
		bow(t < SHOT ? ramp(t, DRAW + .12, SHOT - .14) : 0);
		if (t > RISE && t < UP + .9) {
			for (int i = Maths.count(150 * (1 - ramp(t, UP + .3, UP + .9)), dt); i > 0; i--) {
				Vec3 at = place.at(rnd(-.42, .42), Math.max(.3, feet() + rnd(.7, 2.5)), rnd(-.25, .25));
				s.burst(at, 1, Burst.of(DROPS).speed(.3).life(.55).size(.028).gravity(12).drag(.2));
			}
		}
		if (at(RISE)) {
			rises(s);
		}
		if (at(UP + .02)) {
			Vec3 at = place.at(0, 1.8, 0);
			s.sound(at, Clip.BOGGED, .9, .6);
			s.sound(at, Clip.BONE, .4, .6);
			s.sound(at, Clip.FROGSPAWN, .7, .6);
			crumbs(MOSS, at, 26, .4, 2.6, new Vec3(0, .6, 0));
			s.burst(at, 40, Burst.of(DROPS).speed(4.5).life(.6).size(.03).gravity(12).drag(.4));
		}
		if (at(DRAW + .1)) {
			s.sound(place.at(0, 2.4, 0), Clip.RATCHET, .35, .6);
			s.sound(place.at(0, 2.4, 0), Clip.LEASH, .6, .55);
		}
		if (at(SHOT)) {
			s.sound(place.at(0, 2.6, 0), Clip.BOW, .9, .7);
			s.sound(place.at(0, 2.6, 0), Clip.SWEEP, .4, .7);
			s.shake(.25);
		}
		if (at(HIT)) {
			spores(s);
		}
	}

	/** Bent and dangling as it comes up, straight with a shake, then leaning back with the bow over its head. */
	private void archer(Scene s) {
		double bent = 1 - way(UP - .35, UP + .12);
		double shaken = ramp(t, UP - .02, UP + .06) * (1 - ramp(t, UP + .1, UP + .42));
		double aim = way(DRAW, DRAW + .45) * (1 - way(SHOT + .24, length));
		double kick = ramp(t, SHOT, SHOT + .03) * (1 - ramp(t, SHOT + .05, SHOT + .3));
		double look = way(STOP - .1, STOP + .3) * (1 - ramp(t, RISE + .1, UP));
		double free = 1 - way(SHOT + .25, length);
		// Sideways like an archer, so that the bow is to be seen.
		s.tumble(boss(), SIDEWAYS * aim, .28 * aim - .36 * bent * ramp(t, RISE, RISE + .3), 0);
		move(s, 0, 0, limbs -> {
			limbs.to("right_arm", -.55 * bent - .05, 0, .14 + .1 * bent, free);
			limbs.to("left_arm", -.75 * bent + .05, 0, -.14 - .1 * bent, free);
			limbs.to("right_arm", -2.86 + .10 * kick, -.10, 0, aim);
			limbs.to("left_arm", -2.62 - .25 * kick, .50, 0, aim);
			limbs.turn("head", -.30 * bent * ramp(t, RISE, RISE + .2) - .85 * aim, .22 * Math.sin(t * 1.7) * (1 - way(STOP - .3, STOP)),
					.34 * look * Math.sin((t - STOP) * 4.2 + .6));
			double shiver = Math.sin(t * 46) * shaken;
			limbs.turn("head", 0, shiver * .55, shiver * .2);
			limbs.turn("body", 0, shiver * .30, 0);
			limbs.turn("right_arm", 0, 0, .5 * shaken + shiver * .3);
			limbs.turn("left_arm", 0, 0, -.5 * shaken + shiver * .3);
		});
	}

	/** Lets it draw its bow this far, or let go of it: how a bow looks depends on whether somebody is using it. */
	private void bow(double drawn) {
		if (Minecraft.getInstance().level.getEntity(boss()) instanceof LivingEntity archer) {
			LivingEntityAccessor access = (LivingEntityAccessor) archer;
			if (drawn > 0) {
				ItemStack bow = archer.getMainHandItem();
				access.callSetLivingEntityFlag(1, true);
				access.setUseItem(bow);
				access.setUseItemRemaining(bow.getUseDuration(archer) - (int) (drawn * 22));
			} else if (archer.isUsingItem()) {
				access.callSetLivingEntityFlag(1, false);
				access.setUseItem(ItemStack.EMPTY);
			}
		}
	}

	private void water(Scene s, double dt) {
		if (at(.05)) {
			s.sound(place.at(0, 1, -4), Clip.BUBBLES, .7, .6);
			for (double w = .05; w < 1.9; w += .2) {
				s.cue(w, () -> s.sound(place.at(rnd(-8, 8), rnd(0, 5), rnd(-8, 8)), rnd(0, 1) < .6 ? Clip.MUD : Clip.STEM, rnd(.3, .55), rnd(.5, .7)));
			}
			s.cue(.5, () -> s.sound(place.at(0, 0, 0), Clip.WADE, .4, .55));
		}
		Vec3 from = drift(0);
		for (int i = 0; i < BUBBLES; i++) {
			if (at(bubble(i) + BUBBLE)) {
				Vec3 at = place.at(from.x + bubbleX(i), level() + .1, from.z + bubbleZ(i));
				s.sound(at, Clip.BUBBLE_POP, rnd(.5, .8), rnd(.5, .75));
				s.burst(at, 5, Burst.of(DROPS).speed(1).up(1.4).life(.4).size(.022).gravity(9));
			}
		}
		if (at(SURFACE + .1)) {
			s.sound(place.at(from.x, 0, from.z), Clip.WADE, .7, .6);
			for (double w = .4; w < STOP - SURFACE - .3; w += .62) {
				s.cue(w, () -> {
					Vec3 now = drift(swum(t));
					s.sound(place.at(now.x, 0, now.z), Clip.WADE, rnd(.35, .5), rnd(.6, .75));
				});
			}
		}
		if (during(GLIDE, STOP) && Maths.chance(26, dt)) {
			Vec3 now = drift(swum(t));
			double h = heading(swum(t));
			s.burst(place.at(now.x + Math.sin(h) * .4, level() + .03, now.z + Math.cos(h) * .4), 1, Burst.of(DROPS).speed(.6).up(.8).life(.4).size(.02).gravity(7));
		}
		if (at(STOP + .12)) {
			s.sound(place.at(0, .4, .4), Clip.BUBBLES, .5, .9);
			s.sound(place.at(0, .4, .4), Clip.BOGGED, .35, .5);
		}
		if (at(5.35)) {
			s.sound(place.at(0, 0, 0), Clip.SIMMER, .5, .5);
			s.cue(.3, () -> s.sound(place.at(2, 0, -3), Clip.DRIPPING, .6, .7));
		}
	}

	private void rises(Scene s) {
		Vec3 at = place.at(0, .3, 0);
		s.sound(at, Clip.HEAVY_SPLASH, .7, .7);
		s.sound(at, Clip.SPLASH, .7, .5);
		s.sound(at, Clip.SQUISH, .6, .5);
		s.cue(.25, () -> s.sound(at, Clip.WADE, .7, .6));
		s.shake(.25);
		for (int i = 0; i < 44; i++) {
			double h = hash(i * 3.7) * Maths.TAU;
			s.burst(place.at(Math.cos(h) * .5, .4, Math.sin(h) * .5), 2, Burst.of(DROPS).towards(place.way(Math.cos(h) * .5, 1, Math.sin(h) * .5), .15).speed(rnd(3, 6.5)).life(.9)
					.size(.035).gravity(11).drag(.3));
		}
		crumbs(MOSS, at, 16, .5, 2, new Vec3(0, 2.6, 0));
		crumbs(ROOTS, at, 12, .5, 2, new Vec3(0, 2.2, 0));
	}

	/** The arrow has struck: everything that grows up there lets go of its spores. */
	private void spores(Scene s) {
		Vec3 at = place.at(TIP_X, place.top - .06, TIP_Z);
		s.sound(at, Clip.ARROW, .8, .6);
		s.sound(at, Clip.LEAVES, .9, .5);
		s.sound(at, Clip.SPLAT, .5, .5);
		s.cue(.08, () -> s.sound(at, Clip.GUST, .3, .5));
		for (double w = .15; w < 1.5; w += .2) {
			s.cue(w, () -> s.sound(place.at(rnd(-5, 5), 3, rnd(-5, 5)), Clip.LEAF_LITTER, rnd(.2, .35), rnd(.6, .8)));
		}
		s.shake(.3);
		s.wave(at, 10, SPORES.times(.30)).life(1.1).bend(.02);
		s.burst(at, 40, Burst.of(SPORES).towards(new Vec3(0, -1, 0), .9).speed(5).life(1.1).size(.05).gravity(3).drag(2));
		crumbs(MOSS, at.add(0, -.3, 0), 50, .8, 3.4, new Vec3(0, -1, 0));
		for (int i = 0; i < 26; i++) {
			double h = i / 26.0 * Maths.TAU;
			s.burst(at.add(0, -.35, 0), 1, Burst.of(SPORE_MIST).kind(Burst.Kind.SMOKE).towards(new Vec3(Math.cos(h), -.12, Math.sin(h)), .12).speed(rnd(4, 8)).life(1.9).size(.9)
					.drag(1.6).gravity(.25).dark(.35));
		}
		for (double w = .05; w < 1.6; w += .05) {
			double wide = Math.min(1, .2 + w * 1.6);
			s.later(w, () -> {
				for (int i = 0; i < 7; i++) {
					Vec3 from = place.at(rnd(place.left, place.rightWall) * wide, place.top - .15, rnd(place.back, place.front) * wide);
					s.burst(from, 1, Burst.of(SPORES, SPORES.times(.5)).kind(Burst.Kind.GLOW).speed(.35).up(-2.2).life(3).size(.085).gravity(.7).drag(.9));
					Minecraft.getInstance().level.addParticle(ParticleTypes.SPORE_BLOSSOM_AIR, from.x, from.y - .3, from.z, 0, -.02, 0);
				}
			});
		}
	}

	// ---- bubbles, before anything else is to be seen ----

	private static double bubble(int i) {
		return .62 + i * .052 + hash(i * 2.3) * .10;
	}

	private static double bubbleX(int i) {
		return (hash(i * 4.1) - .5) * 1.7;
	}

	private static double bubbleZ(int i) {
		return (hash(i * 6.7) - .5) * 1.5;
	}

	// ---- light ----

	@Override
	public void draw(Scene s, Draw d, Post post) {
		double k = ramp(t, .2, 1.5) * (1 - ramp(t, SHOT + .4, length + after));
		post.tint(1.0, 1.05, .82, k * .8);
		double level = level();
		if (level > 0) {
			double there = ramp(level, 0, .10);
			d.quad(place.at((place.left + place.rightWall) / 2, level, (place.back + place.front) / 2), place.way((place.rightWall - place.left) / 2, 0, 0),
					place.way(0, 0, -(place.front - place.back) / 2), WATER.fade(there), Style.WATER, 1.7, 1.6, 3);
			ripples(d, level, there);
		}
		eyes(d);
		shine(s, d, GLOOM, .75 * ramp(t, RISE + .1, UP) * (1 - ramp(t, length, length + 1.6)), 0);
		if (t > DRAW + .3 && t < SHOT) {
			double drawn = ramp(t, DRAW + .3, SHOT - .1);
			d.glow(place.at(TIP_X, TIP_Y, TIP_Z), .10 + .14 * drawn, SPORES.fade(drawn), .6);
			d.lamp(place.at(TIP_X, TIP_Y, TIP_Z + .7), 4, SPORES.times(.35 * drawn));
		}
		if (t >= SHOT && t < SHOT + .25) {
			double u = ramp(t, SHOT, HIT);
			d.streak(place.at(TIP_X, lerp(TIP_Y, place.top - .4, u), TIP_Z), Maths.UP, 1.6, .07, SPORES.times(1.4).fade(1 - ramp(t, HIT, SHOT + .25)));
		}
		double rain = ramp(t, HIT, HIT + .08) * (1 - ramp(t, HIT + .3, length + after - .3));
		if (rain > 0) {
			d.lamp(place.at(0, place.top - 1.4, 0), 9, SPORES.times(.30 * rain));
		}
	}

	private void ripples(Draw d, double level, double there) {
		Vec3 from = drift(0);
		for (int i = 0; i < BUBBLES; i++) {
			double age = t - bubble(i);
			if (age > 0 && age < BUBBLE) {
				double u = age / BUBBLE;
				d.flat(place.at(from.x + bubbleX(i), level + .02 + u * .07, from.z + bubbleZ(i)), .07 + .16 * u, FOAM.times(1.5).fade(there), Style.WAVE, .78, .10, i, d.right(), d.up());
			}
			ring(d, from.x + bubbleX(i), level, from.z + bubbleZ(i), age - BUBBLE, .8, there * .8);
		}
		// What it pushes along and leaves behind.
		for (double w = SURFACE; w < STOP + .4; w += .24) {
			Vec3 p = drift(swum(w));
			ring(d, p.x, level, p.z, t - w, 1.6, there * .7);
		}
		for (int i = 0; i < 3; i++) {
			ring(d, 0, level, 0, t - RISE - i * .13, 1.5, there * 1.8);
		}
		double k = ramp(t, GLIDE, GLIDE + .5) * (1 - ramp(t, STOP, STOP + .7)) * there;
		for (int side = -1; side <= 1 && k > 0; side += 2) {
			List<Vec3> wake = new ArrayList<>();
			for (int i = 0; i <= 14; i++) {
				double u = swum(Math.max(GLIDE - .1, t - i * .10));
				Vec3 p = drift(u);
				double h = heading(u);
				double out = side * (.30 + i * .085);
				double ahead = .42 - .3 * Math.min(1, i / 3.0);
				wake.add(place.at(p.x + Math.cos(h) * out + Math.sin(h) * ahead, level + .015, p.z - Math.sin(h) * out + Math.cos(h) * ahead));
			}
			d.trail(wake, w -> .05 + .10 * w, w -> FOAM.times(1.1).fade(k * (1 - w)), Style.ENERGY, 5, .6, side);
		}
	}

	private void ring(Draw d, double x, double level, double z, double age, double life, double k) {
		if (age > 0 && age < life) {
			double u = age / life;
			d.flat(place.at(x, level + .012, z), .3 + 1.7 * life * Maths.out3(u), FOAM.fade(k * (1 - u)), Style.WAVE, .92, .07, x + z);
		}
	}

	/** Two eyes just above the water. They blink once at whoever stands in the doorway. */
	private void eyes(Draw d) {
		if (t < SURFACE || t > UP) {
			return;
		}
		double k = ramp(t, SURFACE + .2, GLIDE + .3);
		double open = 1 - ramp(t, STOP + .22, STOP + .25) * (1 - ramp(t, STOP + .29, STOP + .33));
		double glow = k * open * (1 - ramp(t, RISE, RISE + .12));
		Vec3 p = drift(swum(t));
		double turn = turn();
		for (int i = -1; i <= 1; i += 2) {
			Vec3 eye = place.at(p.x + Math.cos(turn) * i * .155 + Math.sin(turn) * .36, feet() + EYE, p.z - Math.sin(turn) * i * .155 + Math.cos(turn) * .36);
			d.glow(eye, .055, EYES.fade(glow), 1);
			d.glow(eye, .24, EYES.times(.16).fade(glow), 0);
		}
		d.lamp(place.at(p.x + Math.sin(turn) * 1.1, 1.3, p.z + Math.cos(turn) * 1.1), 3.2, GLOOM.times(.8 * k * (1 - risen())));
	}

	// ---- what grows in the room ----

	@Override
	void build(Things things, double t, double there) {
		double wide = place.rightWall - place.left;
		double deep = place.front - place.back;
		mushroom(things, place.left + 1.25, place.back + 1.25, 4.3, .92, BROWN_CAP, grown(t, .55, 1.5) * there, .06);
		mushroom(things, place.rightWall - 1.2, place.back + 1.3, 3.3, .80, RED_CAP, grown(t, .85, 1.8) * there, -.07);
		mushroom(things, place.left + 1.1, place.front - 1.2, 3.0, .74, RED_CAP, grown(t, 1.0, 1.9) * there, .05);
		mushroom(things, place.rightWall - 1.2, place.front - 1.2, 4.0, .86, BROWN_CAP, grown(t, .7, 1.7) * there, -.05);
		for (int i = 0; i < 6; i++) {
			// Dead mangroves on their stilts along the walls.
			double k = ease(ramp(t, .3 + hash(i * 1.9) * .5, 1.5 + hash(i * 1.9) * .7)) * there;
			boolean side = i < 4;
			double x = side ? i % 2 == 0 ? place.left + .7 : place.rightWall - .7 : i == 4 ? place.left + wide * .34 : place.left + wide * .66;
			double z = side ? place.back + deep * (i < 2 ? .36 : .64) + hash(i) - .5 : place.back + .7;
			mangrove(things, place.frame(x, 0, z), k, i);
		}
		for (int i = 0; i < 46; i++) {
			double k = ease(ramp(t, .9 + hash(i * 2.7) * 1.1, 1.8 + hash(i * 2.7) * 1.3)) * there;
			double x = place.left + .5 + Math.floor(hash(i * 3.9) * wide);
			double z = place.back + .5 + Math.floor(hash(i * 6.1) * deep);
			boolean root = i % 3 == 0;
			int long_ = root ? 1 : 1 + (int) (hash(i * 8.3) * 2.7);
			for (int y = 0; y < long_ && k > 0; y++) {
				things.block(root ? HANGING : y == long_ - 1 ? VINE_TIP : VINE, place.frame(x, place.top - (y + 1) * k, z).rotateZ(Math.sin(t * .9 + i) * .025), 1, k, 1);
			}
		}
		for (int i = 0; i < 26; i++) {
			// Reeds along the walls, in clumps, swaying.
			double k = ease(ramp(t, 1.0 + hash(i * 4.9) * .9, 1.7 + hash(i * 4.9) * 1.1)) * there;
			double u = (Math.floor(hash(i * 5.3) * 5) + .5 + (hash(i * 9.7) - .5) * .5) / 5;
			double off = .35 + hash(i * 7.1) * .55;
			double x = i % 4 == 0 ? place.left + u * wide : i % 4 < 3 ? place.left + off : place.rightWall - off;
			double z = i % 4 == 0 ? place.back + off : place.back + u * deep;
			// None before the middle of a wall, where a way out may be.
			if (k <= 0 || Math.abs(u - .5) < .1) {
				continue;
			}
			Matrix4d m = place.frame(x, 0, z).rotateY(hash(i * 1.7) * 3).rotateX(Math.sin(t * 1.1 + i * 1.3) * .04 + (hash(i * 2.2) - .5) * .16);
			double high = (.75 + hash(i * 3.3) * .4) * k;
			things.block(REED, m, .8, high, .8);
			things.block(REED, new Matrix4d(m).translate(0, high, 0), .8, high, .8);
		}
		for (int i = 0; i < 18; i++) {
			double k = grown(t, 1.4 + hash(i * 4.4) * 1.2, 2.0 + hash(i * 4.4) * 1.2) * there;
			if (k > 0) {
				double u = hash(i * 5.9);
				double off = .35 + hash(i * 7.7) * .75;
				double size = (.7 + hash(i * 3.1) * .6) * k;
				things.block(i % 3 == 0 ? SMALL_RED : SMALL_BROWN, place.frame(i % 2 == 0 ? hash(i) < .5 ? place.left + off : place.rightWall - off : place.left + u * wide, 0,
						i % 2 == 0 ? place.back + u * deep : hash(i) < .5 ? place.back + off : place.front - off).rotateY(i), size, size, size);
			}
		}
		if (t < length) {
			pads(things, wide, deep);
			weed(things);
		}
		if (t > HIT && there > 0) {
			// The arrow stays where it struck.
			Matrix4d m = place.frame(TIP_X, place.top - .62, TIP_Z).rotateX(.05 + .10 * Math.exp(-(t - HIT) * 5) * Math.sin((t - HIT) * 60));
			things.block(WOOD, m, .05, .7 * there, .05);
			things.block(FEATHER, m, .16, .2 * there, .02);
			things.block(FEATHER, m, .02, .2 * there, .16);
		}
	}

	/** Shoots up, overshoots a little and settles. */
	private static double grown(double t, double from, double to) {
		double u = ramp(t, from, to);
		return u <= 0 ? 0 : 1 - Math.exp(-5.5 * u) * Math.cos(9 * u) * (1 - u);
	}

	private void mushroom(Things things, double x, double z, double high, double unit, BlockState cap, double k, double lean) {
		if (k <= .02) {
			return;
		}
		Matrix4d m = place.frame(x, 0, z).rotateZ(-lean).rotateX(z < 0 ? lean * .6 : -lean * .6);
		double up = high * k;
		int parts = (int) Math.ceil(high / .9);
		for (int y = 0; y < parts; y++) {
			things.block(STEM, new Matrix4d(m).translate(0, up * y / parts, 0), .72 - .05 * y, up / parts + .01, .72 - .05 * y);
		}
		m.translate(0, up - .1, 0).scale(unit * (.35 + .65 * k), unit * k, unit * (.35 + .65 * k));
		for (int i = -2; i <= 2; i++) {
			for (int j = -2; j <= 2; j++) {
				int out = Math.max(Math.abs(i), Math.abs(j));
				if (Math.abs(i) + Math.abs(j) == 4) {
					continue;
				}
				if (cap == BROWN_CAP) {
					things.block(cap, new Matrix4d(m).translate(i, out == 2 ? -.30 : 0, j), 1, out == 2 ? .60 : .78, 1);
				} else if (out < 2) {
					things.block(cap, new Matrix4d(m).translate(i, 0, j), 1, .9, 1);
				} else {
					things.block(cap, new Matrix4d(m).translate(i * .92, -.62, j * .92), 1, 1, 1);
				}
			}
		}
	}

	private void mangrove(Things things, Matrix4d m, double k, int seed) {
		if (k <= 0) {
			return;
		}
		m.rotateY(hash(seed * 2.2) * 6);
		double knee = 1.5 + hash(seed * 3.1) * .7;
		for (int i = 0; i < 4; i++) {
			// Stilts that lean against each other where the trunk begins.
			double out = .55 + hash(seed * 1.3 + i) * .25;
			things.block(WOOD, new Matrix4d(m).rotateY(i * Math.PI / 2 + hash(seed + i * 1.7) * .7).translate(out, -.05, 0).rotateZ(Math.atan2(out, knee)), .20, Math.hypot(out, knee) * k, .20);
		}
		Matrix4d at = new Matrix4d(m).translate(0, knee * k - .12, 0);
		int parts = 4;
		double part = (place.top - knee + .3) / parts;
		for (int i = 0; i < parts; i++) {
			double grown = clamp(k * (parts + 1) - 1 - i);
			if (grown <= 0) {
				return;
			}
			double thick = .52 - i * .05;
			at.rotateX((hash(seed * 3.3 + i) - .5) * .16).rotateZ((hash(seed * 4.7 + i) - .5) * .16);
			things.block(LOG, at, thick, part * grown + .05, thick);
			at.translate(0, part * grown, 0);
			if (i > 0 && i < 3 && grown >= 1) {
				double out = ease(ramp(k, (i + 1.5) / (parts + 1), 1));
				Matrix4d branch = new Matrix4d(at).rotateY(hash(seed + i * 5.9) * 6.28).rotateZ(1.05 + hash(seed + i) * .4);
				things.block(WOOD, branch, .16, (.9 + hash(seed * 1.9 + i) * .7) * out, .16);
				Matrix4d tip = branch.translate(0, (.8 + hash(seed * 1.9 + i) * .6) * out, 0);
				things.block(HANGING, new Matrix4d().translate(tip.m30(), tip.m31() - .8 * out, tip.m32()).rotateY(seed), .9, .9 * out, .9);
			}
		}
	}

	/** Lily pads that come up with the water, make way for the head and go down again. */
	private void pads(Things things, double wide, double deep) {
		double level = level();
		if (level < -.03) {
			return;
		}
		Vec3 head = drift(swum(t));
		double there = ramp(t, SURFACE - .6, SURFACE + .4);
		for (int i = 0; i < 20; i++) {
			double x = place.left + (.08 + .84 * hash(i * 3.17 + 2)) * wide + Math.sin(t * .5 + i) * .12;
			double z = place.back + (.06 + .80 * hash(i * 5.71 + 4)) * deep + Math.cos(t * .4 + i * 2) * .12;
			double dx = x - head.x;
			double dz = z - head.z;
			double away = Math.hypot(dx, dz);
			double push = .95 * Math.exp(-away * away / 1.1) * there / (away + .01);
			double rock = .12 * Math.exp(-away * .8) * Math.sin(t * 7 - away * 4);
			double size = .5 + hash(i * 2.9) * .5;
			things.block(PAD, place.frame(x + dx * push, level + .01, z + dz * push).rotateY(hash(i) * 6).rotateX(rock).rotateZ(rock * .7), size, 1, size);
		}
	}

	/** Weed that hangs from it as it rises, and slips off. */
	private void weed(Things things) {
		if (t < RISE || t > UP + .75) {
			return;
		}
		for (int i = 0; i < 9; i++) {
			double loose = Math.max(0, t - UP - hash(i * 3.3) * .22);
			double x = (i % 3 - 1) * .34 + (hash(i * 2.1) - .5) * .15;
			double y = feet() + (i < 3 ? 1.95 : i < 6 ? 1.35 : 1.6) - .55 - 9 * loose * loose;
			double z = (i < 6 ? .20 : -.24) + loose * (hash(i * 7.3) - .5) * 1.6;
			if (y > -.4) {
				things.block(i % 2 == 0 ? HANGING : VINE, place.frame(x + loose * x * 1.6, y, z).rotateY(hash(i) * 3).rotateZ(Math.sin(t * 9 + i) * .08), .42, .62, .42);
			}
		}
	}
}
