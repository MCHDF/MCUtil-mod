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
import io.github.mchdf.mcutil.client.sound.Clip;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4d;

/**
 * 성채 투사: the room turns into the arena of a bastion, black stone and gold with lava behind bars. High on the far wall a
 * gallery comes out; the champion steps to its edge, beats its axe against its golden shield, bellows, climbs the railing and
 * leaps down before the party in one great arc.
 */
final class BastionChampion extends Entrance {
	private static final BlockState BRICKS = Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState();
	private static final BlockState SMOOTH = Blocks.POLISHED_BLACKSTONE.defaultBlockState();
	private static final BlockState ROUGH = Blocks.BLACKSTONE.defaultBlockState();
	private static final BlockState SNOUT = Blocks.CHISELED_POLISHED_BLACKSTONE.defaultBlockState();
	private static final BlockState GILDED = Blocks.GILDED_BLACKSTONE.defaultBlockState();
	private static final BlockState BASALT = Blocks.POLISHED_BASALT.defaultBlockState();
	private static final BlockState GREY = Blocks.SMOOTH_BASALT.defaultBlockState();
	private static final BlockState GOLD = Blocks.GOLD_BLOCK.defaultBlockState();
	private static final BlockState RAW = Blocks.RAW_GOLD_BLOCK.defaultBlockState();
	private static final BlockState LAVA = Blocks.LAVA_CAULDRON.defaultBlockState();
	private static final BlockState CHAIN = Blocks.IRON_CHAIN.defaultBlockState();
	private static final BlockState LANTERN = Blocks.LANTERN.defaultBlockState().setValue(BlockStateProperties.HANGING, true);
	private static final BlockState BARS = Blocks.IRON_BARS.defaultBlockState().setValue(BlockStateProperties.EAST, true).setValue(BlockStateProperties.WEST, true);
	private static final BlockState DARK = Blocks.CONCRETE.pick(net.minecraft.world.item.DyeColor.BLACK).defaultBlockState();
	private static final Light GLOW = Light.of(0xFFC24A, 2.6);
	private static final Light MOLTEN = Light.of(0xFF8420, 2.6);
	/** What the lava throws into the room: more gold than fire, or the black floor would look red. */
	private static final Light WARM = Light.of(0xFFC67E, 2.2);
	private static final Light WHITE = Light.of(0xFFF0C0, 4);
	private static final Light DUST = Light.of(0xA08C74, .13);
	private static final Light STEAM = Light.of(0xD8CCBC, .15);
	private static final Light FRONT = Light.of(0xFFE0B0, 1);

	/** The gallery comes out of the wall, and the champion onto it. */
	private static final double GALLERY = .85;
	private static final double STEPS = 1.75;
	private static final double EDGE = 2.4;
	/** The blows on the shield, the last of them the one that hangs it onto the railing. */
	private static final double[] BEATS = {2.62, 2.92, 3.22};
	private static final double HANG = 3.52;
	private static final double CLIMB = 3.98;
	private static final double LEAP = 4.42;
	private static final double LAND = 5.27;
	private static final double UPRIGHT = 5.62;
	private static final double SNORT = 6.32;
	/** How far the gallery stands out, half as wide it is, and where on it the champion stands. */
	private static final double OUT = 2.2;
	private static final double WIDE = 2.7;
	private static final double STAND = 1.3;
	private static final double RAIL = .62;
	/** How much higher than the railing the leap goes. */
	private static final double RISE = .55;
	private static final int WINDOWS = 8;

	private int steps;

	BastionChampion() {
		super(6.9, 2.5);
	}

	/** How high the gallery is: it takes a whole champion with its axe above its head to fit under the ceiling. */
	private double high() {
		return clamp(place.top - 4.3, 1.4, 3.6);
	}

