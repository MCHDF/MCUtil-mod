package io.github.mchdf.mcutil.client.relic;

import io.github.mchdf.mcutil.client.fx.Body;
import io.github.mchdf.mcutil.client.fx.Burst;
import io.github.mchdf.mcutil.client.fx.Light;
import io.github.mchdf.mcutil.client.fx.Scene;
import net.minecraft.world.phys.Vec3;

/** What a relic's blow leaves on a mob. */
final class Blows {
	private static final Light SPARK = Light.of(0xFFF2D0, 5);

	private Blows() {
	}

	static void strike(Scene scene, Body mob, Light c, Vec3 direction) {
		scene.burst(mob.chest(), 14, sparks(c).towards(direction, .9));
	}

	/** Without a direction it sprays to all sides. */
	static void strike(Scene scene, Body mob, Light c) {
		scene.burst(mob.chest(), 14, sparks(c));
	}

	private static Burst sparks(Light c) {
		return Burst.of(c, SPARK).speed(6).life(.45).size(.05).gravity(9);
	}
}
