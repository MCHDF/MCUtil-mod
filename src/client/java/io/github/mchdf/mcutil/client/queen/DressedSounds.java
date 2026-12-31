package io.github.mchdf.mcutil.client.queen;

import static io.github.mchdf.mcutil.client.fx.Maths.add;
import static io.github.mchdf.mcutil.client.fx.Maths.chance;
import static io.github.mchdf.mcutil.client.fx.Maths.clamp;
import static io.github.mchdf.mcutil.client.fx.Maths.lerp;
import static io.github.mchdf.mcutil.client.fx.Maths.ramp;
import static io.github.mchdf.mcutil.client.fx.Maths.rnd;

import io.github.mchdf.mcutil.client.sound.Clip;
import io.github.mchdf.mcutil.net.QueenActs;
import net.minecraft.world.phys.Vec3;

/** What she does as long as she wears her dress: bells, rings of light, the box, her gaze, and how her heart is laid bare. */
final class DressedSounds extends Score {
	/** Where the walls of the box are, in the order in which they fold up, and the pitch at which each shuts. */
	private static final double[][] WALLS = {{0, 1.75}, {1.75, 0}, {-1.75, 0}, {0, -1.75}};
	private static final double[] WALL_PITCH = {.56, .5, .6, .53};
	/** When the first one stands, how many seconds later each next one does, and when the lid shuts. */
	private static final double WALL_STANDS = 1.35;
	private static final double WALL_FOLLOWS = .20;
	private static final double LID_SHUTS = 2.5;
	/** From then on the walls press inwards. */
	private static final double PRESSES = 3.2;

	/** How her dress swings round while she turns on the spot. */
	private static final double[] SWIRLS = {.05, .42, .74};

	private final Grains grains;
	private final Runner[] rings;
	private final Steady beam;
	private final Steady sear;

	DressedSounds(Fight fight, Hall hall, Grains grains) {
		super(fight, hall);
		this.grains = grains;
		rings = new Runner[] {new Runner(hall, .6), new Runner(hall, .7)};
		beam = new Steady(hall, Clip.RAIN, 1.85);
		sear = new Steady(hall, Clip.SEAR, 1.6);
	}

	/** To be called at the end of every step. */
	void step() {
		for (Runner ring : rings) {
			ring.step();
		}
		beam.step();
		sear.step();
	}

	// ---- bells and rings ---------------------------------------------------------------------------------------

	void bells() {
		if (at(.05)) {
			hall.hold(her(), Clip.HEAVE, .5, 1);
		}
		towards(.9, Clip.INHALING, her(), Clip.INHALE, 1, .95);
		if (at(QueenActs.bellAt(QueenActs.HOURS - 1))) {
			// The last one is meant for somebody.
			hall.play(nearer(her(), 8), Clip.LUB, 1, .5);
		}
	}

	void ring() {
		for (int i = 0; i < SWIRLS.length; i++) {
			if (at(SWIRLS[i])) {
				hall.play(her(0, -4, 0), Clip.FLAP, .5 + .2 * i, rnd(.55, .7));
				hall.play(her(0, -4, 0), Clip.CREAKING_FREEZE, .8, rnd(.7, 1.1));
			}
		}
		towards(1.0, Clip.INHALING, her(0, -4, 0), Clip.INHALE, 1, 1);
	}

	/** Rings of light run over the floor and under whoever listens, alone or together with the bells. */
	void rings(double dt) {
		double[] times = QueenActs.rings(fight.act, fight.rings);
		Vec3 from = new Vec3(fight.q.x, .3, fight.q.z);
		Vec3 way = new Vec3(fight.me.x - from.x, 0, fight.me.z - from.z);
		for (int i = 0; i < times.length; i++) {
			if (at(times[i])) {
				hall.play(from, Clip.GUST, .7, .5);
				hall.play(from, Clip.SHOT, .4, .5);
				hall.play(from, Clip.EXPLOSION, .3, .8).fade(.6);
			}
			double r = QueenActs.ring(fight.a, times[i]);
			if (r > 0) {
				Vec3 at = way.length() < .01 ? from : add(from, way, r / way.length());
				rings[i].run(dt, at, Math.abs(way.length() - r), QueenActs.ringLeft(fight.a, times[i]));
			}
		}
	}

	// ---- the box -----------------------------------------------------------------------------------------------

	/** Whether whoever listens is in the box, where little is heard of the void. */
	boolean boxed() {
		Queen.Box box = fight.q.box;
		return box != null && box.lid > .5 && Math.max(Math.abs(fight.me.x - box.x), Math.abs(fight.me.z - box.z)) < box.size / 2;
	}

