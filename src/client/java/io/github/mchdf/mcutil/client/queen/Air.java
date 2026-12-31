package io.github.mchdf.mcutil.client.queen;

import static io.github.mchdf.mcutil.client.fx.Maths.TAU;
import static io.github.mchdf.mcutil.client.fx.Maths.rnd;

import io.github.mchdf.mcutil.client.sound.Clip;
import io.github.mchdf.mcutil.client.sound.Voice;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.phys.Vec3;

/**
 * The empty space round the room, hardly to be heard, so that one notices when it is silent: one breath of deep air after
 * the other from somewhere far around, now and then stone that moves far away, and glass that settles. In the white void the
 * air is thin and sharp.
 */
final class Air {
	/** So quickly it comes back and goes, as a share of all of it in a second. */
	private static final double COMES = .8;
	private static final double GOES = 1.6;
	/** So long one breath is heard. */
	private static final double BREATH = 14;

	private static final class Breath {
		private final Voice voice;
		private final Vec3 from;
		private final double loud;
		private double age;

		private Breath(Voice voice, Vec3 from, double loud) {
			this.voice = voice;
			this.from = from;
			this.loud = loud;
		}
	}

	private final Hall hall;
	private final List<Breath> breaths = new ArrayList<>();
	private double strength;
	private double breath;
	private double stone = rnd(5, 9);
	private double glass = rnd(2, 5);

	Air(Hall hall) {
		this.hall = hall;
	}

	/**
	 * @param wanted how much of it there is to be, 0 to 1
	 * @param thin whether it is that of the white void
	 */
	void step(double dt, Vec3 ear, double wanted, boolean thin) {
		strength = strength < wanted ? Math.min(wanted, strength + dt * COMES) : Math.max(wanted, strength - dt * GOES);
		breaths.removeIf(one -> (one.age += dt) > BREATH);
		breaths.forEach(one -> hall.move(one.voice, one.from, one.loud * Math.max(.001, strength)));
		if (strength <= 0) {
			return;
		}
		if ((breath -= dt) <= 0) {
			breath = thin ? rnd(1.6, 2.6) : rnd(2.6, 4.2);
			Vec3 from = around(ear, 12, rnd(-3, 6));
			double loud = thin ? rnd(.6, .9) : rnd(.4, .6);
			breaths.add(new Breath(hall.play(from, thin ? Clip.THIN_AIR : Clip.VOID_AIR, loud * strength, thin ? rnd(1.1, 1.5) : rnd(.54, .66)), from, loud));
		}
		if ((stone -= dt) <= 0) {
			stone = rnd(7, 13);
			hall.play(around(ear, 13, rnd(-9, 2)), thin ? Clip.FAR_THUNDER : Clip.HEAVE, rnd(.25, .4) * strength, thin ? rnd(1.2, 1.5) : rnd(.5, .6));
		}
		if ((glass -= dt) <= 0) {
			glass = rnd(2.5, 6);
			hall.play(around(ear, rnd(7, 12), rnd(0, 6)), Clip.CREAKING_FREEZE, rnd(.12, .22) * strength, thin ? rnd(1.5, 1.9) : rnd(.9, 1.3));
		}
	}

	private static Vec3 around(Vec3 ear, double far, double up) {
		double angle = rnd(0, TAU);
		return ear.add(Math.cos(angle) * far, up, Math.sin(angle) * far);
	}

	/** It has been broken off with everything else. */
	void stop() {
		breaths.clear();
		strength = 0;
		breath = 0;
	}
}