	@Override
	void terrain() {
		// The gold in the ground jumps when it lands, and runs from there to the walls and up to the ceiling.
		inlay = new Inlay("bastion_champion", terrain, LAND, 17, 0, .5);
		terrain.turn(cell -> {
			double edge = Math.min(Math.min(cell.x() - place.left, place.rightWall - cell.x()), Math.min(cell.z() - place.back, place.front - cell.z()));
			if (cell.floor()) {
				// Gold only at the walls: out in the room what is orange and gilded is danger.
				if (edge < 1.1) {
					return cell.n() < .5 ? GILDED : cell.n() < .62 ? GOLD : ROUGH;
				}
				double far = cell.from(0, 0);
				if (Math.abs(far - 5.6) < .55 || Math.abs(far - 2.2) < .45) {
					return GREY;
				}
				double turn = Math.atan2(cell.z(), cell.x()) / Math.PI * 6 + 12.5;
				return far < 5.6 && (int) Math.floor(turn) % 2 == 0 ? SMOOTH : BRICKS;
			}
			boolean end = cell.z() < place.back || cell.z() > place.front;
			double along = end ? cell.x() : cell.z();
			boolean pillar = Math.floorMod((int) Math.round(along), 5) == 2;
			if (cell.ceiling()) {
				return Math.floorMod((int) Math.round(cell.z()), 5) == 2 ? BASALT.setValue(BlockStateProperties.AXIS, place.right.getAxis()) : cell.n() < .12 ? GILDED : ROUGH;
			}
			int course = (int) Math.min(4, place.top - 2);
			return cell.row() == course ? pillar ? SNOUT : GOLD : pillar ? BASALT : cell.row() == 0 ? ROUGH : cell.n() < .24 ? GILDED : cell.n() < .42 ? ROUGH : BRICKS;
		}, cell -> cell.from(0, place.back) / 13 + cell.other(1) * .3 + (cell.wall() ? cell.row() * .06 : cell.ceiling() ? .35 : 0));
	}

	/** Its snort runs through the gold once more. */
	@Override
	void cues(double[] cues, double t) {
		cues[6] = Math.max(0, t - SNORT) * 13;
		cues[7] = .8 * ramp(t, SNORT, SNORT + .06) * (1 - ramp(t, SNORT + .4, SNORT + 1.9));
	}

	// ---- its way ----

	/** Where it stands on the gallery, and on the railing. */
	private double ledge() {
		return place.back + STAND;
	}

	private double rail() {
		return place.back + OUT - .16;
	}

	/** Its feet: on the gallery, up on the railing, through the air and on the ground. */
	private Vec3 feet(double t) {
		double high = high();
		if (t < LEAP) {
			double out = glide(t, STEPS, EDGE);
			double up = ease(ramp(t, CLIMB, CLIMB + .24));
			double hop = Math.sin(ramp(t, CLIMB, CLIMB + .24) * Math.PI) * .22;
			return new Vec3(0, high + RAIL * up + hop, lerp(lerp(place.back - .9, ledge(), out), rail(), up));
		}
		// Thrown up a little and pulled down hard, always so that it lands in time.
		double from = high + RAIL;
		double time = LAND - LEAP;
		double roots = Math.sqrt(RISE) + Math.sqrt(from + RISE);
		double fall = 2 * roots * roots / (time * time);
		double flown = clamp(t - LEAP, 0, time);
		return new Vec3(0, t >= LAND ? 0 : Math.max(0, from + Math.sqrt(2 * fall * RISE) * flown - fall / 2 * flown * flown), rail() * (1 - flown / time));
	}

	@Override
	void play(Scene s, double dt) {
		room(s, dt);
		Vec3 feet = feet(t);
		// Stretched out along its way, and on its feet again when it lands.
		stand(s, 0, feet.y, feet.z, 0, .42 * Math.sin(Math.pow(ramp(t, LEAP - .06, LAND - .02), .8) * Math.PI));
		if (t < STEPS) {
			gone(s);
		}
		double walked = feet.z - place.back;
		champion(s, walked, Math.min(ramp(t, STEPS, STEPS + .1), 1 - ramp(t, EDGE - .2, EDGE)) * .62);
		int step = (int) Math.floor(walked / 1.1 + 1.3);
		if (step != steps && t > STEPS && t < EDGE) {
			steps = step;
			Vec3 at = place.at(step % 2 == 0 ? .25 : -.25, feet.y + .05, feet.z);
			s.sound(at, Clip.RAVAGER_STEP, .8, .6);
			s.sound(at, Clip.CHAINMAIL, .6, .7);
			s.shake(.14);
			crumbs(ROUGH, place.at(rnd(-1.5, 1.5), high() - .5, place.back + OUT - .3), 8, .6, .6, new Vec3(0, -1, 0));
		}
		for (int i = 0; i < BEATS.length; i++) {
			if (at(BEATS[i])) {
				beat(s, i);
			}
		}
		if (at(HANG)) {
			hang(s);
		}
		if (at(HANG + .08)) {
			bellow(s);
		}
		if (at(CLIMB + .22)) {
			Vec3 at = place.at(0, feet.y, feet.z);
			s.sound(at, Clip.RAVAGER_STEP, .7, .7);
			s.sound(at, Clip.IRON_TRAPDOOR, .4, .5);
			crumbs(SMOOTH, at, 8, .4, .8, new Vec3(0, -.5, 0));
		}
		if (at(LEAP)) {
			Vec3 at = place.at(0, feet.y, feet.z);
			s.sound(at, Clip.SMASH_AIR, .9, .6);
			s.sound(at, Clip.BRUTE_ANGRY, .9, .8);
			s.sound(at, Clip.ROCK, .7, .6);
			s.shake(.2);
			s.burst(at, 16, Burst.of(DUST).kind(Burst.Kind.SMOKE).towards(place.way(0, -.2, -.6), .7).speed(3).life(1).size(.5).drag(3).gravity(0).dark(.8));
			crumbs(SMOOTH, at, 24, .5, 1.6, place.way(0, .5, -1));
		}
		if (at(LAND - .2)) {
			s.sound(place.at(0, 1.5, 0), Clip.SWEEP, .9, .5);
		}
		if (at(LAND)) {
			land(s);
		}
		if (at(SNORT)) {
			snort(s);
		}
	}

