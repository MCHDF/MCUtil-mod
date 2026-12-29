package io.github.mchdf.mcutil.client.relic;

import io.github.mchdf.mcutil.client.fx.Body;
import io.github.mchdf.mcutil.client.fx.Burst;
import io.github.mchdf.mcutil.client.fx.Light;
import io.github.mchdf.mcutil.client.fx.Scene;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** What a relic's blow leaves on a mob. */
final class Blows {
	private static final Light SPARK = Light.of(0xFFF2D0, 5);

	private Blows() {
	}

	/** Without a direction the sparks fly off to all sides. */
	static void strike(Scene scene, Body mob, Light c, @Nullable Vec3 direction) {
		strike(scene, mob.chest(), c, direction);
	}

	/** At a place, for a mob that may be gone already. */
	static void strike(Scene scene, Vec3 chest, Light c, @Nullable Vec3 direction) {
		Burst sparks = Burst.of(c, SPARK).speed(6).life(.45).size(.05).gravity(9);
		scene.burst(chest, 14, direction == null ? sparks : sparks.towards(direction, .9));
	}
}
