package io.github.mchdf.mcutil.client.queen;

import static io.github.mchdf.mcutil.client.fx.Maths.TAU;
import static io.github.mchdf.mcutil.client.fx.Maths.chance;
import static io.github.mchdf.mcutil.client.fx.Maths.clamp;
import static io.github.mchdf.mcutil.client.fx.Maths.lerp;
import static io.github.mchdf.mcutil.client.fx.Maths.ramp;
import static io.github.mchdf.mcutil.client.fx.Maths.rnd;

import io.github.mchdf.mcutil.client.sound.Clip;
import io.github.mchdf.mcutil.net.QueenActs;
import io.github.mchdf.mcutil.net.QueenActs.Act;
import net.minecraft.world.phys.Vec3;

/** The room opens like a puzzle box, heavily and far below, and in the end closes again. */
final class RoomSounds extends Score {
	/** Seconds after the beginning: the small cube locks into the floor, all pieces of the room lock, and they come apart. */
	private static final double LANDS = .95;
	private static final double LOCKS = 3.4;
	private static final double APART = 3.7;
	/** On the way back the pieces come home the more slowly the nearer they are. From this second on they slide into their places. */
	private static final double SLIDES_HOME = 5.4;

	private final Grains grains;
	/** The hiss of the light that runs over the stone, and what moves below it. */
	private final Steady light;
	private final Steady below;
	/** Whether it is on the way back, and which second of the opening it was a step ago. */
	private boolean closing;
	private double was;

	RoomSounds(Fight fight, Hall hall, Grains grains) {
		super(fight, hall);
		this.grains = grains;
		light = new Steady(hall, Clip.RAIN, 1.85);
		below = new Steady(hall, Clip.ROLL, 1.9);
	}

	/** To be called at the end of every step. */
	void step() {
		light.step();
		below.step();
	}

	void open(double dt) {
		key();
		light(dt);
		pillars(dt);
		lock();
		apart(dt);
	}

	/** The small cube falls through the empty room and locks into its floor. */
	private void key() {
		if (at(.05)) {
			hall.play(FLOOR.add(0, 2, 0), Clip.BREEZE, 1, .5);
		}
		if (at(.45)) {
			hall.play(FLOOR.add(0, 1.5, 0), Clip.BREEZE, 1, .9);
		}
		if (at(LANDS)) {
			hall.play(FLOOR, Clip.SPIKE, 1, .6);
			hall.play(FLOOR, Clip.PANE, .6, .6);
			hall.play(FLOOR, Clip.CRUNCH, .5, .5);
			hall.play(DEEP, Clip.LUB, 1, .5);
			hall.hold(DEEP, Clip.FAR_THUNDER, 1, .9);
		}
	}

	/** Light runs over the floor, up the walls and over the ceiling, and cuts the engravings into them. */
	private void light(double dt) {
		if (!during(LANDS, LOCKS - .06)) {
			return;
		}
		double on = ramp(fight.a, LANDS, LOCKS);
		light.sound(dt, FLOOR.add(0, 2, 0), lerp(.15, 1, on), .6);
		below.sound(dt, DEEP, lerp(.10, .5, on), .5);
		if (chance(lerp(10, 20, on), dt)) {
			grains.cut(front(fight.a), lerp(.6, 1, on));
		}
	}

	/** Where the light is at the moment. */
	private static Vec3 front(double a) {
		double angle = rnd(0, TAU);
		if (a < 1.9 || a < 2.15 && chance(.5, 1)) {
			return inside(angle, 13 * ramp(a, LANDS, 2.15), .1);
		}
		if (a < 2.6) {
			return inside(angle, 13, QueenActs.HIGH * ramp(a, 1.85, 2.85));
		}
		return inside(angle, 13 * (1 - ramp(a, 2.5, 3.35)), QueenActs.HIGH);
	}

	private static Vec3 inside(double angle, double far, double y) {
		return new Vec3(clamp(MIDDLE + Math.sin(angle) * far, 0, QueenActs.SIZE), y, clamp(MIDDLE + Math.cos(angle) * far, 0, QueenActs.SIZE));
	}