	/** How far it draws its axe back for one of the blows on the shield, and how far it has struck. */
	private double drawn() {
		double k = 0;
		for (double beat : BEATS) {
			k = Math.max(k, ease(ramp(t, beat - .22, beat - .07)) * (1 - ramp(t, beat - .07, beat)));
		}
		return k;
	}

	private double struck() {
		double k = 0;
		for (double beat : BEATS) {
			k = Math.max(k, ramp(t, beat - .07, beat) * (1 - ease(ramp(t, beat + .03, beat + .14))));
		}
		return k;
	}

	private void champion(Scene s, double walked, double stride) {
		double shield = way(STEPS, STEPS + .1) * (1 - ramp(t, HANG, HANG + .08));
		double push = ramp(t, HANG - .1, HANG) * (1 - way(HANG + .06, HANG + .2));
		double drawn = drawn();
		double struck = struck();
		double roar = way(HANG + .02, HANG + .16) * (1 - way(CLIMB - .08, CLIMB + .12));
		double shake = roar * Math.sin(t * 38) * .05;
		// Down on its haunches on the railing, stretched out in the air, and all the way down where it lands.
		double coil = way(CLIMB + .06, CLIMB + .3) * (1 - ramp(t, LEAP - .05, LEAP + .05));
		double air = ramp(t, LEAP - .04, LEAP + .06) * (1 - ramp(t, LAND - .03, LAND));
		double strike = ease(ramp(t, LAND - .16, LAND));
		double down = ramp(t, LAND - .04, LAND) * (1 - ease(ramp(t, UPRIGHT, SNORT + .05)));
		// The blow goes on down for a moment, springs back and settles.
		double since = Math.max(0, t - LAND);
		double sprung = t < LAND ? 0 : .16 * Math.exp(-7 * since) * Math.cos(since * 17);
		double breath = Math.sin(ramp(t, SNORT - .14, SNORT + .34) * Math.PI);
		double swing = Math.sin(walked / 1.1 * Math.PI);
		move(s, walked, stride, limbs -> {
			double free = 1 - way(SNORT - .1, length - .05);
			limbs.to("right_arm", .15 - swing * stride * .8, 0, .16, free);
			limbs.to("left_arm", .15 + swing * stride * .8, 0, -.16, free);
			limbs.to("left_arm", -1.22 - .10 * struck, .32, -.05, shield);
			limbs.to("left_arm", -1.5, .1, 0, push);
			limbs.to("right_arm", -2.35, .25, .45, drawn);
			limbs.to("right_arm", -1.12, -.72, 0, struck);
			limbs.to("right_arm", -2.05 + shake, .1, 1.05, roar);
			limbs.to("left_arm", -1.35 + shake, 0, -1.10, roar);
			// One hand on the railing, the axe behind it.
			limbs.to("right_arm", .85, 0, .55, coil);
			limbs.to("left_arm", -.75, .25, -.10, coil);
			limbs.to("right_arm", lerp(-3.05, -1.05, strike), lerp(-.18, -.25, strike), 0, air);
			limbs.to("left_arm", lerp(-2.95, -.9, strike), lerp(.35, .55, strike), 0, air);
			limbs.to("right_arm", -1.18 + sprung, -.22, .05, down);
			limbs.to("left_arm", .75, 0, -.70 - sprung, down);
			limbs.to("right_leg", -1.15, .22, .10, coil).to("left_leg", -.95, -.28, -.12, coil);
			double tuck = Math.sin(ramp(t, LEAP, LAND) * Math.PI * .9);
			limbs.to("right_leg", .15 - 1.05 * tuck, 0, .05, air).to("left_leg", .80 - .10 * tuck, 0, -.05, air);
			limbs.to("right_leg", -1.22, .10, .06, down).to("left_leg", .92, 0, -.10, down);
			limbs.move("root", 0, 5.4 * coil + (5.9 + 7 * sprung) * down, 0);
			limbs.move("right_leg", 0, 0, -2 * coil).move("left_leg", 0, 0, -2 * coil);
			double bent = .05 * shield + .16 * struck - .12 * drawn + .22 * push - .22 * roar + .62 * coil + air * lerp(-.52, .62, ease(ramp(t, LEAP + .3, LAND))) + (.72 + sprung) * down - .10 * breath;
			bend(limbs, bent);
			limbs.turn("head", -.10 * drawn - .42 * roar - .55 * coil - .25 * air - .30 * down * ramp(t, LAND + .1, UPRIGHT + .2) + .30 * breath, shake * 2, shake);
		});
	}

