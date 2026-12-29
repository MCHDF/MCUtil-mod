package io.github.mchdf.mcutil.client.weapon;

import static io.github.mchdf.mcutil.client.fx.Maths.add;
import static io.github.mchdf.mcutil.client.fx.Maths.clamp;
import static io.github.mchdf.mcutil.client.fx.Maths.mix;
import static io.github.mchdf.mcutil.client.fx.Maths.out3;

import io.github.mchdf.mcutil.client.fx.Body;
import io.github.mchdf.mcutil.client.fx.Draw;
import io.github.mchdf.mcutil.client.fx.Light;
import io.github.mchdf.mcutil.client.fx.Scene;
import io.github.mchdf.mcutil.client.fx.Style;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.phys.Vec3;

/** 삼지창: water that shoots forward with a thrust and splashes where it hits. Its flight is a {@link TridentFlight}. */
final class Trident {
	private static final double REACH = 3.9;
	private static final int STEPS = 12;

	private Trident() {
	}

	/** The colour of its water: the sea with a little of the tier. */
	static Light water(Weapon weapon) {
		return Hues.SEA.mix(weapon.tone(1.4), .25);
	}

	static void thrust(Strike strike, Weapon weapon) {
		strike.scene().later(.06, () -> {
			Scene scene = strike.scene();
			Body me = scene.me();
			Body mob = Aim.target(scene, REACH);
			Vec3 ahead = me.look();
			Vec3 from = Aim.muzzle(me).add(0, -.2, 0);
			Vec3 to = mob == null ? add(me.eye(), ahead, 3.6) : add(mob.chest(), ahead, .9);
			strike.show(.32, (d, post, u) -> jab(d, weapon, from, to, u));
			Pieces.ring(scene, mob == null ? add(me.eye(), ahead, 2.6) : add(mob.chest(), ahead, -.35), ahead, .5 + .35 * weapon.force(), Hues.SEA).life(.32);
		});
	}

	private static void jab(Draw d, Weapon weapon, Vec3 from, Vec3 to, double u) {
		double left = 1 - u;
		double wide = .05 + .10 * weapon.force();
		List<Vec3> points = new ArrayList<>(STEPS + 1);
		for (int i = 0; i <= STEPS; i++) {
			points.add(mix(from, to, (double) i / STEPS * out3(u * 3)));
		}
		Light c = water(weapon).fade(left);
		Light core = Hues.WHITE.fade(left * .9);
		d.over().ribbon(points, v -> wide * Math.sin(clamp(v * .9 + .1) * Math.PI) * left, v -> c, Style.ENERGY, 3, 7, 2);
		d.over().ribbon(points, v -> .02 * left * (.4 + v), v -> core, Style.STREAK, 0, 0, 0);
		d.lamp(to, 4, Hues.SEA.times(.4 * left));
	}

	static void hit(Strike strike, Weapon weapon, Body mob, Vec3 direction) {
		land(strike, weapon, mob, direction);
		strike.scene().burst(mob.chest(), (int) Math.round(6 + 8 * weapon.force()), Pieces.drops(Hues.SEA, Hues.FOAM).speed(3.4).up(1.6).life(.7).gravity(11));
	}

	/** Thrown, it hits harder. */
	static void hitThrown(Strike strike, Weapon weapon, Body mob, Vec3 direction, Vec3 at) {
		double k = weapon.force();
		land(strike, weapon, mob, direction);
		Pieces.ring(strike.scene(), at, direction, .7 + .5 * k, Hues.SEA).life(.45).thick(.10);
		strike.scene().burst(at, (int) Math.round(10 + 12 * k), Pieces.drops(Hues.SEA, Hues.FOAM).speed(4.4).up(1.6).life(.8).gravity(11));
	}

	private static void land(Strike strike, Weapon weapon, Body mob, Vec3 direction) {
		Hits.land(strike, weapon, mob, direction, Hues.SEA.mix(weapon.tone(1.5), .35));
	}

	static void leave(Strike strike, Weapon weapon) {
		Body me = strike.scene().me();
		Vec3 way = Aim.way(me);
		Pieces.ring(strike.scene(), add(Aim.muzzle(me), way, 1.6), way, .26 + .12 * weapon.force(), Hues.SEA).life(.3);
	}

	/** It is back in the hand. */
	static void caught(Strike strike) {
		strike.show(.3, (d, post, u) -> d.over().glow(d.view(.42, -.3, -1), .30 * (1 - u), Hues.SEA.fade((1 - u) * .6), 0));
	}
}
