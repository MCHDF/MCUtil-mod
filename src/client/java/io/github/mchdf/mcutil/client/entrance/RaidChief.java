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
import io.github.mchdf.mcutil.client.sound.Clip;
import net.minecraft.core.Direction;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4d;

/**
 * 약탈단 두목: the room turns into the raiders' camp behind a palisade. Something rams the far wall, three times and harder each
 * time; at the fourth blow it bursts, and the ravager charges in, slides to a stop before the party and roars, while the
 * pillager on its back shoots a bolt into the roof.
 */
final class RaidChief extends Entrance {
	private static final BlockState SPRUCE = Blocks.SPRUCE_LOG.defaultBlockState();
	private static final BlockState OAK = Blocks.DARK_OAK_LOG.defaultBlockState();
	private static final BlockState PEELED = Blocks.STRIPPED_OAK_LOG.defaultBlockState();
	private static final BlockState PLANKS = Blocks.SPRUCE_PLANKS.defaultBlockState();
	private static final BlockState BOARDS = Blocks.DARK_OAK_PLANKS.defaultBlockState();
	private static final BlockState NIGHT = Blocks.CONCRETE.pick(DyeColor.BLACK).defaultBlockState();
	private static final BlockState CANVAS = Blocks.WOOL.pick(DyeColor.GRAY).defaultBlockState();
	private static final BlockState SHADE = Blocks.WOOL.pick(DyeColor.BLACK).defaultBlockState();
	private static final BlockState PALE = Blocks.CONCRETE.pick(DyeColor.LIGHT_GRAY).defaultBlockState();
	private static final BlockState NOSE = Blocks.CONCRETE.pick(DyeColor.GRAY).defaultBlockState();
	private static final BlockState DIRT = Blocks.COARSE_DIRT.defaultBlockState();
	private static final BlockState MUD = Blocks.PACKED_MUD.defaultBlockState();
	private static final BlockState PODZOL = Blocks.PODZOL.defaultBlockState();
	private static final BlockState COBBLE = Blocks.COBBLESTONE.defaultBlockState();
	private static final BlockState IRON = Blocks.IRON_BLOCK.defaultBlockState();
	private static final BlockState HAY = Blocks.HAY_BLOCK.defaultBlockState();
	private static final BlockState BARREL = Blocks.BARREL.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.UP);
	private static final BlockState CRATE = Blocks.BARREL.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.SOUTH);
	private static final BlockState FENCE = Blocks.DARK_OAK_FENCE.defaultBlockState();
	private static final BlockState FIRE = Blocks.CAMPFIRE.defaultBlockState();
	private static final Light FLAMES = Light.of(0xFFD9A8, 2.2);
	private static final Light DUST = Light.of(0xB89A74, .15);
	private static final Light STEAM = Light.of(0xCFC4B4, .16);
	private static final Light SPARKS = Light.of(0xFFB45A, 3);
	private static final Light FRONT = Light.of(0xFFE2C0, 1);

	/** The three blows against the wall, how hard they are, and the one that breaks it. */
	private static final double[] THUDS = {1.3, 2.05, 2.8};
	private static final double[] HARD = {.32, .62, 1};
	private static final double BURST = 3.6;
	/** So long it runs, then it brakes, and then it stands. */
	private static final double BRAKE = 4.5;
	private static final double STILL = 5.15;
	private static final double REAR = 5.3;
	private static final double ROAR = 5.72;
	private static final double SHOT = 6.3;
	/** How far behind the wall it waits, so that its nose is just there. */
	private static final double NOSE_LONG = 2.1;
	/** The hole in the wall: half as wide, and how high. */
	private static final double WIDE = 2.25;
	private static final double HIGH = 4.1;
	private static final int POSTS = 7;
	private static final int PARTS = 3;
	private static final double FALL = 17;

	private int steps;

	RaidChief() {
		super(7.1, 2.5);
	}

	/** So many rows of the wall are palisade; what is above them is night. */
	private int rows() {
		return (int) Math.min(5, place.top - 1);
	}

	@Override
	void terrain() {
		// The blow that breaks the wall brands the ground, from the gate to the doorway, and the ravager runs in behind the light.
		inlay = new Inlay("raid_chief", terrain, BURST, 11, 0, place.back);
		terrain.turn(cell -> {
			if (cell.floor()) {
				double patch = noise(cell.x() * .5 + 30) * .5 + noise(cell.z() * .5 + 80) * .5 + (cell.n() - .5) * .4;
				double edge = Math.min(Math.min(cell.x() - place.left, place.rightWall - cell.x()), Math.min(cell.z() - place.back, place.front - cell.z()));
				return edge < 1.2 && cell.n() < .45 ? COBBLE : patch > .62 ? PODZOL : patch > .40 || Math.abs(cell.x()) < 1.6 && cell.n() < .7 ? DIRT : MUD;
			}
			if (cell.ceiling()) {
				// Canvas over beams.
				return Math.floorMod((int) Math.floor(cell.z() - place.back), 4) == 0 ? OAK.setValue(BlockStateProperties.AXIS, place.right.getAxis())
						: Math.floorMod((int) Math.floor(cell.x() - place.left), 4) < 2 ? CANVAS : SHADE;
			}
			double along = cell.z() < place.back || cell.z() > place.front ? cell.x() + 60 : cell.z() + 20 * Math.signum(cell.x());
			double trunk = hash(Math.round(along) * 1.73);
			return cell.row() >= rows() ? NIGHT : trunk < .42 ? SPRUCE : trunk < .88 ? OAK : PEELED;
		}, cell -> (cell.z() - place.back) / 10 + cell.other(1) * .3 + (cell.wall() ? cell.row() * .09 : cell.ceiling() ? .35 : 0));
	}

	/** The first number lets the mask on the ground open its throat and its eyes flare up; the roar runs from there to the doorway. */
	@Override
	void cues(double[] cues, double t) {
		cues[0] = ramp(t, ROAR - .06, ROAR + .08) * (1 - ease(ramp(t, ROAR + .7, length + 1)));
		cues[6] = -place.back + Math.max(0, t - ROAR) * 15;
		cues[7] = ramp(t, ROAR, ROAR + .05) * (1 - ramp(t, ROAR + .5, ROAR + 1.9));
	}

	// ---- the ravager's way ----

	/** Where it is in front of the wall, or still behind it. */
	private double z(double t) {
		double from = place.back - NOSE_LONG;
		double run = BRAKE - BURST;
		double slide = STILL - BRAKE;
		double pace = -from / (run + slide / 2);
		if (t < BRAKE) {
			return from + pace * Math.max(0, t - BURST);
		}
		double left = Math.max(0, STILL - t);
		return -pace / slide * left * left / 2;
	}

	@Override
	void play(Scene s, double dt) {
		wall(s);
		double z = z(t);
		double phase = (z - place.back + NOSE_LONG) / 3.3 * Maths.TAU;
		double run = ramp(t, BURST - .1, BURST) * (1 - ramp(t, BRAKE - .08, BRAKE + .08));
		double slide = ramp(t, BRAKE - .08, BRAKE + .10) * (1 - ease(ramp(t, STILL - .06, STILL + .16)));
		// Thrown forward and back again when it comes to a stop, and on its hind legs before it roars.
		double rock = Math.sin(ramp(t, STILL - .02, STILL + .3) * Math.PI * 2) * .07;
		double rear = way(REAR, REAR + .24) * (1 - ease(ramp(t, ROAR - .13, ROAR)));
		double lean = run * .09 * Math.sin(phase) + slide * .10 + rock - rear * .30;
		double y = run * .16 * Math.abs(Math.sin(phase * .5 + .6)) - slide * .20 + rear * .33;
		stand(s, 0, y, z, 0, lean);
		if (t < BURST - .06) {
			gone(s);
		}
		ravager(s, phase, run, slide, rear);
		for (int rider : others()) {
			pillager(s, rider, phase, run, rear);
		}
		int step = (int) Math.floor(phase / Math.PI);
		if (step != steps && t > BURST && t < BRAKE + .1) {
			steps = step;
			footfall(s, place.at(step % 2 == 0 ? .5 : -.5, .05, z + (step % 2 == 0 ? .6 : -1)));
		}
		if (during(BRAKE, STILL + .1)) {
			skid(s, dt, z);
		}
		if (at(BRAKE)) {
			Vec3 at = place.at(0, .3, z);
			s.sound(at, Clip.GRAVEL, .9, .5);
			s.sound(at, Clip.LONG_DIG, .8, .8);
			s.cue(.15, () -> s.sound(at, Clip.GRAVEL, .8, .6));
			s.cue(.35, () -> s.sound(at, Clip.RAVAGER_STEP, .7, .5));
			s.shake(.25);
		}
		if (at(ROAR)) {
			roar(s);
		}
		if (during(ROAR, ROAR + .65)) {
			breath(s, dt);
		}
		if (at(SHOT)) {
			shot(s);
		}
	}

	/** Gallops with both forelegs and both hind legs nearly together, digs them in to brake, and throws up its head to roar. */
	private void ravager(Scene s, double phase, double run, double slide, double rear) {
		double roar = ramp(t, ROAR - .06, ROAR + .08) * (1 - way(ROAR + .72, length - .05));
		double shake = roar * Math.sin(t * 34) * .05;
		double nod = way(STILL, STILL + .15) * (1 - ramp(t, REAR + .1, ROAR));
		move(s, 0, 0, limbs -> {
			limbs.to("right_front_leg", Math.sin(phase) * .78 - .10, 0, 0, run).to("left_front_leg", Math.sin(phase - .45) * .78 - .10, 0, 0, run);
			limbs.to("right_hind_leg", Math.sin(phase + 2.5) * .74 + .10, 0, 0, run).to("left_hind_leg", Math.sin(phase + 2.1) * .74 + .10, 0, 0, run);
			limbs.to("right_front_leg", -.62, 0, .10, slide).to("left_front_leg", -.50, 0, -.10, slide);
			limbs.to("right_hind_leg", -.42, 0, .06, slide).to("left_hind_leg", -.30, 0, -.06, slide);
			limbs.to("right_front_leg", -.70, 0, .06, rear).to("left_front_leg", -.35, 0, -.06, rear);
			limbs.to("right_hind_leg", .30, 0, .05, rear).to("left_hind_leg", .30, 0, -.05, rear);
			limbs.turn("neck", run * .20 + slide * .10 - .30 * rear - .42 * roar + .16 * nod, shake, shake * .6);
			limbs.turn("head", .25 * run - .10 * rear - .16 * roar + .12 * nod, 0, 0);
			limbs.turn("mouth", .25 * run + .30 * slide + .45 * rear + (1.05 + .10 * Math.sin(t * 41)) * roar, 0, 0);
			limbs.move("neck", 0, 0, -1.5 * roar);
		});
	}

	/** Bent over the ravager's neck while it runs, thrown forward when it brakes, and at last with its crossbow up in the air. */
	private void pillager(Scene s, int rider, double phase, double run, double rear) {
		double up = way(ROAR + .06, ROAR + .36) * (1 - way(SHOT + .26, length));
		double kick = ramp(t, SHOT, SHOT + .03) * (1 - ease(ramp(t, SHOT + .03, SHOT + .3)));
		double thrown = ramp(t, BRAKE + .05, BRAKE + .22) * (1 - ease(ramp(t, STILL - .02, STILL + .25)));
		double lean = run * .38 + thrown * .52 + rear * .28 - up * .10 - kick * .10;
		double bob = run * Math.sin(phase + .8) * .9;
		double hold = Math.max(1 - way(STILL + .1, REAR + .1), rear);
		move(s, rider, 0, 0, state -> {
		}, limbs -> {
			bend(limbs, lean);
			limbs.move("root", 0, bob, 0);
			// One hand in the ravager's mane, the crossbow held aside.
			limbs.to("left_arm", -1.15, .25, .1, hold);
			limbs.to("right_arm", -.75 + bob * .08, -.15, .55, hold);
			limbs.to("right_arm", -2.95 + kick * .30, 0, .12, up);
			limbs.to("left_arm", -.55, .1, -.12, up);
			limbs.turn("head", -.34 * run - .30 * thrown - .55 * up, 0, 0);
		});
	}

	// ---- what is heard and flies about ----

	private void wall(Scene s) {
		Vec3 gate = place.at(0, 1.6, place.back + .4);
		if (at(.05)) {
			s.sound(place.at(0, 3, -4), Clip.LOG, .7, .5);
			for (double w = .1; w < 1.7; w += .19) {
				s.cue(w, () -> s.sound(place.at(rnd(-8, 8), rnd(0, 5), rnd(-8, 8)), rnd(0, 1) < .6 ? Clip.LOG : Clip.WOOD_HIT, rnd(.25, .45), rnd(.5, .65)));
			}
		}
		for (int i = 0; i < 4; i++) {
			if (at(lit(i))) {
				s.sound(fire(i), Clip.IGNITE, .3, rnd(.6, .8));
				s.sound(fire(i), Clip.FLAME, .2, rnd(.8, .9));
				s.burst(fire(i), 14, Burst.of(SPARKS).speed(1.2).up(2.4).life(.8).size(.03).gravity(-1));
			}
		}
		for (int i = 0; i < THUDS.length; i++) {
			if (at(THUDS[i])) {
				thud(s, gate, i, HARD[i]);
			}
			if (at(THUDS[i] + .40)) {
				snort(s, gate, HARD[i]);
			}
		}
		if (at(BURST)) {
			burst(s, gate);
		}
	}

	private void thud(Scene s, Vec3 gate, int i, double hard) {
		s.sound(gate, Clip.RAM, .45 + .5 * hard, .72 - .1 * hard);
		s.sound(gate, Clip.LOG, .9, .5);
		s.sound(gate, Clip.SMASH, .25 + .5 * hard, .6);
		s.cue(.07, () -> s.sound(gate, i == 2 ? Clip.WOOD_BREAK : Clip.WOOD_HIT, .3 + .4 * hard, .5));
		s.cue(.16, () -> s.sound(place.at(5, .5, place.back + 1), Clip.SHUTTER, .3 * hard, .7));
		s.shake(.12 + .2 * hard);
		for (int n = (int) (6 + 16 * hard); n > 0; n--) {
			Vec3 joint = place.at(rnd(-WIDE, WIDE), rnd(.2, HIGH), place.back + .7);
			s.burst(joint, 1, Burst.of(DUST).kind(Burst.Kind.SMOKE).towards(place.way(0, .1, 1), .5).speed(1 + 3.5 * hard).life(1.2).size(.45).drag(3).gravity(.4).dark(.8));
			crumbs(n % 2 == 0 ? OAK : SPRUCE, joint, 2, .2, 1 + 1.5 * hard, place.way(0, .5, 1 + 3 * hard));
		}
		// Dust out of the roof, further in with every blow.
		for (int n = (int) (5 + 14 * hard); n > 0; n--) {
			Vec3 at = place.at(rnd(place.left + 1, place.rightWall - 1), place.top - .2, lerp(place.back, place.front, rnd(0, .35 + .5 * hard)));
			crumbs(DIRT, at, 2, .2, .2, new Vec3(0, -1, 0));
			s.burst(at, 1, Burst.of(DUST).kind(Burst.Kind.SMOKE).speed(.2).up(-1.6).life(1.2).size(.35).drag(1).gravity(1).dark(.5));
		}
		s.wave(place.at(0, 1.7, place.back + .6), 1.6 + 2.2 * hard, DUST.times(1.6 * hard)).life(.4).bend(.02 * hard).facing(place.way(0, 0, 1));
	}

	/** It breathes behind the wall. */
	private void snort(Scene s, Vec3 gate, double hard) {
		s.sound(gate, Clip.RAVAGER_SNORT, .35 + .3 * hard, .75);
		s.sound(gate, Clip.HORSE_BREATH, .7, .5);
		for (int side = -1; side <= 1; side += 2) {
			s.burst(place.at(side * .35, 1.35, place.back + .75), (int) (3 + 6 * hard), Burst.of(STEAM).kind(Burst.Kind.SMOKE).towards(place.way(side * .35, -.25, 1), .2)
					.speed(2.6).life(.9).size(.3).drag(2.5).gravity(-.3).dark(.6));
		}
	}

	private void burst(Scene s, Vec3 gate) {
		s.sound(gate, Clip.WOOD_BREAK, 1, .5);
		s.sound(gate, Clip.EXPLOSION, .55, .6);
		s.sound(gate, Clip.SMASH, .9, .6);
		s.sound(gate, Clip.RAVAGER_SNORT, .9, .6);
		s.cue(.06, () -> s.sound(gate, Clip.BRANCH, .9, .5));
		for (double w = .3; w < 1.1; w += .16) {
			s.cue(w, () -> s.sound(place.at(rnd(-3, 3), .2, rnd(-6, 0)), Clip.LOG, rnd(.35, .6), rnd(.5, .75)));
		}
		s.shake(.6);
		s.wave(gate, 5, DUST.times(3)).life(.5).bend(.05).facing(place.way(0, 0, 1));
		for (int i = 0; i < 60; i++) {
			Vec3 at = place.at(rnd(-WIDE, WIDE), rnd(.1, HIGH), place.back + rnd(.3, .8));
			s.burst(at, 1, Burst.of(DUST).kind(Burst.Kind.SMOKE).towards(place.way(rnd(-.7, .7), rnd(-.05, .35), 1), .2).speed(rnd(2, 8)).life(1.7).size(.8).drag(2.2).gravity(.2).dark(.8));
			crumbs(i % 3 == 0 ? PLANKS : i % 3 == 1 ? OAK : SPRUCE, at, 4, .2, 3.5, place.way(0, 2, 6));
		}
	}

	private void footfall(Scene s, Vec3 foot) {
		s.sound(foot, Clip.RAVAGER_STEP, .75, rnd(.62, .75));
		s.sound(foot, Clip.HOOF, .4, rnd(.5, .6));
		s.shake(.16);
		s.burst(foot, 9, Burst.of(DUST).kind(Burst.Kind.SMOKE).speed(1.8).up(.8).life(1).size(.45).drag(3).gravity(0).dark(.8));
		crumbs(DIRT, foot, 9, .3, 1.6, place.way(0, 2.4, -2));
	}

	/** Dust before its forefeet. */
	private void skid(Scene s, double dt, double z) {
		double k = 1 - ramp(t, BRAKE, STILL + .1) * .6;
		for (int side = -1; side <= 1; side += 2) {
			Vec3 foot = place.at(side * .5, .1, z + 1.3);
			for (int i = Maths.count(75 * k, dt); i > 0; i--) {
				s.burst(foot, 1, Burst.of(DUST).kind(Burst.Kind.SMOKE).towards(place.way(side * rnd(.2, 1.1), rnd(.1, .5), 1), .3).speed(rnd(2, 6)).life(1.5).size(.65).drag(2.6).gravity(0).dark(.8));
				crumbs(DIRT, foot, 3, .25, 1.4, place.way(side * 1.2, 2.2, 4 * k));
			}
		}
	}

	private void roar(Scene s) {
		Vec3 mouth = place.at(0, 1.9, 2.2);
		s.sound(mouth, Clip.RAVAGER_ROAR, 1, .85);
		s.sound(place.at(0, 0, .8), Clip.RAVAGER_STEP, .9, .5);
		s.sound(place.at(0, 0, .8), Clip.SMASH, .4, .6);
		s.shake(.6);
		// The forefeet coming down.
		for (int i = 0; i < 26; i++) {
			double h = i / 26.0 * Maths.TAU;
			Vec3 way = place.way(Math.cos(h), .12, Math.sin(h));
			s.burst(place.at(Math.cos(h) * .8, .15, 1 + Math.sin(h) * .6), 2, Burst.of(DUST).kind(Burst.Kind.SMOKE).towards(way, .15).speed(rnd(3, 6)).life(1.2).size(.55).drag(2.6).gravity(0).dark(.8));
		}
		crumbs(DIRT, place.at(0, .1, 1), 30, .7, 3, new Vec3(0, 2.4, 0));
		for (int i = 0; i < 3; i++) {
			s.later(i * .14, () -> s.wave(mouth, 5.5, STEAM.times(1.5)).life(.55).thick(.06).bend(.05).facing(place.way(0, .12, 1)));
		}
	}

	/** Its breath blows dust and straw towards the party. */
	private void breath(Scene s, double dt) {
		double k = 1 - ramp(t, ROAR + .35, ROAR + .65);
		for (int i = Maths.count(38 * k, dt); i > 0; i--) {
			// Thin and to all sides, so that one still looks into its mouth.
			double h = rnd(0, Maths.TAU);
			Vec3 way = place.way(Math.cos(h) * rnd(.35, .7), Math.sin(h) * .4 - .1, 1);
			s.burst(place.at(Math.cos(h) * .5, 1.5 + Math.sin(h) * .4, 2.4), 1, Burst.of(STEAM.times(.6)).kind(Burst.Kind.SMOKE).towards(way, .06).speed(rnd(8, 13)).life(.55).size(.26).drag(1.4).gravity(-.2).dark(.3));
			crumbs(HAY, place.at(rnd(-1.6, 1.6), .1, rnd(2.2, 4)), 1, .2, .8, place.way(way.x, 1.5, 5));
		}
	}

	private Vec3 muzzle() {
		return place.at(-.42, Math.min(3.9, place.top - 1.2), -.15);
	}

	private Vec3 hit() {
		return place.at(-.55, place.top, .25);
	}

	private void shot(Scene s) {
		Vec3 from = muzzle();
		Vec3 to = hit();
		s.sound(from, Clip.CROSSBOW, 1, .8);
		s.sound(from, Clip.SNAP, .6, .6);
		s.burst(from, 8, Burst.of(STEAM).kind(Burst.Kind.SMOKE).speed(1).up(1.5).life(.6).size(.16).drag(3).gravity(0).dark(.5));
		s.later(.07, () -> {
			s.wave(to.add(0, -.05, 0), 1.6, DUST.times(3)).life(.4);
			s.burst(to, 26, Burst.of(DUST).kind(Burst.Kind.SMOKE).speed(2.4).up(-1).life(1.5).size(.5).drag(2).gravity(1).dark(.8));
			s.burst(to, 12, Burst.of(SPARKS).speed(3).up(-2).life(.5).size(.03).gravity(9));
			crumbs(OAK, to.add(0, -.3, 0), 26, .3, 2, new Vec3(0, -1, 0));
			crumbs(CANVAS, to.add(0, -.3, 0), 12, .3, 1.4, new Vec3(0, -.5, 0));
		});
		s.cue(.07, () -> {
			s.sound(to, Clip.ARROW, 1, .7);
			s.sound(to, Clip.LOG, .8, .7);
		});
	}

	// ---- light ----

	private Vec3 fire(int i) {
		return place.at(i % 2 == 0 ? place.left + 1 : place.rightWall - 1, 1.15, i < 2 ? place.back + 1 : place.front - 1);
	}

	/** When the fire number {@code i} lights up. */
	private static double lit(int i) {
		return .5 + i * .12;
	}

	@Override
	public void draw(Scene s, Draw d, Post post) {
		double k = ramp(t, .3, 1.5) * (1 - ramp(t, SHOT + .2, length + after));
		post.tint(1.03, .99, .89, k * .8);
		double end = 1 - ramp(t, length, length + after);
		// The fires duck at every blow.
		double gust = 1;
		for (int i = 0; i < THUDS.length; i++) {
			gust -= .45 * HARD[i] * ramp(t, THUDS[i], THUDS[i] + .05) * (1 - ramp(t, THUDS[i] + .05, THUDS[i] + .4));
		}
		for (int i = 0; i < 4; i++) {
			double lit = ramp(t, lit(i), lit(i) + .3) * end * gust;
			if (lit > 0) {
				double waver = .85 + .3 * noise(t * 8 + i * 5);
				d.lamp(fire(i).add(0, .5, 0), 10, FLAMES.times(.44 * lit * waver));
				d.glow(fire(i), 1.1, FLAMES.times(.12).fade(lit * waver), 0);
			}
		}
		// Dust hangs in the hole.
		double hole = ramp(t, BURST, BURST + .1) * (1 - ramp(t, BRAKE, STILL + .6));
		if (hole > 0) {
			d.lamp(place.at(0, 2, place.back + 1.4), 6, DUST.times(3.2 * hole));
			for (int i = 0; i < 12; i++) {
				double life = (t * .7 + hash(i * 1.7)) % 1;
				d.smoke(place.at((hash(i * 2.1) - .5) * 4, .4 + hash(i * 3.3) * 2.6, place.back + .5 + life * 3), .9 + life, DUST.fade(.8 * hole * Math.sin(life * Math.PI)), .4, .7, i * 2.7);
			}
		}
		double seen = ramp(t, BURST, BURST + .15) * (1 - ramp(t, length, length + 1.6));
		if (seen > 0) {
			d.lamp(place.at(.8, 2.9, z(t) + 3.6), 6.5, FRONT.times(.85 * seen));
		}
		double fly = ramp(t, SHOT, SHOT + .07);
		if (fly > 0 && fly < 1) {
			d.streak(Maths.mix(muzzle(), hit(), fly), Maths.UP, .9, .035, STEAM.times(9));
		}
	}

	// ---- what is built up ----

	/** What the blows do to whatever stands on the floor: it hops, the less the further away it is from the wall. */
	private double hop(double t, double z, double seed) {
		double y = 0;
		for (int i = 0; i <= THUDS.length; i++) {
			double since = t - (i < THUDS.length ? THUDS[i] : BURST) - (z - place.back) * .012;
			if (since > 0 && since < .8) {
				double high = (i < THUDS.length ? HARD[i] : 1.2) * .28 * (.6 + .8 * hash(seed + i)) * (1 - .6 * Maths.clamp((z - place.back) / 18));
				double u = since / Math.sqrt(8 * high / FALL);
				y += u < 1 ? high * 4 * u * (1 - u) : u < 1.5 ? high * 2 * (u - 1) * (1.5 - u) * 2 : 0;
			}
		}
		return y;
	}

	@Override
	void build(Things things, double t, double there) {
		palisade(things, t, there);
		gate(things, t, there);
		for (int i = 0; i < 4; i++) {
			brazier(things, t, there, i);
		}
		stores(things, t, there);
		banners(things, t, there);
		if (t > BRAKE && t < length) {
			furrows(things, t);
		}
		if (t > SHOT + .07) {
			// The bolt stays where it hit.
			Vec3 at = place.here(hit());
			double since = t - SHOT - .07;
			Matrix4d m = place.frame(at.x, at.y - .62 * there, at.z).rotateZ(.10).rotateX(-.12 + .10 * Math.sin(since * 60) * Math.max(0, 1 - since * 2.5));
			things.block(PEELED, m, .06, .7, .06);
			things.block(PALE, m, .16, .16, .02);
			things.block(PALE, m, .02, .16, .16);
		}
	}

	/** Pointed stakes and a rail along all four walls. */
	private void palisade(Things things, double t, double there) {
		double y = rows();
		for (int wall = 0; wall < 4; wall++) {
			boolean across = wall < 2;
			double from = across ? place.left : place.back;
			double to = across ? place.rightWall : place.front;
			double off = wall == 0 ? place.back : wall == 1 ? place.front : wall == 2 ? place.left : place.rightWall;
			double in = wall % 2 == 0 ? .18 : -.18;
			int n = (int) Math.round(to - from);
			for (int i = 0; i < n; i++) {
				double at = from + i + .5;
				double when = .35 + (across ? wall * 1.6 : (at - place.back) / 14) + hash(i + wall * 31) * .3;
				double k = ease(ramp(t, when, when + .4)) * there;
				if (k > 0) {
					double high = (.62 + .24 * hash(i * 2.3 + wall * 7)) * k;
					Matrix4d m = (across ? place.frame(at, y - .05, off + in) : place.frame(off + in, y - .05, at).rotateY(Math.PI / 2)).rotateZ(Math.PI / 4);
					things.block(hash(i * 1.9 + wall) < .5 ? SPRUCE : OAK, m.translate(0, -high / 2, 0), high, high, .30);
				}
			}
			for (int i = 0; i < n / 2; i++) {
				double at = from + (i + .5) * (to - from) / (n / 2);
				double when = .5 + (across ? wall * 1.6 : (at - place.back) / 14);
				double k = ease(ramp(t, when, when + .4)) * there;
				if (k > 0) {
					Matrix4d m = across ? place.frame(at, y - .42, off + in * 1.5) : place.frame(off + in * 1.5, y - .42, at).rotateY(Math.PI / 2);
					things.block(PEELED, m.rotateZ(Math.PI / 2 + (hash(i + wall * 5) - .5) * .05).translate(-.12, -1.05, 0), .24 * k, 2.1, .26 * k);
				}
			}
		}
	}

	/** The part of the far wall that gives way: logs that are bent further in by every blow and fly in all directions at the last. */
	private void gate(Things things, double t, double there) {
		double up = ease(ramp(t, .15, .85)) * there;
		if (up <= 0) {
			return;
		}
		double sunk = -(HIGH + 1) * (1 - up);
		// What lies behind it is only black, whatever the wall is made of there, and the edge of it is torn.
		for (int i = 0; i < 9; i++) {
			double low = Math.abs(i - 4) == 4 ? .35 : 0;
			things.block(NIGHT, place.frame((i - 4) * WIDE * 2 / 9, sunk + low, place.back), WIDE * 2 / 9 + .01, HIGH - .15 - Math.abs(i - 4) * .10 - hash(i * 3.7) * .45 - low, .05);
		}
		for (int i = 0; i < POSTS; i++) {
			double x = (i - (POSTS - 1) / 2.0) * WIDE * 2 / POSTS;
			for (int j = 0; j < PARTS; j++) {
				log(things, t, hash(i * 3.1) < .5 ? SPRUCE : OAK, x, sunk + j * HIGH / PARTS, HIGH / PARTS, WIDE * 2 / POSTS - .02, i * 5.3 + j * 17.9, false);
			}
			if ((i == 0 || i == POSTS - 1) && t > BURST) {
				// Whatever stood at the edge leaves a stump.
				things.block(OAK, place.frame(x, sunk, place.back + .3).rotateZ(-Math.signum(x) * .12).rotateX(.12), .5, .75, .45);
			}
		}
		for (int j = 0; j < 2; j++) {
			for (int i = -1; i <= 1; i++) {
				log(things, t, PEELED, i * WIDE * .66, sunk + (j == 0 ? .95 : 2.85), .34, WIDE * .66, 91 + i * 7.7 + j * 3.3, true);
			}
		}
	}

	/** One of its pieces, {@code high} and {@code wide} in the wall; a {@code beam} lies across the others, a post stands. */
	private void log(Things things, double t, BlockState wood, double x, double y, double high, double wide, double seed, boolean beam) {
		double middle = y + high / 2;
		double r = Math.hypot(x / WIDE, (middle - 1.7) / 2.6);
		double soft = Math.max(.12, 1 - r * r * .8);
		double out = 0;
		double turned = 0;
		for (int i = 0; i < THUDS.length; i++) {
			double since = t - THUDS[i];
			if (since > 0) {
				double hit = HARD[i] * soft * (.75 + .5 * hash(seed + i));
				out += hit * (.24 * ramp(since, 0, .03) + .34 * Math.exp(-9 * since) * Math.abs(Math.sin(since * 21)));
				turned += hit * (hash(seed * 1.7 + i) - .5) * .34 * ramp(since, 0, .04);
			}
		}
		double z = place.back + (beam ? .52 : .28) + out;
		double since = t - BURST;
		if (since <= 0) {
			piece(things, wood, place.frame(x, middle, z).rotateX(turned * .8 - out * (middle - 1.7) * .12).rotateZ(turned), high, wide, beam);
			return;
		}
		double gone = ease(ramp(t, STILL + .5 + hash(seed) * .9, length - .3 + hash(seed) * .25));
		if (gone >= 1) {
			return;
		}
		// Thrown out of the wall, once up again off the floor, and lying there until it sinks in.
		double vx = x * 1.5 + (hash(seed * 2.3) - .5) * 4;
		double vy = 1.5 + hash(seed * 3.7) * 4.5;
		double vz = 4 + hash(seed * 5.9) * 9;
		double lies = beam ? high / 2 : wide / 2;
		double lands = (vy + Math.sqrt(vy * vy + 2 * FALL * Math.max(0, middle - lies))) / FALL;
		double hops = .32;
		double after = since - lands;
		double at = Math.min(since, lands) + .35 * Maths.clamp(after, 0, hops) + .10 * (1 - Math.exp(-5 * Math.max(0, after - hops)));
		double flown = after < 0 ? middle + vy * since - FALL / 2 * since * since : lies + (after < hops ? FALL / 2 * after * (hops - after) : 0);
		double px = Maths.clamp(x + vx * at, place.left + .7, place.rightWall - .7);
		double pz = Math.min(z + vz * at, place.front - .7);
		double u = Maths.clamp(since / (lands + hops * .8));
		double tip = (hash(seed) < .8 ? 1 : 3) * Math.PI / 2 * u;
		piece(things, wood, place.frame(px, flown - gone * (wide + .1), pz).rotateY((hash(seed * 7.1) - .5) * 5 * u).rotateX(beam ? tip * 2 : tip), high, wide, beam);
	}

	private static void piece(Things things, BlockState wood, Matrix4d m, double high, double wide, boolean beam) {
		if (beam) {
			things.block(wood, m.rotateZ(Math.PI / 2).translate(0, -wide / 2, 0), high, wide, .26);
		} else {
			things.block(wood, m.translate(0, -high / 2, 0), wide, high - .01, .5);
		}
	}

	private void brazier(Things things, double t, double there, int i) {
		double k = ease(ramp(t, lit(i) - .4, lit(i))) * there;
		if (k <= 0) {
			return;
		}
		Vec3 at = place.here(fire(i));
		Matrix4d m = place.frame(at.x, -1.3 * (1 - k) + hop(t, at.z, i * 3.1) * .4, at.z).rotateY(i * 1.1);
		things.block(COBBLE, m, 1.0, .55, 1.0);
		if (t > lit(i)) {
			things.bright(FIRE, new Matrix4d(m).translate(0, .55, 0), .95, 1.05, .95);
		}
	}

	/** Hay, barrels and crates along the side walls, with a gap in the middle where a doorway may be. */
	private void stores(Things things, double t, double there) {
		double deep = place.front - place.back;
		for (int side = -1; side <= 1; side += 2) {
			double wall = side < 0 ? place.left : place.rightWall;
			double hay = place.back + deep * .19;
			double crates = place.front - deep * .33;
			heap(things, t, there, HAY, wall - side * .62, 0, hay, 1.05, side * 1.1);
			heap(things, t, there, HAY, wall - side * .58, 0, hay + 1.15, 1.0, side * 2.2);
			heap(things, t, there, HAY, wall - side * .55, 1.02, hay + .55, .95, side * 3.3);
			heap(things, t, there, BARREL, wall - side * .55, 0, place.back + deep * .34, .85, side * 4.4);
			heap(things, t, there, CRATE, wall - side * .55, 0, crates, .95, side * 5.5);
			heap(things, t, there, CRATE, wall - side * .50, 0, crates + 1.02, .85, side * 6.6);
			heap(things, t, there, PLANKS, wall - side * .52, .93, crates + .45, .66, side * 7.7);
			heap(things, t, there, BARREL, wall - side * .55, 0, place.front - deep * .17, .9, side * 8.8);
			// Spears leaning at the wall.
			for (int i = 0; i < 4; i++) {
				double z = place.back + deep * .42 - i * .33;
				double k = ease(ramp(t, 1.1 + i * .08, 1.5 + i * .08)) * there;
				if (k > 0) {
					Matrix4d m = place.frame(wall - side * (.62 + hash(i + side) * .1), -2.7 * (1 - k) + hop(t, z, i + side * 9.1) * .5, z).rotateZ(-side * .19).rotateX((hash(i * 2.7 + side) - .5) * .12);
					things.block(FENCE, m, .28, 2.3, .28);
					things.block(IRON, m.translate(0, 2.2, 0).rotateY(Math.PI / 2).rotateZ(Math.PI / 4), .17, .17, .04);
				}
			}
		}
		// To both sides of the hole.
		heap(things, t, there, BARREL, -WIDE - 1.6, 0, place.back + .6, .95, 20.1);
		heap(things, t, there, BARREL, -WIDE - 2.6, 0, place.back + .65, .85, 21.3);
		heap(things, t, there, HAY, WIDE + 1.8, 0, place.back + .65, 1.1, 22.7);
		heap(things, t, there, CRATE, WIDE + 1.7, 1.07, place.back + .6, .75, 23.9);
	}

	private void heap(Things things, double t, double there, BlockState what, double x, double y, double z, double big, double seed) {
		if (x < place.left + .3 || x > place.rightWall - .3) {
			return;
		}
		double from = .35 + (z - place.back) / 16 + hash(seed) * .3;
		double k = ease(ramp(t, from, from + .4)) * there;
		if (k > 0) {
			things.block(what, place.frame(x, y * k + hop(t, z, seed) * (y > 0 ? 1.5 : 1), z).rotateY((hash(seed * 1.3) - .5) * .5), big * (.5 + .5 * k), big * k, big * (.5 + .5 * k));
		}
	}

	/** Grey cloths with the raiders' face, on the side walls and to both sides of the hole. */
	private void banners(Things things, double t, double there) {
		double deep = place.front - place.back;
		for (int i = 0; i < 6; i++) {
			int side = i % 2 == 0 ? -1 : 1;
			double from = i < 2 ? .8 : i < 4 ? 1.1 : 1.6;
			double k = ease(ramp(t, from, from + .5)) * there;
			if (k <= 0) {
				continue;
			}
			double y = Math.min(4.9, place.top - 1.4);
			Matrix4d m = i < 2 ? place.frame(side * (WIDE + 2.1), y, place.back + .46)
					: place.frame(side < 0 ? place.left + .42 : place.rightWall - .42, y, place.back + deep * (i < 4 ? .30 : .76)).rotateY(-side * Math.PI / 2);
			// Every blow sets them swinging.
			double blow = 0;
			for (int j = 0; j <= THUDS.length; j++) {
				double since = t - (j < THUDS.length ? THUDS[j] : BURST) - (i / 2) * .06;
				blow += since > 0 ? (j < THUDS.length ? HARD[j] : 1.5) * .30 * Math.exp(-2.6 * since) * Math.sin(since * 9) : 0;
			}
			m.rotateX(-Math.abs(blow) - .02 - .02 * Math.sin(t * 1.2 + i));
			double long_ = 2.5 * k;
			things.block(OAK, new Matrix4d(m).rotateZ(Math.PI / 2).translate(0, -.85, 0), .13, 1.7, .13);
			things.block(CANVAS, new Matrix4d(m).translate(0, -long_, 0), 1.30, long_, .05);
			things.block(SHADE, new Matrix4d(m).translate(0, -long_ - .02, 0), 1.34, .28 * k, .07);
			things.block(SHADE, new Matrix4d(m).translate(0, -.30 * k, 0), 1.34, .28 * k, .07);
			Matrix4d face = m.translate(0, -1.32 * k, .04);
			things.block(PALE, new Matrix4d(face).translate(0, -.50 * k, 0), .78, .95 * k, .03);
			things.block(NIGHT, new Matrix4d(face).translate(0, .10 * k, .01), .64, .11 * k, .03);
			things.block(NIGHT, new Matrix4d(face).translate(-.2, -.06 * k, .01), .16, .12 * k, .03);
			things.block(NIGHT, new Matrix4d(face).translate(.2, -.06 * k, .01), .16, .12 * k, .03);
			things.block(NOSE, new Matrix4d(face).translate(0, -.36 * k, .02), .18, .42 * k, .06);
		}
	}

	/** What its feet have torn into the ground, until it closes again. */
	private void furrows(Things things, double t) {
		double from = z(BRAKE) + 1.1;
		double to = z(Math.min(t, STILL)) + 1.25;
		double high = .035 * (1 - ramp(t, length - .7, length - .1));
		for (int side = -1; side <= 1; side += 2) {
			for (double z = from; z < to && high > .004; z += .5) {
				double long_ = Math.min(.5, to - z);
				things.block(BOARDS, place.frame(side * .5 + (hash(z * 3.1 + side) - .5) * .05, 0, z + long_ / 2).rotateY((hash(z * 5.3) - .5) * .12), .40, high, long_ + .03);
			}
		}
	}
}