	// ---- what is heard and flies about ----

	private void room(Scene s, double dt) {
		Vec3 gallery = place.at(0, high(), place.back + 1);
		if (at(.05)) {
			s.sound(place.at(0, 3, -4), Clip.OMEN, .4, .5);
			s.sound(place.at(0, 1, place.back + 1), Clip.FLAME, .6, .5);
			for (double w = .1; w < 1.7; w += .2) {
				s.cue(w, () -> s.sound(place.at(rnd(-8, 8), rnd(0, 5), rnd(-8, 8)), rnd(0, 1) < .6 ? Clip.BASALT : Clip.COINS, rnd(.25, .45), rnd(.5, .7)));
			}
		}
		if (at(GALLERY)) {
			s.sound(gallery, Clip.GATE, .8, .5);
			for (double w = 0; w < .75; w += .15) {
				s.cue(w, () -> s.sound(gallery, Clip.ROCK_PLACE, .6, rnd(.5, .6)));
				s.cue(w + .07, () -> s.sound(gallery, Clip.CHAIN, .4, rnd(.5, .65)));
			}
		}
		if (at(GALLERY + .75)) {
			s.sound(gallery, Clip.HEAVY_CORE, .9, .5);
			s.shake(.28);
			for (int i = 0; i < 14; i++) {
				Vec3 at = place.at(rnd(-WIDE, WIDE), high() - .5, place.back + rnd(.3, OUT));
				s.burst(at, 1, Burst.of(DUST).kind(Burst.Kind.SMOKE).speed(.8).up(-.6).life(1.2).size(.5).drag(2).gravity(.6).dark(.8));
				crumbs(ROUGH, at, 3, .3, .6, new Vec3(0, -1, 0));
			}
		}
		// Sparks rise out of the lava.
		for (int i = Maths.count(12 * ramp(t, 1, 2), dt); i > 0; i--) {
			Vec3 at = window((int) rnd(0, WINDOWS));
			s.burst(at.add(0, rnd(-.6, .6), 0), 1, Burst.of(MOLTEN, GLOW).speed(.5).up(1.3).life(1.6).size(.03).gravity(-.7).drag(.8));
		}
		if (Maths.chance(1.6, dt) && t > 1 && t < length) {
			s.sound(window((int) rnd(0, WINDOWS)), Clip.LAVA, rnd(.4, .8), rnd(.6, .9));
		}
	}

	/** Where the axe meets the shield. */
	private Vec3 rim() {
		return place.at(-.05, high() + 1.5, ledge() + 1.0);
	}

	private void beat(Scene s, int i) {
		Vec3 at = rim();
		s.sound(at, Clip.SHIELD, 1, rnd(.55, .62));
		s.sound(at, Clip.IRON_HIT, .55, rnd(.5, .58));
		s.sound(at, Clip.COINS, .5, rnd(.6, .7));
		s.shake(.16);
		s.burst(at, 34, Burst.of(GLOW, WHITE).towards(place.way(-.2, .35, 1), .8).speed(6).life(.7).size(.035).gravity(11));
		s.burst(at, 1, Burst.of(WHITE.times(.22)).kind(Burst.Kind.GLOW).speed(0).life(.12).size(.55).gravity(0));
	}

	/** Rams the shield onto the railing, where it stays. */
	private void hang(Scene s) {
		Vec3 at = place.at(0, high() + .2, place.back + OUT + .1);
		s.sound(at, Clip.SHIELD, 1, .5);
		s.sound(at, Clip.HEAVY_CORE, .7, .6);
		s.sound(at, Clip.CHAIN, .8, .6);
		s.shake(.3);
		for (int side = -1; side <= 1; side += 2) {
			s.burst(at.add(place.way(side * .6, .3, 0)), 16, Burst.of(GLOW, WHITE).towards(place.way(side, .5, .6), .5).speed(4).life(.6).size(.035).gravity(11));
		}
		crumbs(SMOOTH, at.add(0, -.4, 0), 14, .7, 1, new Vec3(0, -1, 0));
	}

