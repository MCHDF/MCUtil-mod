package io.github.mchdf.mcutil.client.entrance;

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
import net.minecraft.core.Direction;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4d;

/**
 * 늪지 마녀: the room turns into a crooked hut in the swamp. A cauldron comes down on its chain, three bottles jump off the
 * shelves into it, and with each of them the brew changes its colour and boils up higher. It bursts into purple smoke; the
 * cauldron is gone, and out of the smoke the witch comes tripping and cackles, and dashes a bottle to the floor.
 */
final class SwampWitch extends Entrance {
	private static final BlockState SPRUCE = Blocks.SPRUCE_PLANKS.defaultBlockState();
	private static final BlockState DARK = Blocks.DARK_OAK_PLANKS.defaultBlockState();
	private static final BlockState LOG = Blocks.DARK_OAK_LOG.defaultBlockState();
	private static final BlockState BEAM = Blocks.SPRUCE_LOG.defaultBlockState();
	private static final BlockState MOSS = Blocks.MOSS_BLOCK.defaultBlockState();
	private static final BlockState STONE = Blocks.MOSSY_COBBLESTONE.defaultBlockState();
	private static final BlockState CORK = Blocks.STRIPPED_OAK_LOG.defaultBlockState();
	private static final BlockState WEB = Blocks.COBWEB.defaultBlockState();
	private static final BlockState CAULDRON = Blocks.CAULDRON.defaultBlockState();
	private static final BlockState CHAIN = Blocks.IRON_CHAIN.defaultBlockState();
	private static final BlockState FIRE = Blocks.FIRE.defaultBlockState();
	private static final BlockState LANTERN = Blocks.LANTERN.defaultBlockState().setValue(BlockStateProperties.HANGING, true);
	private static final BlockState CANDLES = Blocks.CANDLE.defaultBlockState().setValue(BlockStateProperties.CANDLES, 3).setValue(BlockStateProperties.LIT, true);
	private static final BlockState BARREL = Blocks.BARREL.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.UP);
	private static final BlockState BOOKS = Blocks.BOOKSHELF.defaultBlockState();
	private static final BlockState STAND = Blocks.BREWING_STAND.defaultBlockState();
	private static final BlockState VINE = Blocks.CAVE_VINES_PLANT.defaultBlockState();
	private static final BlockState VINE_TIP = Blocks.CAVE_VINES.defaultBlockState();
	private static final BlockState[] HERBS = {Blocks.DEAD_BUSH.defaultBlockState(), Blocks.FERN.defaultBlockState(), Blocks.ALLIUM.defaultBlockState(),
			Blocks.TALL_DRY_GRASS.defaultBlockState(), Blocks.AZURE_BLUET.defaultBlockState(), Blocks.WARPED_ROOTS.defaultBlockState()};
	private static final BlockState[] MUSHROOMS = {Blocks.BROWN_MUSHROOM.defaultBlockState(), Blocks.RED_MUSHROOM.defaultBlockState()};
	private static final DyeColor[] DYES = {DyeColor.GREEN, DyeColor.LIGHT_GRAY, DyeColor.RED, DyeColor.PURPLE, DyeColor.CYAN, DyeColor.ORANGE, DyeColor.BLUE, DyeColor.YELLOW};

	private static final Light LAMP = Light.of(0xFFB45E, 1);
	private static final Light SMOKE = Light.of(0x7A46B8, .20);
	private static final Light STEAM = Light.of(0x9AA89A, .12);
	private static final Light PALE = Light.of(0xE6CFFF, 1);
	/** The brew before anything is in it, with the green, the grey and the red bottle, and in the end. */
	private static final Light[] BREW = {Light.of(0x4F8C7C, 1.2), Light.of(0x7BE04A, 1.8), Light.of(0xC3CCD6, 1.3), Light.of(0xFF3B2C, 2.0), Light.of(0xB65CFF, 2.4)};
	private static final BlockState[] FOAM = {solid(DyeColor.CYAN), solid(DyeColor.LIME), solid(DyeColor.LIGHT_GRAY), solid(DyeColor.RED), solid(DyeColor.PURPLE)};
	private static final BlockState[] BUBBLE = {glass(DyeColor.CYAN), glass(DyeColor.LIME), glass(DyeColor.LIGHT_GRAY), glass(DyeColor.RED), glass(DyeColor.PURPLE)};

	private static final double LANDS = 1.15;
	private static final double LIT = 1.3;
	/** When the three bottles plunge into it, and how long they fly. */
	private static final double[] PLUNGE = {2.05, 2.62, 3.19};
	private static final double FLIGHT = .62;
	private static final double OVER = 3.45;
	private static final double BURST = 4.0;
	private static final double WALK = 4.25;
	private static final double HALT = 5.55;
	private static final double SMASH = 6.62;
	/** The cauldron: how wide and high it is, and how high it stands over its fire. */
	private static final double WIDE = 2.7;
	private static final double HIGH = 1.75;
	private static final double STANDS = .22;
	/** Her steps are half as long as others'. */
	private static final double TRIP = .5;

	private int steps;

	SwampWitch() {
		super(7.2, 2.6);
	}

	private static BlockState solid(DyeColor dye) {
		return Blocks.CONCRETE.pick(dye).defaultBlockState();
	}

	private static BlockState glass(DyeColor dye) {
		return Blocks.STAINED_GLASS.pick(dye).defaultBlockState();
	}

	private double hearth() {
		return place.back * .54;
	}

	@Override
	void terrain() {
		// What boils over runs from the hearth through all the lines.
		inlay = new Inlay("swamp_witch", terrain, BURST, 10, 0, hearth());
		terrain.turn(cell -> {
			double patch = noise(cell.x() * .5 + 17) * .5 + noise(cell.z() * .5 + 83) * .5 + (cell.n() - .5) * .3;
			if (cell.floor()) {
				double edge = Math.min(Math.min(cell.x() - place.left, place.rightWall - cell.x()), Math.min(cell.z() - place.back, place.front - cell.z()));
				// Boards of two woods beside each other; the swamp has come in along the walls only.
				return edge < 1 && patch > .42 ? cell.n() < .6 ? MOSS : STONE : Math.floorMod((int) Math.floor(cell.x() + 100), 3) == 0 || cell.n() < .12 ? DARK : SPRUCE;
			}
			if (cell.ceiling()) {
				return Math.floorMod((int) Math.floor(cell.z() + 100), 4) == 0 ? LOG : patch > .68 ? MOSS : DARK;
			}
			double along = cell.z() < place.back || cell.z() > place.front ? cell.x() : cell.z();
			if (Math.floorMod((int) Math.round(along + 100), 5) == 0) {
				return LOG;
			}
			return cell.row() == 0 ? STONE : patch > .60 && cell.row() < 3 + cell.n() * 3 ? MOSS : cell.n() < .16 ? DARK : SPRUCE;
		}, cell -> cell.from(0, hearth()) / 12 + cell.other(1) * .4 + (cell.wall() ? .15 + cell.row() * .07 : cell.ceiling() ? .45 : 0));
	}

	@Override
	void cues(double[] cues, double t) {
		// The bottle breaks before her, not where the light came from: this wave starts at a place of its own.
		cues[0] = Math.max(0, t - SMASH) * 13;
		cues[1] = ramp(t, SMASH, SMASH + .05) * (1 - ramp(t, SMASH + .3, SMASH + 1.8));
		cues[2] = 1.35;
	}

	// ---- the brew ----

	/** How many bottles are in it, with the change from one colour to the next in between; 4 is the purple in the end. */
	private double stage() {
		double k = 0;
		for (double plunge : PLUNGE) {
			k += ramp(t, plunge, plunge + .2);
		}
		return k + ramp(t, OVER, OVER + .3);
	}

	private Light brew() {
		double k = stage();
		int i = (int) Math.min(3, Math.floor(k));
		return BREW[i].mix(BREW[i + 1], k - i);
	}

	/** How high it boils, 1 being the rim. */
	private double boil() {
		double high = .66 + .06 * Math.sin(t * 5);
		for (int i = 0; i < 3; i++) {
			double u = t - PLUNGE[i];
			if (u > 0) {
				high += .15 * (1 - Math.exp(-7 * u)) + .30 * Math.exp(-4 * u) * Math.sin(Math.min(Math.PI, u * 9));
			}
		}
		return high + .42 * ease(ramp(t, OVER, BURST));
	}

	/** Where the cauldron hangs while it comes down, 0 once it stands. */
	private double lifted() {
		double u = ramp(t, .3, LANDS);
		return t < LANDS ? (place.top + .3) * (1 - u) * (1 - u * .35) : .10 * Math.max(0, Math.sin((t - LANDS) * 16)) * Math.exp(-(t - LANDS) * 8);
	}

	/** The shelf from which bottle number {@code i} jumps, as its place in {@link #shelf}. */
	private static final int[] FROM = {1, 5, 11};

	private Vec3 bottle(int i, double u) {
		Matrix4d m = shelf(FROM[i]).translate(-.35, .1, 0);
		Vec3 from = place.here(new Vec3(m.m30(), m.m31(), m.m32()));
		double y = lerp(from.y, STANDS + HIGH * .7, u) + 2.5 * 4 * u * (1 - u) * .55;
		return new Vec3(lerp(from.x, 0, u), y, lerp(from.z, hearth(), u));
	}

	@Override
	void play(Scene s, double dt) {
		cooking(s, dt);
		double from = hearth() + .3;
		double k = glide(WALK, HALT);
		double walked = -from * k;
		double stride = Math.min(ramp(t, WALK, WALK + .2), 1 - ramp(t, HALT - .15, HALT));
		stand(s, 0, 0, from + walked, 0);
		if (t < BURST + .1) {
			gone(s);
		}
		witch(s, walked, stride);
		int step = (int) Math.floor(walked / TRIP + .5);
		if (step != steps && t < HALT) {
			steps = step;
			Vec3 foot = place.at(step % 2 == 0 ? .14 : -.14, .05, from + walked);
			s.sound(foot, Clip.WOOD_HIT, .16, rnd(.8, 1.1));
			s.sound(foot, Clip.CLOTH_EQUIP, .30, rnd(.8, 1.1));
			s.burst(foot, 2, Burst.of(SMOKE).kind(Burst.Kind.SMOKE).speed(.8).up(.3).life(.8).size(.26).drag(3).gravity(0).dark(.6));
		}
		if (at(BURST + .25)) {
			s.sound(place.at(0, 1.5, from), Clip.WITCH, .8, .75);
		}
		if (at(HALT - .02)) {
			s.sound(place.at(0, 1.6, 0), Clip.CACKLE, 1, .82);
		}
		if (during(SMASH - .45, SMASH - .1)) {
			Vec3 at = inHand();
			double h = t * 26;
			s.burst(place.at(at.x + Math.cos(h) * .3, at.y + .15, at.z + Math.sin(h) * .3), Maths.count(90, dt), Burst.of(BREW[4], PALE).speed(.3).life(.45).size(.04).gravity(1));
		}
		if (at(SMASH - .26)) {
			s.sound(place.at(0, 1.8, 0), Clip.THROW, .4, .8);
			s.sound(place.at(0, 1.6, 0), Clip.WITCH, .6, .85);
		}
		if (at(SMASH)) {
			smash(s);
		}
	}

	/** Bent and swaying as she trips along, thrown back as she cackles, then her whole body goes into the throw. */
	private void witch(Scene s, double walked, double stride) {
		double sway = Math.sin(walked / TRIP * Math.PI);
		double laugh = ramp(t, HALT - .1, HALT + .12) * (1 - ramp(t, SMASH - .52, SMASH - .4));
		double shaking = laugh * Math.sin(t * 34);
		double back = way(SMASH - .50, SMASH - .16) * (1 - ramp(t, SMASH - .12, SMASH - .02));
		double down = ramp(t, SMASH - .12, SMASH - .02) * (1 - way(SMASH + .16, length));
		s.tumble(boss(), 0, -.20 * stride + .16 * laugh + .20 * back - .34 * down, .09 * sway * stride);
		move(s, walked / TRIP, stride * .62, limbs -> {
			limbs.move("root", 0, -Math.abs(Math.cos(walked / TRIP * Math.PI)) * 1.1 * stride - .5 * Math.abs(shaking), 0);
			limbs.turn("head", .16 * stride - .42 * laugh + .10 * shaking - .30 * back + .10 * down, .16 * sway * stride, .12 * Math.sin(t * 9) * laugh);
			limbs.turn("arms", -.18 * Math.abs(sway) * stride + .10 * shaking - 1.6 * back + .30 * down, 0, 0);
			limbs.turn("nose", .10 * shaking, 0, 0);
		});
	}

	/** Where the bottle is that floats up out of her sleeves, past her face and over her hat, until it bursts before her. */
	private Vec3 inHand() {
		double back = way(SMASH - .50, SMASH - .16);
		double u = ramp(t, SMASH - .10, SMASH);
		return new Vec3(-.50 * Math.sin(Math.PI * back), lerp(lerp(1.05, 2.30, back), .1, u * u), lerp(lerp(.52, .34, back), 1.35, u));
	}

	private void cooking(Scene s, double dt) {
		Vec3 pot = place.at(0, STANDS + HIGH, hearth());
		if (at(.05)) {
			s.sound(place.at(0, 3, -4), Clip.CREAK, .7, .5);
			for (double w = .05; w < 1.7; w += .15) {
				s.cue(w, () -> s.sound(place.at(rnd(-8, 8), rnd(0, 6), rnd(-8, 8)), rnd(0, 1) < .6 ? Clip.WOOD : Clip.WOOD_HIT, rnd(.25, .45), rnd(.5, .75)));
			}
			for (double w = .25; w < LANDS; w += .13) {
				s.cue(w, () -> s.sound(place.at(0, 5, hearth()), rnd(0, 1) < .5 ? Clip.CHAIN : Clip.LINK, rnd(.4, .6), rnd(.5, .7)));
			}
		}
		if (at(LANDS)) {
			s.sound(pot, Clip.HEAVY_CORE, .9, .5);
			s.sound(pot, Clip.IRON_HIT, .5, .5);
			s.shake(.4);
			for (int i = 0; i < 18; i++) {
				double h = i / 18.0 * Maths.TAU;
				s.burst(place.at(Math.cos(h) * 1.2, .1, hearth() + Math.sin(h) * 1.2), 1, Burst.of(STEAM).kind(Burst.Kind.SMOKE).towards(place.way(Math.cos(h), .1, Math.sin(h)), .1).speed(3).life(.9)
						.size(.45).drag(3).gravity(0).dark(.7));
			}
			s.cue(.12, () -> s.sound(place.at(0, 5, hearth()), Clip.CHAIN, .6, .6));
		}
		if (at(LIT)) {
			s.sound(pot, Clip.IGNITE, .7, .6);
			s.sound(pot, Clip.SIMMER, .7, .55);
			for (double w = .1; w < BURST - LIT; w += .5) {
				s.cue(w, () -> s.sound(pot, Clip.CRACKLE, .5, rnd(.7, .9)));
				s.cue(w + .2, () -> s.sound(pot, Clip.BUBBLE_POP, rnd(.5, .8), rnd(.5, .7)));
			}
		}
		for (int i = 0; i < 3; i++) {
			Light c = BREW[i + 1];
			double leaves = PLUNGE[i] - FLIGHT;
			if (at(leaves - .22)) {
				Vec3 at = bottle(i, 0);
				s.sound(place.at(at.x, at.y, at.z), Clip.BOTTLE, .5, .7);
				s.cue(.10, () -> s.sound(place.at(at.x, at.y, at.z), Clip.WOOD_CLICK, .5, .9));
			}
			if (at(leaves)) {
				Vec3 at = bottle(i, 0);
				s.sound(place.at(at.x, at.y, at.z), Clip.SWEEP, .35, rnd(.8, .95));
			}
			if (t > leaves && t < PLUNGE[i]) {
				Vec3 at = bottle(i, ramp(t, leaves, PLUNGE[i]));
				s.burst(place.at(at.x, at.y + .2, at.z), Maths.count(70, dt), Burst.of(c.times(.8)).speed(.5).life(.6).size(.05).gravity(2));
			}
			if (at(PLUNGE[i])) {
				s.sound(pot, Clip.SPLASH, .7, rnd(.6, .7));
				s.sound(pot, Clip.FIZZ, .30, .6);
				s.sound(pot, Clip.BREW, .8, .6);
				s.shake(.12 + i * .06);
				s.burst(pot, 46, Burst.of(c, c.times(.5)).towards(Maths.UP, .4).speed(5.5).life(.9).size(.06).gravity(10).drag(.4));
				s.burst(pot, 10, Burst.of(c.times(.09)).kind(Burst.Kind.SMOKE).speed(1.2).up(2).life(1.3).size(.7).drag(2).gravity(-.5).dark(.5));
			}
		}
		if (during(LIT, BURST)) {
			Light c = brew();
			double wild = 1 + stage() * .6;
			s.burst(place.at(rnd(-.8, .8), STANDS + HIGH * boil(), hearth() + rnd(-.8, .8)), Maths.count(16 * wild, dt), Burst.of(c.times(.7)).speed(.8).up(1.6 + stage() * .5).life(.7).size(.045).gravity(6));
			if (Maths.chance(7, dt)) {
				s.burst(place.at(rnd(-.7, .7), STANDS + HIGH, hearth() + rnd(-.7, .7)), 1, Burst.of(STEAM.mix(c.times(.06), .6)).kind(Burst.Kind.SMOKE).speed(.3).up(1.3).life(1.8).size(.6).drag(.6).gravity(-.3).dark(.4));
			}
			if (t > OVER && Maths.chance(16, dt)) {
				s.shake(.10 + .22 * ramp(t, OVER, BURST));
			}
		}
		if (at(OVER)) {
			s.sound(pot, Clip.BUBBLES, .9, .7);
			s.sound(pot, Clip.SIMMER, .9, .7);
			for (double w = 0; w < BURST - OVER; w += .09) {
				s.cue(w, () -> s.sound(pot, Clip.IRON_TRAPDOOR, .25, rnd(.5, .7)));
			}
			s.cue(.15, () -> s.sound(place.at(0, 0, hearth()), Clip.FIZZ, .5, .5));
		}
		if (at(BURST)) {
			bursts(s, pot);
		}
	}

	private void bursts(Scene s, Vec3 pot) {
		s.sound(pot, Clip.EXPLOSION, .6, .7);
		s.sound(pot, Clip.GUST, .7, .5);
		s.sound(pot, Clip.FIZZ, .4, .5);
		s.cue(.1, () -> s.sound(pot, Clip.HEAVY_SPLASH, .5, .7));
		s.shake(.7);
		Light c = BREW[4];
		s.wave(place.at(0, .08, hearth()), 7, c.times(.12)).life(.8).bend(.05);
		s.burst(pot, 70, Burst.of(c, BREW[1], BREW[3]).speed(8).up(2.5).life(1.1).size(.06).gravity(9).drag(.6));
		for (int i = 0; i < 70; i++) {
			double h = hash(i * 2.7) * Maths.TAU;
			double out = hash(i * 4.3);
			s.burst(place.at(Math.cos(h) * out, .3 + hash(i * 6.1) * 2.2, hearth() + Math.sin(h) * out), 1, Burst.of(SMOKE, SMOKE.times(.6)).kind(Burst.Kind.SMOKE)
					.towards(place.way(Math.cos(h), .25, Math.sin(h)), .25).speed(rnd(3, 8)).life(rnd(1.2, 2.2)).size(1.15).drag(2.4).gravity(-.15).dark(.85));
		}
	}

	private void smash(Scene s) {
		Vec3 at = place.at(0, .08, 1.35);
		s.sound(at, Clip.GLASS, .9, .7);
		s.sound(at, Clip.SHARDS, .7, .8);
		s.sound(at, Clip.SPLASH, .6, .7);
		s.sound(at, Clip.EXPLOSION, .30, .7);
		s.cue(.08, () -> s.sound(at, Clip.FIZZ, .5, .6));
		s.cue(.30, () -> s.sound(at, Clip.BUBBLES, .5, .8));
		s.shake(.6);
		s.wave(at, 9, BREW[4].times(.13)).life(.85).bend(.05);
		crumbs(glass(DyeColor.PURPLE), at, 24, .2, 3.2, new Vec3(0, 2.4, 0));
		for (int i = 1; i < 5; i++) {
			s.burst(at, 26, Burst.of(BREW[i]).towards(Maths.UP, .75).speed(rnd(6, 8)).life(1).size(.055).gravity(10).drag(.4));
		}
		for (int i = 0; i < 44; i++) {
			double h = i / 44.0 * Maths.TAU;
			Light c = i % 4 == 0 ? BREW[1].times(.05) : i % 4 == 2 ? BREW[3].times(.05) : SMOKE;
			s.burst(at.add(Math.cos(h) * .4, .15, Math.sin(h) * .4), 1, Burst.of(c).kind(Burst.Kind.SMOKE).towards(new Vec3(Math.cos(h), .12, Math.sin(h)), .15).speed(rnd(4, 9)).life(1.5).size(.65)
					.drag(2.2).gravity(-.1).dark(.7));
		}
	}

	// ---- light ----

	@Override
	public void draw(Scene s, Draw d, Post post) {
		double k = ramp(t, .2, 1.4) * (1 - ramp(t, SMASH + .3, length + after));
		post.tint(1.04, 1.0, .86, k * .7);
		for (int i = 0; i < 4; i++) {
			Vec3 at = lantern(i);
			double on = ramp(t, .9 + i * .16, 1.0 + i * .16) * (1 - ramp(t, length, length + after));
			double waver = .8 + .3 * noise(t * 6 + i * 9);
			d.lamp(place.at(at.x, place.top - at.y - .5, at.z), 6, LAMP.times(.42 * on * waver));
			d.glow(place.at(at.x, place.top - at.y - .30, at.z), .7, LAMP.times(.35).fade(on * waver), 0);
		}
		double z = hearth();
		Light c = brew();
		double hot = ramp(t, LIT, LIT + .3) * (1 - ramp(t, BURST + .1, BURST + .9));
		if (hot > 0) {
			double flash = 1;
			for (double plunge : PLUNGE) {
				flash += 1.2 * ramp(t, plunge, plunge + .04) * (1 - ramp(t, plunge + .05, plunge + .5));
			}
			flash += 2 * ramp(t, BURST - .15, BURST);
			d.lamp(place.at(0, STANDS + HIGH + .8, z + .3), 7 + stage(), c.times(.42 * hot * flash));
			d.lamp(place.at(0, .4, z + 1.7), 4, LAMP.times(.6 * hot * (.8 + .3 * noise(t * 8))));
			if (t < BURST) {
				d.quad(place.at(0, STANDS + HIGH * Math.min(.97, boil() + .02), z), place.way(WIDE * .37, 0, 0), place.way(0, 0, -WIDE * .37), c.times(.5), Style.WATER, 9, 2, 5);
				d.glow(place.at(0, STANDS + HIGH + .2, z), 2.2, c.times(.10 * flash).fade(hot), 0);
			}
		}
		for (int i = 0; i < 3; i++) {
			double leaves = PLUNGE[i] - FLIGHT;
			double there = ramp(t, leaves - .3, leaves - .05) * (1 - ramp(t, PLUNGE[i] - .03, PLUNGE[i]));
			if (there > 0) {
				Vec3 at = bottle(i, ramp(t, leaves, PLUNGE[i]));
				d.glow(place.at(at.x, at.y + .2, at.z), .55, BREW[i + 1].times(.35).fade(there), 0);
			}
		}
		smoke(d, z);
		double seen = ramp(t, BURST + .3, WALK + .4) * (1 - ramp(t, length, length + 1.6));
		shine(s, d, PALE, .62 * seen, 0);
		if (t > SMASH) {
			double pool = 1 - ramp(t, SMASH + .5, length + .6);
			d.lamp(place.at(0, .8, 1.35), 5, BREW[4].times(.5 * pool));
			d.flat(place.at(0, .03, 1.35), 1.1, BREW[4].times(.10).fade(pool), Style.SMOKE, .15, .3, 4);
		} else if (t > SMASH - .50) {
			Vec3 at = inHand();
			d.glow(place.at(at.x, at.y + .15, at.z), .5, BREW[4].times(.4).fade(ramp(t, SMASH - .50, SMASH - .35)), 0);
		}
	}

	/** So thick for a moment that nobody sees the cauldron go. */
	private void smoke(Draw d, double z) {
		double since = t - BURST;
		if (since <= 0 || since > 2.6) {
			return;
		}
		for (int i = 0; i < 40; i++) {
			double life = since / (1.5 + hash(i * 1.7) * 1.1);
			if (life >= 1) {
				continue;
			}
			double h = hash(i * 2.9) * Maths.TAU;
			double open = Maths.out3(since / 1.1);
			double out = Math.sqrt(hash(i * 5.3)) * lerp(1.0, 2.6, open);
			double y = .4 + hash(i * 7.1) * lerp(1.8, 3.4, open);
			d.smoke(place.at(Math.cos(h) * out, y, z + Math.sin(h) * out), lerp(1.3, 2.1, open), SMOKE.times(.7 + hash(i) * .6).fade(ramp(since, 0, .06)), Math.max(.02, life * .8), .92, i * 3.1);
		}
	}

	// ---- what stands and hangs in the hut ----

	private static final int SHELVES = 12;

	/** Shelves in pairs above each other, two pairs on each side wall and two behind. */
	private Matrix4d shelf(int i) {
		int pair = i / 2;
		int side = pair < 2 ? 0 : pair < 4 ? 1 : 2;
		double along = side == 2 ? pair == 4 ? .17 : .83 : pair % 2 == 0 ? .27 : .68;
		return place.wall(side, along + (hash(i * 3.7) - .5) * .02, i % 2 == 0 ? 1.75 + hash(i) * .2 : 3.05 + hash(i) * .3).translate(0, 0, .30).rotateZ((hash(i * 5.9) - .5) * .16);
	}

	/** A lantern's place, y being how far it hangs down. */
	private Vec3 lantern(int i) {
		return new Vec3((i % 2 == 0 ? place.left : place.rightWall) * .58, 1.0 + hash(i * 3.1) * .5, i < 2 ? place.back * .62 : place.front * .50);
	}

	@Override
	void build(Things things, double t, double there) {
		shelves(things, t, there);
		beams(things, t, there);
		corners(things, t, there);
		for (int i = 0; i < 4; i++) {
			double k = ease(ramp(t, .6 + i * .16, 1.0 + i * .16)) * there;
			if (k > 0) {
				Vec3 at = lantern(i);
				Matrix4d m = place.frame(at.x, place.top, at.z).rotateX(.05 * Math.sin(t * 1.6 + i * 2)).rotateZ(.05 * Math.cos(t * 1.3 + i));
				things.block(CHAIN, new Matrix4d(m).translate(0, -at.y * k, 0), 1, at.y * k, 1);
				things.bright(LANTERN, new Matrix4d(m).translate(0, -at.y * k - .9 * k, 0), k, k, k);
			}
		}
		if (t < BURST + .14) {
			cauldron(things);
		}
		for (int i = 0; i < 3; i++) {
			double leaves = PLUNGE[i] - FLIGHT;
			double k = ease(ramp(t, 1.0 + i * .1, 1.3 + i * .1));
			if (t < PLUNGE[i] && k > 0) {
				// It rattles on its shelf before it jumps, and turns over in the air.
				double u = ramp(t, leaves, PLUNGE[i]);
				double rattle = ramp(t, leaves - .25, leaves - .02) * (u > 0 ? 0 : 1);
				Vec3 at = bottle(i, u);
				vial(things, place.frame(at.x, at.y + .06 * rattle * Math.abs(Math.sin(t * 40)), at.z).translate(0, .25, 0).rotateZ(u * 9 + rattle * .2 * Math.sin(t * 50)).rotateX(u * 3).translate(0, -.25, 0),
						DYES[i], 1.6 * k, true);
			}
		}
		if (t > SMASH - .50 && t < SMASH) {
			Vec3 at = inHand();
			vial(things, place.frame(at.x, at.y, at.z).rotateX(5 * ramp(t, SMASH - .10, SMASH)), DyeColor.PURPLE, 1.35 * ease(ramp(t, SMASH - .50, SMASH - .38)), true);
		}
	}

	/** A bottle of coloured glass with something in it and a cork. */
	private void vial(Things things, Matrix4d m, DyeColor dye, double size, boolean shining) {
		if (size <= .02) {
			return;
		}
		Matrix4d at = new Matrix4d(m).scale(size);
		if (shining) {
			things.bright(solid(dye), new Matrix4d(at).translate(0, .02, 0), .17, .19, .17);
		} else {
			things.block(solid(dye), new Matrix4d(at).translate(0, .02, 0), .17, .19, .17);
		}
		things.block(glass(dye), at, .23, .28, .23);
		things.block(CORK, new Matrix4d(at).translate(0, .27, 0), .09, .13, .09);
	}

	private void shelves(Things things, double t, double there) {
		for (int i = 0; i < SHELVES; i++) {
			double k = ease(ramp(t, .55 + hash(i * 2.3) * .7, .95 + hash(i * 2.3) * .7)) * there;
			if (k <= 0) {
				continue;
			}
			Matrix4d m = shelf(i).translate(0, 0, -.6 * (1 - k));
			things.block(DARK, new Matrix4d(m).translate(0, -.1, 0), 2.7, .10, .56);
			for (int side = -1; side <= 1; side += 2) {
				things.block(BEAM, new Matrix4d(m).translate(side * 1.05, -.42, -.18), .12, .34, .16);
			}
			for (int j = 0; j < 4; j++) {
				int n = i * 4 + j;
				if ((i == FROM[0] || i == FROM[1] || i == FROM[2]) && j == 1) {
					continue;
				}
				double pop = ease(ramp(t, 1.0 + hash(n * 1.9) * .8, 1.2 + hash(n * 1.9) * .8)) * there;
				Matrix4d at = new Matrix4d(m).translate(-1.02 + j * .68 + (hash(n * 3.3) - .5) * .18, 0, (hash(n * 4.1) - .5) * .12).rotateY(hash(n * 2.2) * 1.2 - .6);
				double what = hash(n * 7.7);
				if (pop <= 0) {
					continue;
				}
				if (what < .62) {
					vial(things, at, DYES[(int) (hash(n * 5.1) * DYES.length)], pop * (1.1 + hash(n) * .7), false);
				} else if (what < .76) {
					things.bright(CANDLES, at, .9 * pop, .9 * pop, .9 * pop);
				} else if (what < .88) {
					things.block(MUSHROOMS[n % 2], at, .7 * pop, .7 * pop, .7 * pop);
				} else {
					things.block(BOOKS, at, .42 * pop, .46 * pop, .34 * pop);
				}
			}
		}
	}

	/** Slanting posts and beams that no carpenter has seen, with herbs, webs and vines hanging from them. */
	private void beams(Things things, double t, double there) {
		double wide = place.rightWall - place.left;
		double deep = place.front - place.back;
		for (int i = 0; i < 6; i++) {
			double k = ease(ramp(t, .3 + i * .12, 1.0 + i * .12)) * there;
			if (k <= 0) {
				continue;
			}
			double side = i % 2 == 0 ? 1 : -1;
			double lean = side * (.10 + hash(i * 3.9) * .10);
			// None in the middle of a wall, where a way out may be.
			double along = i / 2 == 0 ? 0 : i / 2 == 1 ? .39 : 1;
			Matrix4d m = place.frame((i % 2 == 0 ? place.left : place.rightWall) + side * .3, -(place.top + 1) * (1 - k), lerp(place.back + 1.2, place.front - 1.2, along) + hash(i) * .6 - .3)
					.rotateZ(-lean).rotateX((hash(i * 7.1) - .5) * .14);
			for (int y = 0; y < 4; y++) {
				things.block(BEAM, new Matrix4d(m).translate(0, y * 1.9 - .2, 0), .46 - y * .03, 1.9, .46 - y * .03);
			}
		}
		for (int i = 0; i < 3; i++) {
			double k = ease(ramp(t, .7 + i * .15, 1.4 + i * .15)) * there;
			if (k <= 0) {
				continue;
			}
			Matrix4d m = place.frame(place.left - .3, place.top - .42 + .6 * (1 - k) + hash(i * 2.9) * .15, lerp(place.back + 2.6, place.front - 2.4, i / 2.0)).rotateY((hash(i * 3.3) - .5) * .12)
					.rotateZ((hash(i * 5.7) - .5) * .05).rotateZ(-Math.PI / 2);
			int parts = (int) Math.ceil(wide / 2.4);
			for (int p = 0; p < parts; p++) {
				things.block(BEAM, new Matrix4d(m).translate(0, p * (wide + .6) / parts, 0), .48, (wide + .6) / parts + .01, .48);
			}
		}
		for (int i = 0; i < 24; i++) {
			// Bundles of herbs, head down.
			double k = ease(ramp(t, 1.1 + hash(i * 1.7) * .8, 1.5 + hash(i * 1.7) * .9)) * there;
			double x = place.left + wide * (.06 + .88 * ((i % 8) + .5 * hash(i * 2.1) + .25) / 8);
			if (k > 0) {
				double size = (.75 + hash(i * 6.3) * .35) * k;
				things.block(HERBS[i % HERBS.length], place.frame(x, place.top - .55, lerp(place.back + 2.6, place.front - 2.4, (i / 8) / 2.0) + .1).rotateX(Math.PI + .07 * Math.sin(t * 1.2 + i * 1.7))
						.rotateY(hash(i) * 3), size, size, size);
			}
		}
		for (int i = 0; i < 12; i++) {
			// Webs in the corners under the ceiling.
			double k = ease(ramp(t, 1.0 + hash(i * 2.7) * .7, 1.7 + hash(i * 2.7) * .9)) * there;
			if (k > 0) {
				double size = (1 + hash(i * 4.4) * .8) * k;
				double x = i % 2 == 0 ? place.left + .45 : place.rightWall - .45;
				double z = i < 4 ? i < 2 ? place.back + .45 : place.front - .45 : place.back + deep * hash(i * 9.1);
				things.block(WEB, place.frame(x, place.top - size * .95, z).rotateY(hash(i * 3.1) * 3), size, size, size);
			}
		}
		for (int i = 0; i < 12; i++) {
			double k = ease(ramp(t, 1.2 + hash(i * 2.9) * .9, 2.0 + hash(i * 2.9) * 1.4)) * there;
			int long_ = 1 + (int) (hash(i * 8.9) * 2.9);
			Matrix4d m = place.wall(i % 3, .04 + .92 * hash(i * 6.7), place.top).translate(0, 0, .3);
			for (int y = 0; y < long_ && k > 0; y++) {
				things.block(y == long_ - 1 ? VINE_TIP : VINE, new Matrix4d(m).translate(0, -(y + 1) * k, 0), .9, k, .9);
			}
		}
	}

	/** What a witch keeps: barrels, books, a stand, and mushrooms that came by themselves. */
	private void corners(Things things, double t, double there) {
		double k = ease(ramp(t, .7, 1.3)) * there;
		if (k <= 0) {
			return;
		}
		Matrix4d left = place.frame(place.left + .75, 0, place.back + .75);
		things.block(BARREL, new Matrix4d(left).rotateY(.3), k, k, k);
		things.block(BARREL, new Matrix4d(left).translate(1.05, 0, -.1).rotateY(-.2), .9 * k, .9 * k, .9 * k);
		things.block(BARREL, new Matrix4d(left).translate(.4, k, 0).rotateY(.7), .85 * k, .85 * k, .85 * k);
		Matrix4d right = place.frame(place.rightWall - .7, 0, place.back + .8);
		things.block(BOOKS, new Matrix4d(right).rotateY(-.15), 1.1 * k, k, .9 * k);
		things.block(BOOKS, new Matrix4d(right).translate(.02, k, 0).rotateY(.12).rotateZ(.06), k, .9 * k, .8 * k);
		things.block(DARK, new Matrix4d(right).translate(-1.3, .72 * k, -.1), 1.2, .1 * k, .8);
		things.block(BEAM, new Matrix4d(right).translate(-1.3, 0, -.1).rotateY(.4), .2, .74 * k, .2);
		things.block(STAND, new Matrix4d(right).translate(-1.3, .82 * k, -.1).rotateY(.5), .9 * k, .9 * k, .9 * k);
		Matrix4d door = place.frame(place.rightWall - .75, 0, place.front - .8);
		things.block(BARREL, new Matrix4d(door).rotateY(.5), k, k, k);
		things.bright(CANDLES, new Matrix4d(door).translate(0, k, 0), k, k, k);
		for (int i = 0; i < 16; i++) {
			double grown = ease(ramp(t, 1.3 + hash(i * 4.4), 1.7 + hash(i * 4.4))) * there;
			double size = (.6 + hash(i * 3.1) * .6) * grown;
			double along = hash(i * 5.9);
			if (grown > 0) {
				things.block(MUSHROOMS[i % 5 == 0 ? 1 : 0], place.wall(i % 4, along < .5 ? .04 + along * .72 : .24 + along * .72, 0).translate(0, 0, .3 + hash(i * 7.7) * .6), size, size, size);
			}
		}
	}

	private void cauldron(Things things) {
		double z = hearth();
		double up = lifted();
		if (t < .3) {
			return;
		}
		double swing = t < LANDS ? .10 * Math.sin(t * 7) * (1 - ramp(t, .9, LANDS)) : 0;
		double shaken = ramp(t, OVER - .1, BURST) * Math.sin(t * 47) * .035;
		// The logs it stands on, and the fire between them.
		double logs = ease(ramp(t, .5, 1.0));
		for (int i = 0; i < 5 && logs > 0; i++) {
			things.block(BEAM, place.frame(0, .02, z).rotateY(i * 1.257 + .3).translate(.75, .10, 0).rotateZ(-1.45), .24, 1.0 * logs, .24);
		}
		double burns = ease(ramp(t, LIT, LIT + .25));
		if (burns > 0) {
			for (int i = 0; i < 4; i++) {
				double h = i * Math.PI / 2 + .6;
				things.bright(FIRE, place.frame(Math.cos(h) * .85, .05, z + Math.sin(h) * .85).rotateY(h), .9, (.75 + .15 * Math.sin(t * 11 + i * 2)) * burns, .9);
			}
		}
		Matrix4d m = place.frame(0, STANDS + up, z);
		m.translate(0, HIGH + 2, 0).rotateZ(swing).translate(0, -HIGH - 2, 0).rotateZ(shaken).rotateX(shaken * .8);
		things.block(CAULDRON, m, WIDE, HIGH, WIDE);
		// Its chains go up again once it stands.
		double pulled = (place.top + 2) * Math.pow(ramp(t, LANDS + .12, LANDS + .65), 2);
		if (pulled < place.top) {
			Matrix4d ring = new Matrix4d(m).translate(0, HIGH + 1.0 + pulled, 0);
			for (int side = -1; side <= 1; side += 2) {
				things.block(CHAIN, new Matrix4d(ring).rotateZ(side * 2.27), 1.3, 1.45, 1.3);
			}
			for (int y = 0; y < 7; y++) {
				if (STANDS + up + HIGH + 1 + pulled + y < place.top) {
					things.block(CHAIN, new Matrix4d(ring).translate(0, y, 0), 1.3, 1, 1.3);
				}
			}
		}
		if (t < LANDS) {
			return;
		}
		int stage = (int) Math.min(4, Math.floor(stage() + .5));
		double boil = boil();
		// Foam that heaves, and bubbles that come up out of it and pop.
		if (boil > .8) {
			for (int i = 0; i < 7; i++) {
				double h = i * 1.047;
				double out = i == 6 ? 0 : .62;
				double high = HIGH * (boil - .62) * (i == 6 ? 1.15 : .85 + .15 * Math.sin(t * 7 + i * 1.9));
				things.bright(FOAM[stage], new Matrix4d(m).translate(Math.cos(h) * out, HIGH * .62, Math.sin(h) * out).rotateY(h), .92, high, .92);
			}
		}
		for (int i = 0; i < 16; i++) {
			double life = (t * (1.3 + hash(i) * .9 + stage * .2) + hash(i * 3.7)) % 1;
			double cycle = Math.floor(t * (1.3 + hash(i) * .9 + stage * .2) + hash(i * 3.7));
			double h = hash(i * 2.3 + cycle) * Maths.TAU;
			double out = Math.sqrt(hash(i * 5.1 + cycle)) * .85;
			double size = (.22 + .34 * hash(i * 7.9 + cycle)) * Math.sin(Math.min(1, life * 1.25) * Math.PI / 2) * (life > .8 ? 0 : 1);
			if (size > 0) {
				things.bright(BUBBLE[stage], new Matrix4d(m).translate(Math.cos(h) * out, HIGH * boil - .12 + life * .35, Math.sin(h) * out).rotateY(h), size, size, size);
			}
		}
		double over = ramp(t, OVER, BURST);
		for (int i = 0; i < 12 && over > 0; i++) {
			// It runs down its sides.
			double down = ease(Maths.clamp(over * 1.6 - hash(i * 3.3) * .5)) * (HIGH - .1);
			double at = (i % 3 - 1) * .8 + (hash(i * 2.7) - .5) * .3;
			if (down > .02) {
				things.bright(FOAM[4], new Matrix4d(m).rotateY(i / 3 * Math.PI / 2).translate(at, HIGH - down + .03, WIDE / 2 + .03), .28 + hash(i * 4.9) * .3, down, .10);
			}
		}
	}
}