	void fold(double dt) {
		Queen.Box box = fight.q.box;
		if (box == null) {
			return;
		}
		Vec3 foot = new Vec3(box.x, 0, box.z);
		if (at(.42)) {
			hall.play(foot, Clip.CUT, .7, .6);
			hall.play(foot, Clip.FREEZE, .7, .6);
		}
		walls(foot);
		towards(LID_SHUTS, Clip.SHUTTING, foot.add(0, 3.4, 0), Clip.BOX_SHUT, .9, .5);
		if (at(LID_SHUTS)) {
			hall.play(foot.add(0, 3.4, 0), Clip.EXPLOSION, .35, .6).fade(1);
		}
		if (at(QueenActs.BOX_CRACKS)) {
			// So one finds the wall that can be broken.
			hall.play(foot.add(0, 1.6, -1.7), Clip.CRACK, .75, .8);
		}
		if (at(PRESSES)) {
			hall.hold(foot.add(0, 1, 0), Clip.HEAVE, 1, .85);
		}
		if (during(PRESSES, QueenActs.BOX_CRUSHES)) {
			double on = ramp(fight.a, PRESSES, QueenActs.BOX_CRUSHES);
			if (chance(lerp(4, 15, on), dt)) {
				double[] wall = WALLS[(int) rnd(0, WALLS.length)];
				press(foot.add(wall[0], rnd(.3, 2.8), wall[1]), lerp(.4, 1, on));
			}
		}
		towards(QueenActs.BOX_CRUSHES, Clip.CHARGING, foot.add(0, 1, 0), Clip.CHARGE, .4, .9);
	}

	/** One wall after the other folds up and shuts. */
	private void walls(Vec3 foot) {
		for (int i = 0; i < WALLS.length; i++) {
			Vec3 wall = foot.add(WALLS[i][0], 1.4, WALLS[i][1]);
			double stands = WALL_STANDS + i * WALL_FOLLOWS;
			towards(stands, Clip.SHUTTING, wall, Clip.BOX_SHUT, .42 + .06 * i, WALL_PITCH[i]);
			if (at(stands)) {
				hall.play(wall, Clip.SPIKE, .8, rnd(.5, .6));
			}
		}
	}

	/** The glass of the box creaks under the pressure. */
	private void press(Vec3 at, double strength) {
		switch ((int) rnd(0, 3)) {
			case 0 -> hall.play(at, Clip.CRACK, strength * .3, rnd(.8, 1.2));
			case 1 -> hall.play(at, Clip.FREEZE, strength * .8, rnd(.7, 1.1));
			default -> hall.play(at, Clip.DRIPSTONE, strength * .8, rnd(.6, .9));
		}
	}

	/** It bursts: from outside, or at the end over whoever is still in it. Nothing presses on it any more. */
	void burst(Vec3 at, double strength) {
		hall.release();
		boolean crushes = fight.act == QueenActs.Act.FOLD && fight.a >= QueenActs.BOX_CRUSHES;
		hall.play(at, Clip.CRUNCH, strength * .9, crushes ? .5 : .9);
		hall.play(at, Clip.PANE, strength, .8);
		hall.play(at, Clip.SPLINTERS, strength * .5, .95);
		hall.play(at, Clip.SHATTER, strength * .7, .9);
		if (crushes) {
			hall.play(at, Clip.EXPLOSION, strength * .8, .55).fade(1.8);
			hall.play(at, Clip.SPLIT, strength * .7, .6);
		} else {
			hall.play(at, Clip.GUST, strength * .8, .9);
		}
	}

	// ---- her gaze ----------------------------------------------------------------------------------------------

	void gaze(double dt) {
		towards(1.5, Clip.CHARGING, her(), Clip.CHARGE, .6, 1.06);
		towards(1.5, Clip.INHALING, her(), Clip.INHALE, 1, .53);
		if (at(1.5)) {
			hall.play(nearer(her(), 7), Clip.EXPLOSION, .5, .7).fade(1.4);
			hall.play(nearer(her(), 7), Clip.BLAST, .7, .8).fade(1.6);
		}
		double on = QueenActs.gazeOn(fight.a);
		if (on > 0) {
			beam(on, dt);
		}
		if (at(6.0)) {
			hall.play(her(), Clip.GUST, .5, .5);
			hall.hold(her(), Clip.HEAVE, .4, 1);
		}
	}

	/** It is heard from where it is nearest, so that one hears it come round. */
	private void beam(double on, double dt) {
		double angle = QueenActs.gaze(fight.a);
		double x = Math.sin(angle);
		double z = Math.cos(angle);
		double along = clamp((fight.me.x - fight.q.x) * x + (fight.me.z - fight.q.z) * z, 2, 12);
		Vec3 at = new Vec3(fight.q.x + x * along, 1, fight.q.z + z * along);
		double near = 1 - ramp(Math.hypot(fight.me.x - at.x, fight.me.z - at.z), .5, 7);
		sear.sound(dt, at, on * lerp(.07, 1, near * near), .7);
		beam.sound(dt, at, on * lerp(.4, 1, near), .55);
	}

	// ---- her heart ---------------------------------------------------------------------------------------------

	void heart(double dt) {
		if (at(.25)) {
			hall.play(her(0, -4, 0), Clip.EXPLOSION, .7, .6).fade(1.3);
			hall.play(her(0, -4, 0), Clip.LUB, 1, .5);
		}
		if (at(1.2)) {
			hall.hold(her(0, -3, 0), Clip.HEAVE, .9, .7);
		}
		if (during(1.5, 2.6) && chance(7, dt)) {
			grains.stone(about(her(0, -6, 1), 3), .6);
		}
		if (at(7.75)) {
			hall.hold(her(0, -4, 0), Clip.HEAVE, .7, .9);
		}
		if (during(7.8, 8.7) && chance(9, dt)) {
			grains.cut(about(her(0, -4, 0), 2), .8);
		}
		towards(8.8, Clip.SHUTTING, her(0, -3, 0), Clip.BOX_SHUT, .8, .5);
	}
}