	private void bellow(Scene s) {
		Vec3 mouth = place.at(0, high() + 2.2, ledge() + .5);
		s.sound(mouth, Clip.BRUTE_ANGRY, 1, .6);
		s.sound(mouth, Clip.HOGLIN, .8, .5);
		s.shake(.35);
		for (int i = 0; i < 3; i++) {
			s.later(i * .12, () -> s.wave(mouth, 5, GLOW.times(.10)).life(.55).thick(.06).bend(.04).facing(place.way(0, -.25, 1)));
		}
	}

	private void land(Scene s) {
		Vec3 at = place.at(0, .06, .5);
		s.sound(at, Clip.SMASH, 1, .5);
		s.sound(at, Clip.EXPLOSION, .45, .55);
		s.sound(at, Clip.TRIDENT_GROUND, .8, .5);
		s.sound(at, Clip.ROCK, 1, .5);
		s.cue(.1, () -> s.sound(at, Clip.COINS, 1, .7));
		for (double w = .28; w < .9; w += .13) {
			s.cue(w, () -> s.sound(place.at(rnd(-3, 3), .1, rnd(-3, 3)), Clip.COINS, rnd(.3, .55), rnd(.75, .95)));
		}
		s.shake(1);
		s.wave(at, 12, GLOW.times(.18)).life(.9).bend(.06).crack(4.2);
		s.burst(at, 60, Burst.of(GLOW, WHITE).speed(5).up(5).life(1.2).size(.045).gravity(13));
		for (int i = 0; i < 52; i++) {
			double h = i / 52.0 * Maths.TAU;
			Vec3 way = new Vec3(Math.cos(h), .10, Math.sin(h));
			s.burst(at.add(way.x * 1.9, .1, way.z * 1.9), 2, Burst.of(DUST).kind(Burst.Kind.SMOKE).towards(way, .08).speed(rnd(6, 11)).life(1.3).size(.55).drag(2).gravity(0).dark(.7));
		}
		crumbs(BRICKS, at, 60, .9, 4, new Vec3(0, 3.5, 0));
	}

	/** Steam out of both nostrils. */
	private void snort(Scene s) {
		Vec3 nose = place.at(0, 1.98, .62);
		s.sound(nose, Clip.BRUTE_SNORT, 1, .6);
		s.sound(nose, Clip.HORSE_BREATH, .7, .6);
		for (int side = -1; side <= 1; side += 2) {
			s.burst(nose.add(place.way(side * .12, 0, 0)), 12, Burst.of(STEAM.times(.7)).kind(Burst.Kind.SMOKE).towards(place.way(side * .8, -.55, 1), .10).speed(3.6).life(.6).size(.14).drag(2.6).gravity(-.4).dark(.4));
		}
	}

	// ---- light ----

	/** The middle of a window with lava behind it, four on each side, with a gap where a doorway may be. */
	private Vec3 window(int i) {
		double u = new double[] {.12, .30, .70, .88}[i / 2];
		return place.at(i % 2 == 0 ? place.left + .5 : place.rightWall - .5, 1.75, lerp(place.back, place.front, u));
	}

	@Override
	public void draw(Scene s, Draw d, Post post) {
		double end = 1 - ramp(t, length, length + after);
		double k = ramp(t, .2, 1.4) * end;
		post.tint(1.05, 1.0, .86, k * .8);
		double flare = 1 + .7 * ramp(t, HANG + .05, HANG + .15) * (1 - ramp(t, HANG + .3, CLIMB + .1)) + 1.3 * ramp(t, LAND, LAND + .05) * (1 - ramp(t, LAND + .1, LAND + .9));
		// One lamp for two windows: there are only eight in all.
		for (int i = 0; i < 4; i++) {
			double waver = .85 + .3 * noise(t * 2.2 + i * 7);
			Vec3 at = Maths.mix(window(i < 2 ? i : i + 2), window(i < 2 ? i + 2 : i + 4), .5);
			d.lamp(at.add(place.way(i % 2 == 0 ? .8 : -.8, 0, 0)), 10, WARM.times(.52 * k * waver * flare));
		}
		for (int i = 0; i < WINDOWS; i++) {
			d.glow(window(i), 1.5, MOLTEN.times(.07).fade(k * flare), 0);
		}
		d.lamp(place.at(0, 1.1, place.back + 1.4), 6, WARM.times(.45 * k * flare));
		double seen = ramp(t, STEPS, STEPS + .3) * (1 - ramp(t, length, length + 1.6));
		if (seen > 0) {
			Vec3 feet = feet(t);
			d.lamp(place.at(.6, feet.y + 2.2, feet.z + 2.3), 5, FRONT.times(.72 * seen));
			d.lamp(place.at(-1.4, feet.y + 1.6, feet.z + 1.0), 3.6, GLOW.times(.16 * seen));
		}
		trail(d);
	}

