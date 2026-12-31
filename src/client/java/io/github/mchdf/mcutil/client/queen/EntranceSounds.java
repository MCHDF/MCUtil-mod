package io.github.mchdf.mcutil.client.queen;

import static io.github.mchdf.mcutil.client.fx.Maths.add;
import static io.github.mchdf.mcutil.client.fx.Maths.chance;
import static io.github.mchdf.mcutil.client.fx.Maths.lerp;
import static io.github.mchdf.mcutil.client.fx.Maths.ramp;
import static io.github.mchdf.mcutil.client.fx.Maths.rnd;

import io.github.mchdf.mcutil.client.sound.Clip;
import io.github.mchdf.mcutil.client.sound.Voice;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** The black sun opens its eye, comes down, puts on the pieces of the room, and bows. */
final class EntranceSounds extends Score {
	private final Grains grains;
	/** Her eye on its way down out of the sky. */
	private @Nullable Voice coming;

	EntranceSounds(Fight fight, Hall hall, Grains grains) {
		super(fight, hall);
		this.grains = grains;
	}

	/** The void holds its breath until the sun is there. Then the lid of an eye as large as a house moves. */
	void wake() {
		Vec3 sun = her();
		towards(1.0, Clip.INHALING, sun, Clip.INHALE, 1, 1);
		towards(1.0, Clip.CHARGING, sun, Clip.CHARGE, .25, 1.7);
		if (at(1.0)) {
			hall.play(nearer(sun, 7), Clip.EXPLOSION, .7, .5).fade(1.6);
			hall.hold(DEEP, Clip.FAR_THUNDER, 1, .6);
		}
		if (at(1.15)) {
			hall.play(sun, Clip.BOX_OPEN, .5, .5);
			hall.hold(sun, Clip.HEAVE, .7, .9);
		}
		towards(2.5, 1.2, sun, Clip.DRAUGHT, 1, .85);
		if (at(2.05)) {
			hall.play(nearer(sun, 9), Clip.BOX_OPEN, .8, .5);
			hall.play(sun, Clip.SPLIT, .4, .5);
		}
		if (at(2.6)) {
			hall.play(nearer(sun, 9), Clip.LUB, 1, .5);
		}
		look(2.55, -7);
		look(2.95, 7);
		look(3.4, 0);
		if (at(3.66)) {
			hall.play(nearer(sun, 9), Clip.LUB, .8, .52);
		}
	}

	/** The huge eye rolls so far to one side and stands still there. */
	private void look(double moment, double side) {
		if (at(moment)) {
			Vec3 there = add(fight.eye, Shape.SKY, 9).add(side, 0, 0);
			hall.play(there, Clip.ROLL, .5, rnd(.5, .6)).fade(.45);
			hall.play(there, Clip.BREEZE, 1, rnd(.5, .6));
			hall.play(there, Clip.CREAKING_FREEZE, .6, rnd(.6, .8));
		}
	}

	void dress(double dt) {
		comeDown();
		heart();
		if (at(1.5)) {
			hall.play(nearer(her(), 9), Clip.SHOT, .4, .5);
			hall.play(her(), Clip.FREEZE, .8, .6);
		}
		if (during(1.8, 3.3) && chance(10, dt)) {
			grains.cut(about(her(), 2), .9);
		}
		if (at(4.3)) {
			hall.play(her(-2, -2, 1), Clip.STRIP, .7, .6);
			hall.play(her(2, -2, 1), Clip.FREEZE, .7, .7);
		}
		if (at(4.75)) {
			hall.play(her(0, -3, 0), Clip.BREEZE, 1, .8);
		}
		complete();
		if (during(5.95, 6.6) && chance(7, dt)) {
			grains.cut(about(her(0, -4, 0), 2.5), .6);
		}
	}

	private void comeDown() {
		if (at(.11)) {
			coming = hall.hold(her(), Clip.CHARGE, .4, .8);
		}
		if (coming != null && fight.a < 2.1) {
			hall.move(coming, her(), lerp(.4, .75, ramp(fight.a, .1, 2)));
		}
		if (at(2.1)) {
			hall.play(her(), Clip.GUST, .6, .5);
			hall.play(her(), Clip.EXPLOSION, .4, .6).fade(1.2);
		}
	}

	/** Her heart breaks out of the floor and beats on its way to her. */
	private void heart() {
		if (at(.6)) {
			hall.play(FLOOR, Clip.CRUNCH, .8, .6);
			hall.play(FLOOR, Clip.PANE, .7, .7);
			hall.play(FLOOR, Clip.SPIKE, 1, .5);
			hall.play(FLOOR, Clip.EXPLOSION, .45, .8).fade(1);
		}
		if (at(1.3) || at(2.3)) {
			beat(1);
		}
	}

	/** The last plates close, and all of her is there. */
	private void complete() {
		towards(5.75, Clip.SHUTTING, her(0, -3, 0), Clip.BOX_SHUT, .8, .5);
		if (at(5.75)) {
			hall.play(nearer(her(0, -4, 0), 6), Clip.SPLIT, .8, .6);
			hall.play(nearer(her(0, -5, 0), 6), Clip.EXPLOSION, .85, .55).fade(2);
			hall.play(her(), Clip.SONIC_BOOM, .3, .55).fade(1.6);
			hall.hold(DEEP, Clip.FAR_THUNDER, 1, .8);
		}
	}

	/** As she bends down, all of the glass on her moves a little. */
	void greet(double dt) {
		if (at(.1)) {
			hall.hold(her(), Clip.HEAVE, .7, .9);
			hall.play(her(0, -4, 0), Clip.FREEZE, .8, .55);
		}
		if (during(.2, 1.0) && chance(7, dt)) {
			grains.cut(about(her(0, -4, 0), 2), .7);
		}
		if (at(1.1)) {
			beat(.8);
		}
		if (at(1.4)) {
			hall.play(her(0, -3, 0), Clip.CREAKING_TWITCH, .5, .8);
		}
	}

	private void beat(double strength) {
		if (fight.q.heartP != null) {
			hall.play(fight.q.heartP, Clip.LUB, strength, .55);
		}
	}
}
