package io.github.mchdf.mcutil.client.queen;

import static io.github.mchdf.mcutil.client.fx.Maths.lerp;
import static io.github.mchdf.mcutil.client.fx.Maths.ramp;

import io.github.mchdf.mcutil.client.sound.Clip;
import net.minecraft.world.phys.Vec3;

/** A line of light that runs over the floor: it rolls below and hisses above, and swells as it comes near, so that one hears when to jump. */
final class Runner {
	/** From so many blocks on it is nothing but far away. */
	private static final double HEARD = 6.5;

	private final Steady roll;
	private final Steady hiss;
	private final double pitch;

	/** @param pitch the same for as long as it runs */
	Runner(Hall hall, double pitch) {
		roll = new Steady(hall, Clip.ROLL, 1.9);
		hiss = new Steady(hall, Clip.SEAR, 1.6);
		this.pitch = pitch;
	}

	/**
	 * To be called in every step in which it runs.
	 *
	 * @param at the place of it that is nearest to whoever listens, and {@code gap} how many blocks that is from their feet
	 * @param strength how much of it there is, 0 to 1
	 */
	void run(double dt, Vec3 at, double gap, double strength) {
		double near = 1 - ramp(gap, 0, HEARD);
		roll.sound(dt, at, strength * lerp(.05, 1, near * near), pitch);
		hiss.sound(dt, at, strength * lerp(.03, .6, near * near), pitch * 1.3);
	}

	/** To be called at the end of every step. */
	void step() {
		roll.step();
		hiss.step();
	}
}