	/** The air behind it glows for a moment. */
	private void trail(Draw d) {
		double k = ramp(t, LEAP + .05, LEAP + .2) * (1 - ramp(t, LAND + .05, LAND + .3));
		if (k <= 0) {
			return;
		}
		for (int i = -1; i <= 1; i++) {
			List<Vec3> points = new ArrayList<>();
			for (int n = 0; n < 14; n++) {
				Vec3 at = feet(Math.max(LEAP, Math.min(t, LAND) - n * .022));
				points.add(place.at(at.x + i * .42, at.y + (i == 0 ? 2.9 * (1 - ramp(t, LAND - .14, LAND)) + .4 : 1.0), at.z - .3));
			}
			d.ribbon(points, u -> .16 * (1 - u), u -> GLOW.times(.5).fade(k * (1 - u) * .7), Style.ENERGY, 6, 2, i + 3);
		}
	}

	// ---- what is built up ----

	@Override
	void build(Things things, double t, double there) {
		gallery(things, t, there);
		shield(things, t, there);
		for (int i = 0; i < WINDOWS; i++) {
			double k = ease(ramp(t, .45 + (i / 2) * .22, .95 + (i / 2) * .22)) * there;
			if (k > 0) {
				Vec3 at = place.here(window(i));
				Matrix4d m = place.frame(i % 2 == 0 ? place.left : place.rightWall, at.y - 3.2 * (1 - k), at.z).rotateY(i % 2 == 0 ? Math.PI / 2 : -Math.PI / 2);
				grate(things, m, 1.7, 1.9);
			}
		}
		for (int i = 0; i < 4; i++) {
			hoard(things, t, there, i);
			lamp(things, t, there, i);
		}
		if (t > LAND && t < length) {
			broken(things, t);
		}
	}

	/** Lava behind bars in a frame of black stone and gold; the zero of {@code m} is the middle of it, at the wall. */
	private static void grate(Things things, Matrix4d m, double wide, double high) {
		// A cauldron of lava, laid on its side.
		things.bright(LAVA, new Matrix4d(m).translate(0, 0, -.12).rotateX(Math.PI / 2), wide, .34, high);
		int n = Math.max(2, (int) Math.round(wide));
		for (int i = 0; i < n; i++) {
			things.block(BARS, new Matrix4d(m).translate((i - (n - 1) / 2.0) * wide / n, -high / 2, .30), wide / n, high, 1);
		}
		for (int side = -1; side <= 1; side += 2) {
			things.block(SMOOTH, new Matrix4d(m).translate(side * (wide / 2 + .12), -high / 2 - .1, .22), .32, high + .2, .46);
			things.block(GOLD, new Matrix4d(m).translate(side * (wide / 2 + .12), high / 2 + .04, .24), .42, .22, .54);
		}
		things.block(SMOOTH, new Matrix4d(m).translate(0, high / 2, .20), wide, .26, .40);
		things.block(SMOOTH, new Matrix4d(m).translate(0, -high / 2 - .26, .24), wide + .6, .28, .52);
	}

