package io.github.mchdf.mcutil.client.weapon;

import static io.github.mchdf.mcutil.client.fx.Maths.add;

import io.github.mchdf.mcutil.client.fx.Body;
import io.github.mchdf.mcutil.client.fx.Burst;
import io.github.mchdf.mcutil.client.fx.Ground;
import io.github.mchdf.mcutil.client.fx.Light;
import io.github.mchdf.mcutil.client.fx.Scene;
import io.github.mchdf.mcutil.client.fx.Wave;
import net.minecraft.world.phys.Vec3;

/** 도끼: a steep, heavy arc that goes on into the ground and breaks it. */
final class Axe {
	private static final double REACH = 3.6;

	private Axe() {
	}

	static void swing(Strike strike, Weapon weapon) {
		double k = weapon.force();
		Light c = weapon.tone(.9 + .5 * k);
		strike.show(.32, new Arc(c, 1, .95, 1.02, .7 + .5 * k, .4 + .5 * k));
		strike.scene().later(.10, () -> crush(strike.scene(), weapon, c));
	}

	private static void crush(Scene scene, Weapon weapon, Light c) {
		double k = weapon.force();
		int rank = weapon.rank();
		Vec3 at = place(scene);
		Wave wave = scene.wave(at, .9 + .8 * k, c).life(.42).thick(.10);
		if (rank > 0) {
			wave.crack(.8 + .65 * k);
		}
		if (rank > 1) {
			wave.bend(.03);
		}
		scene.burst(at, (int) Math.round(5 + 7 * k), Burst.of(Hues.STONE, Hues.STONE.times(1.8)).speed(3.4).up(2.6).life(.7).size(.07).gravity(13));
		scene.burst(at, 5 + 3 * rank, Pieces.smoke(Hues.STONE).speed(1.6).life(.7).size(.22));
		scene.shake(.16 + .1 * rank);
	}

	/** At the feet of the mob it strikes, or on the ground ahead. */
	private static Vec3 place(Scene scene) {
		Body mob = Aim.target(scene, REACH);
		if (mob != null) {
			return mob.floor();
		}
		Body me = scene.me();
		Vec3 ahead = add(me.eye(), me.look(), 2.4);
		return new Vec3(ahead.x, Ground.below(new Vec3(ahead.x, me.feet().y + .5, ahead.z)) + .05, ahead.z);
	}

	static void hit(Strike strike, Weapon weapon, Body mob, Vec3 direction) {
		Hits.land(strike, weapon, mob, direction, weapon.tone(1.6));
	}
}
