package io.github.mchdf.mcutil.client.weapon;

import static io.github.mchdf.mcutil.client.fx.Maths.add;
import static io.github.mchdf.mcutil.client.fx.Maths.out3;

import io.github.mchdf.mcutil.client.fx.Body;
import io.github.mchdf.mcutil.client.fx.Draw;
import io.github.mchdf.mcutil.client.fx.Light;
import net.minecraft.world.phys.Vec3;

/** 검: arcs from the right and the left in turn, two at once from the higher tiers, and the cut they leave on every mob. */
final class Sword {
	private static final double CUT = .34;

	private Sword() {
	}

	static void swing(Strike strike, Weapon weapon) {
		double k = weapon.force();
		int side = strike.side;
		double tilt = side * -.12;
		strike.show(.30, new Arc(weapon.tone(.9 + .5 * k), side, tilt, 1, .5 + .42 * k, .5 + .6 * k));
		if (weapon.rank() == 2) {
			strike.show(.04, .34, new Arc(weapon.tone(.9), side, tilt - side * .16, 1.22, .55, .4));
		}
	}

	static void hit(Strike strike, Weapon weapon, Body mob, Vec3 direction) {
		Hits.land(strike, weapon, mob, direction, weapon.tone(1.6));
		if (weapon.rank() > 0) {
			Light c = weapon.tone(2);
			double angle = strike.side * .45;
			strike.show(CUT, (d, post, u) -> cut(d, mob.chest(), angle, c, u));
		}
	}

	private static void cut(Draw d, Vec3 at, double angle, Light c, double u) {
		Vec3 along = add(d.right().scale(Math.cos(angle)), d.up(), Math.sin(angle));
		d.over().streak(at, along, .85 * out3(u * 4), .06 * (1 - u), c.fade(1 - u));
	}
}