	private void gallery(Things things, double t, double there) {
		double k = Maths.out3(ramp(t, GALLERY, GALLERY + .75)) * there;
		double y = high();
		double lit = ease(ramp(t, .35, 1.0)) * there;
		if (lit > 0 && y > 2.6) {
			// Under it the greatest fire of all, over a doorway there may be.
			grate(things, place.frame(0, 1.18 - 3 * (1 - lit), place.back), 3.1, 1.9);
		}
		if (k <= 0) {
			return;
		}
		double open = ease(ramp(t, GALLERY + .4, GALLERY + .8)) * there;
		if (open > 0) {
			double tall = Math.min(2.95, place.top - y - .3);
			things.block(DARK, place.frame(0, y, place.back), 2.7, tall * open, .05);
			for (int side = -1; side <= 1; side += 2) {
				for (int i = 0; i < 3; i++) {
					things.block(i == 1 ? SNOUT : BASALT, place.frame(side * 1.56, y + i * tall / 3 * open, place.back + .12), .46, tall / 3 * open, .34);
				}
			}
			for (int i = -1; i <= 1; i++) {
				things.block(i == 0 ? GOLD : GILDED, place.frame(i * 1.2, y + tall * open - .06, place.back + .14), 1.21, .34, .42);
			}
		}
		double shudder = t > LEAP ? -.10 * Math.exp(-6 * (t - LEAP)) * Math.cos((t - LEAP) * 26) : 0;
		Matrix4d m = place.frame(0, y + shudder * there, place.back - (OUT + .3) * (1 - k));
		for (int x = 0; x < 6; x++) {
			for (int z = 0; z < 2; z++) {
				double wide = WIDE * 2 / 6;
				things.block(z == 1 && (x == 0 || x == 5) ? SNOUT : SMOOTH, new Matrix4d(m).translate((x - 2.5) * wide, -.42, OUT / 4 + z * OUT / 2), wide, .42, OUT / 2);
			}
			things.block(GOLD, new Matrix4d(m).translate((x - 2.5) * WIDE / 3, -.36, OUT + .03), WIDE / 3, .16, .08);
		}
		// What carries it.
		for (int x = -1; x <= 1; x++) {
			if (x != 0) {
				things.block(BASALT, new Matrix4d(m).translate(x * 2.15, -.86, .75), .5, .46, 1.5);
				things.block(GILDED, new Matrix4d(m).translate(x * 2.15, -1.28, .42), .44, .44, .84);
			}
		}
		for (int i = 0; i < 4; i++) {
			double x = (i - 1.5) * 1.72;
			things.block(GOLD, new Matrix4d(m).translate(x, 0, OUT - .16), .22, RAIL + .10, .22);
			if (i < 3) {
				for (int c = 0; c < 2; c++) {
					things.block(CHAIN, new Matrix4d(m).translate(x + .43 + c * .86, .28, OUT - .16).rotateZ(Math.PI / 2).translate(0, -.43, 0), .9, .86, .9);
				}
				things.block(SMOOTH, new Matrix4d(m).translate(x + .86, RAIL - .13, OUT - .16), 1.72, .13, .26);
			}
		}
		for (int side = -1; side <= 1; side += 2) {
			things.block(SMOOTH, new Matrix4d(m).translate(side * (WIDE - .12), RAIL - .13, OUT / 2), .22, .13, OUT - .3);
			things.block(GOLD, new Matrix4d(m).translate(side * (WIDE - .12), 0, .2), .2, RAIL, .2);
		}
	}

	/** The champion's shield, a plate of gold: on its arm first, then on the railing. */
	private void shield(Things things, double t, double there) {
		if (t < STEPS) {
			return;
		}
		Vec3 feet = feet(Math.min(t, HANG));
		double hung = ease(ramp(t, HANG - .13, HANG));
		double knocked = 0;
		for (double beat : BEATS) {
			double since = t - beat;
			knocked += since > 0 ? Math.exp(-14 * since) * Math.cos(since * 30) : 0;
		}
		double x = lerp(.30, 0, hung);
		double y = lerp(high() + .40, high() - .72, hung) + .03 * Math.sin(feet.z * 6) * (1 - hung);
		double z = lerp(feet.z + .84, place.back + OUT + .12, hung) - .10 * knocked * (1 - hung);
		double size = lerp(1, 1.12, hung) * (t < length ? 1 : there);
		double sunk = -(OUT + .5) * (1 - there);
		Matrix4d m = place.frame(x, y, z + sunk).rotateY(-.22 * (1 - hung)).rotateX((-.06 - .16 * knocked) * (1 - hung)).scale(size);
		things.block(GOLD, m, 1.25, 1.5, .13);
		things.block(SMOOTH, new Matrix4d(m).translate(0, .52, .06), .46, .46, .10);
		things.block(GOLD, new Matrix4d(m).translate(0, .62, .10), .26, .26, .12);
		for (int side = -1; side <= 1; side += 2) {
			things.block(RAW, new Matrix4d(m).translate(side * .60, -.04, .01), .12, 1.58, .18);
			things.block(RAW, new Matrix4d(m).translate(0, side < 0 ? -.05 : 1.43, .01), 1.25, .12, .18);
		}
	}

	/** Lifts whatever lies about for a moment when the champion lands. */
	private static double hop(double t, double far, double seed) {
		double since = t - LAND - far * .02;
		if (since <= 0) {
			return 0;
		}
		double up = .18 + .30 * hash(seed);
		double u = since / Math.sqrt(8 * up / 17);
		return u < 1 ? up * 4 * u * (1 - u) : 0;
	}