	/** The four pillars push out of the floor. */
	private void pillars(double dt) {
		if (during(QueenActs.PILLARS_FROM, QueenActs.PILLARS_UP) && chance(10, dt)) {
			double[] pillar = QueenActs.PILLARS[(int) rnd(0, QueenActs.PILLARS.length)];
			double up = QueenActs.PILLAR_HIGH * ramp(fight.a, QueenActs.PILLARS_FROM, QueenActs.PILLARS_UP);
			grains.stone(new Vec3(pillar[0] + .5, up, pillar[1] + .5), 1);
		}
	}

	/** All pieces lock into each other. */
	private void lock() {
		towards(LOCKS, Clip.INHALING, FLOOR.add(0, 4, 0), Clip.INHALE, 1, 1.1);
		towards(LOCKS, Clip.SHUTTING, new Vec3(MIDDLE, 6, 4), Clip.BOX_SHUT, .9, .5);
		if (at(LOCKS)) {
			hall.play(FLOOR, Clip.SPLIT, .75, .5);
			hall.play(FLOOR, Clip.SPIKE, 1, .5);
			hall.play(DEEP, Clip.EXPLOSION, .7, .5);
		}
	}

	/** They come loose: a blow, and then a long rolling far below, and stone and glass that drift away. */
	private void apart(double dt) {
		towards(APART, .155, new Vec3(3, 4, 5), Clip.SHATTER, .5, .55);
		if (at(APART)) {
			hall.play(new Vec3(17, 4, 8), Clip.CRACK, .55, .55);
			hall.play(new Vec3(1, 3, 12), Clip.CRACK, .45, .65);
			hall.hold(DEEP, Clip.EXPLOSION, .7, .5);
			hall.hold(DEEP, Clip.THUNDER, .5, .6);
			hall.hold(DEEP, Clip.FAR_THUNDER, 1, .7);
		}
		if (at(APART + .15)) {
			hall.hold(new Vec3(-3, 2, 6), Clip.HEAVE, 1, .5);
		}
		if (at(APART + .7)) {
			hall.hold(new Vec3(22, 4, 4), Clip.HEAVE, .8, .6);
			hall.hold(new Vec3(MIDDLE, 10, -4), Clip.DRAUGHT, .5, .6);
		}
		if (during(APART, 5.8)) {
			double gone = ramp(fight.a, APART, 5.8);
			drift(lerp(12, 3, gone), lerp(9, 18, gone), 1 - gone * .7, dt);
		}
	}

	/** Pieces of the room move so far from its middle, {@code often} times a second. */
	private void drift(double often, double far, double strength, double dt) {
		if (chance(often, dt)) {
			grains.stone(round(far, rnd(-3, 9)), strength);
		}
		if (chance(often * .6, dt)) {
			grains.cut(round(far * .9, rnd(0, 8)), strength * .8);
		}
	}

	/** Back there, the fight's clock runs from where the opening had got to down to its beginning again. */
	void close(double dt) {
		if (fight.act != Act.OPEN) {
			// She has to go first.
			return;
		}
		double a = fight.a;
		if (!closing) {
			closing = true;
			was = a;
			if (a > LANDS) {
				hall.play(FLOOR.add(0, 6, 0), Clip.DRAUGHT, .8, 1.2);
				hall.play(new Vec3(-3, 3, 5), Clip.HEAVE, .9, .8);
				hall.play(new Vec3(22, 3, 10), Clip.HEAVE, .8, .9);
			}
		}
		if (a > LOCKS) {
			double gone = ramp(a, LOCKS, 13);
			drift(lerp(14, 5, gone), lerp(8, 16, gone), 1 - gone * .5, dt);
		} else if (a > LANDS) {
			double left = ramp(a, LANDS, LOCKS);
			light.sound(dt, FLOOR.add(0, 2, 0), .7 * left, .6);
			if (chance(12, dt)) {
				grains.cut(front(a), left);
			}
		}
		if (back(SLIDES_HOME)) {
			hall.play(new Vec3(MIDDLE, 6, 4), Clip.BOX_SHUT, .8, .6);
		}
		if (back(LOCKS)) {
			hall.play(FLOOR, Clip.SPLIT, .6, .5);
			hall.play(FLOOR, Clip.SPIKE, 1, .5);
			hall.play(DEEP, Clip.EXPLOSION, .6, .55);
		}
		if (back(LANDS + .1)) {
			hall.play(FLOOR, Clip.SPIKE, .7, .7);
		}
		was = a;
	}

	/** True in the one step in which this moment of the opening comes on the way back. */
	private boolean back(double moment) {
		return was > moment && fight.a <= moment;
	}
}
