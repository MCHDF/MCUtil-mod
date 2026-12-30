package io.github.mchdf.mcutil.client.weapon;

import static io.github.mchdf.mcutil.client.fx.Maths.add;

import io.github.mchdf.mcutil.client.fx.Body;
import io.github.mchdf.mcutil.client.fx.Scene;
import net.minecraft.world.phys.Vec3;

/** 활: the shot and the hit. {@link BowDraw} and {@link ArrowFlight} are what comes before and between. */
final class Bow {
	private Bow() {
	}

	/** An arrow from a fully drawn bow leaves the hand. */
	static void loose(Strike strike, Weapon weapon) {
		Scene scene = strike.scene();
		double k = weapon.force();
		Vec3 from = Aim.muzzle(scene.me());
		Vec3 way = Aim.way(scene.me());
		Pieces.ring(scene, add(from, way, 1.6), way, .18 + .12 * k, weapon.tone(1.4)).life(.25);
		scene.burst(add(from, way, .5), (int) Math.round(4 + 5 * k), Pieces.drops(weapon.tone(1.4)).towards(way, .3).life(.3).gravity(0));
	}

	/** {@code through} if the arrow goes on behind the mob. */
	static void hit(Strike strike, Weapon weapon, Body mob, Vec3 direction, Vec3 at, boolean through) {
		Scene scene = strike.scene();
		Hits.land(strike, weapon, mob, direction, weapon.tone(1.6));
		Pieces.ring(scene, at, direction, .35 + .4 * weapon.force(), weapon.tone(1.4)).life(.35);
		if (through) {
			Pieces.ring(scene, add(at, direction, .35), direction, .75, weapon.tone(1.5)).life(.60).thick(.07);
			Pieces.ring(scene, add(at, direction, .80), direction, .50, weapon.tone(1.5)).life(.75).thick(.07);
		}
	}
}