	/** A heap of gold in a corner. */
	private void hoard(Things things, double t, double there, int corner) {
		int sx = corner % 2 == 0 ? 1 : -1;
		int sz = corner < 2 ? 1 : -1;
		double cx = sx > 0 ? place.left : place.rightWall;
		double cz = sz > 0 ? place.back : place.front;
		for (int i = 0; i < 20; i++) {
			double seed = corner * 31 + i;
			boolean coin = i > 9;
			double from = .5 + (corner < 2 ? 0 : .7) + hash(seed) * .6;
			double k = ease(ramp(t, from, from + .35)) * there;
			if (k <= 0) {
				continue;
			}
			double a = hash(seed * 1.7) * Math.PI / 2;
			double r = i == 0 ? .3 : coin ? .9 + hash(seed * 2.3) * .9 : .35 + hash(seed * 2.3) * .95;
			double x = cx + sx * (.25 + Math.cos(a) * r);
			double z = cz + sz * (.25 + Math.sin(a) * r);
			double y = hop(t, Math.hypot(x, z), seed) * (coin ? 1.4 : .6);
			Matrix4d m = place.frame(x, y, z).rotateY(hash(seed * 3.1) * 6);
			if (coin) {
				things.block(GOLD, m.rotateX((hash(seed * 4.3) - .5) * .5), .20 * k, .06, .20 * k);
			} else {
				double big = i == 0 ? 1.0 : .85 - r * .42;
				things.block(i % 4 == 2 ? RAW : GOLD, m.rotateX((hash(seed * 4.3) - .5) * .35).rotateZ((hash(seed * 5.9) - .5) * .35), big, (i == 0 ? 1.15 : big * .8) * k, big);
			}
		}
	}

	/** A lantern on a chain between the wall and the middle; it swings when the ground shakes. */
	private void lamp(Things things, double t, double there, int i) {
		double k = ease(ramp(t, 1.0 + i * .12, 1.6 + i * .12)) * there;
		if (k <= 0) {
			return;
		}
		double since = Math.max(0, t - LAND);
		double swing = .03 * Math.sin(t * 1.6 + i) + (t > LAND ? .22 * Math.exp(-1.1 * since) * Math.sin(since * 5.5) : 0);
		double x = i % 2 == 0 ? place.left + 2.6 : place.rightWall - 2.6;
		double z = i < 2 ? place.back + 3.2 : place.front - 3.2;
		Matrix4d m = place.frame(x, place.top, z).rotateX(swing * Math.cos(i * 2.0)).rotateZ(swing);
		double long_ = clamp(place.top - 4, .4, 1.5) * k;
		things.block(CHAIN, new Matrix4d(m).translate(0, -long_, 0), 1.2, long_, 1.2);
		things.bright(LANTERN, new Matrix4d(m).translate(0, -long_ - 1.15, 0), 1.25, 1.2 * k, 1.25);
	}

	/** The floor where it has landed: plates thrown up on edge, and gold that has jumped out of the joints. All of it is gone at the end. */
	private void broken(Things things, double t) {
		double since = t - LAND;
		double gone = ease(ramp(t, UPRIGHT + .1, length - .15));
		double up = Maths.out3(ramp(since, 0, .09)) * (1 - gone);
		for (int i = 0; i < 11 && up > .01; i++) {
			double a = (i + hash(i * 1.3) * .5) / 11 * Maths.TAU;
			double r = 1.35 + hash(i * 2.7) * .5;
			double size = .55 + hash(i * 3.3) * .4;
			things.block(i % 3 == 0 ? SMOOTH : BRICKS, place.frame(Math.cos(a) * r, -size * .55 + .30 * up, .35 + Math.sin(a) * r).rotateY(-a + Math.PI / 2).rotateX(.55 * up), size * 1.2, size * .55, size);
		}
		for (int i = 0; i < 30; i++) {
			double a = hash(i * 1.9) * Maths.TAU;
			double r = .6 + hash(i * 2.9) * 1.2;
			double vy = 3 + hash(i * 3.7) * 4;
			double out = 1 + hash(i * 4.1) * 2.6;
			double lands = 2 * vy / 17;
			double flown = Math.min(since, lands);
			double small = 1 - ease(ramp(t, UPRIGHT + hash(i) * .5, UPRIGHT + .5 + hash(i) * .6));
			if (small > .02) {
				things.block(GOLD, place.frame(Math.cos(a) * (r + out * flown), .02 + Math.max(0, vy * flown - 8.5 * flown * flown), .35 + Math.sin(a) * (r + out * flown))
						.rotateY(a * 3 + flown * 9).rotateX(since < lands ? since * 14 : 0), .19 * small, .05, .19 * small);
			}
		}
	}
}
