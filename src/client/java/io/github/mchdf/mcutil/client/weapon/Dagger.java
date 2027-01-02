package io.github.mchdf.mcutil.client.weapon;

import static io.github.mchdf.mcutil.client.fx.Maths.add;
import static io.github.mchdf.mcutil.client.fx.Maths.out3;

import io.github.mchdf.mcutil.client.fx.Body;
import io.github.mchdf.mcutil.client.fx.Light;
import io.github.mchdf.mcutil.client.fx.Maths;
import io.github.mchdf.mcutil.client.fx.Scene;
import net.minecraft.world.phys.Vec3;

/** 비도: what its throws and cuts look like. The daggers themselves are {@link Daggers}. */
final class Dagger {
	private static final double CUT = .34;
	/** Between the cuts of several daggers on one mob. */
	private static final double APART = .035;
	private static final int MOST_CUTS = 6;

	private Dagger() {
	}

	/** One leaves the hand, or an extra one of 멀티 샷 beside it. */
	static void leave(Scene scene, Weapon weapon, Vec3 hand, Vec3 way, boolean extra) {
		double k = weapon.force();
		if (extra) {
			Pieces.ring(scene, add(hand, way, 1.1), way, .20 + .06 * k, weapon.tone(1.5)).life(.25);
			scene.burst(add(hand, way, .9), 5, Pieces.drops(Hues.WHITE, weapon.tone(1.4)).towards(way, .6).life(.3).size(.035));
		} else {
			Pieces.ring(scene, add(hand, way, 1.2), way, .14 + .06 * k, weapon.tone(1.2)).life(.2);
		}
	}

	/** {@code through} if the dagger goes on behind the mob. */
	static void hit(Strike strike, Weapon weapon, Body mob, Vec3 direction, Vec3 at, boolean through) {
		Hits.graze(strike, weapon, mob, direction, weapon.tone(1.6));
		if (through) {
			Pieces.ring(strike.scene(), add(at, direction, .5), direction, .6, weapon.tone(1.4));
		} else {
			Pieces.ring(strike.scene(), at, direction, .26 + .12 * weapon.force(), weapon.tone(1.3)).life(.25);
		}
	}

	/** One goes into a wall or the floor. */
	static void stick(Scene scene, Weapon weapon, Vec3 at, Vec3 way) {
		scene.burst(add(at, way, -.2), 9, Pieces.drops(weapon.tone(1.3), Hues.WHITE).speed(2.6));
	}

	/** So many daggers are torn out of a mob, or go through it, on their way back; {@code deep} if 깊이 박기 makes that worse. */
	static void cut(Strike strike, Weapon weapon, Body mob, Vec3 direction, int count, boolean deep) {
		Scene scene = strike.scene();
		Hits.land(strike, weapon, mob, direction, weapon.tone(1.6));
		scene.burst(mob.chest(), 4 + 3 * Math.min(count, MOST_CUTS), Pieces.drops(Hues.BLOOD, weapon.tone(1.4)).speed(4).towards(direction, .35).life(.45));
		for (int i = 0; i < Math.min(count, MOST_CUTS); i++) {
			stroke(strike, mob, i * APART, i * 1.05 + .4, weapon.tone(2));
		}
		if (deep) {
			scene.burst(mob.chest(), 4 + 3 * count, Pieces.drops(Hues.BLOOD, weapon.tone(1.6)).speed(2 + .5 * count).life(.5).size(.05).gravity(5));
			if (count > 2) {
				Pieces.ring(scene, mob.chest(), scene.me().look(), .3 + .09 * count, weapon.tone(1.5)).life(.35);
			}
		}
	}

	/** 칼바람 passes over a mob, always the same way round. */
	static void whirl(Strike strike, Weapon weapon, Body mob) {
		Vec3 out = mob.feet().subtract(strike.scene().me().feet());
		Vec3 along = Maths.unit(new Vec3(-out.z, 0, out.x));
		Hits.graze(strike, weapon, mob, along, weapon.tone(1.5));
		stroke(strike, mob, 0, Maths.rnd(-.5, .5), weapon.tone(2));
	}

	/** A cut across a mob's chest, at an angle from the right of the screen. */
	private static void stroke(Strike strike, Body mob, double wait, double angle, Light c) {
		strike.show(wait, CUT, (d, post, u) -> d.over().streak(mob.chest(), add(d.right().scale(Math.cos(angle)), d.up(), Math.sin(angle)),
				.85 * out3(u * 4), .06 * (1 - u), c.fade(1 - u)));
	}
}
