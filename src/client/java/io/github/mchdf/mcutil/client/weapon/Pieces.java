package io.github.mchdf.mcutil.client.weapon;

import io.github.mchdf.mcutil.client.fx.Burst;
import io.github.mchdf.mcutil.client.fx.Light;
import io.github.mchdf.mcutil.client.fx.Scene;
import io.github.mchdf.mcutil.client.fx.Wave;
import net.minecraft.world.phys.Vec3;

/** What most of the weapons' effects are made of. */
final class Pieces {
	private Pieces() {
	}

	/** Small drops of light that fall to the ground. */
	static Burst drops(Light... colors) {
		return Burst.of(colors).speed(3).life(.55).size(.045).gravity(9);
	}

	/** Slow puffs that hang in the air. */
	static Burst smoke(Light... colors) {
		return Burst.of(colors).kind(Burst.Kind.SMOKE).gravity(0);
	}

	/** A ring in the air that something has gone through along d. */
	static Wave ring(Scene scene, Vec3 at, Vec3 d, double radius, Light c) {
		return scene.wave(at, radius, c).facing(d).life(.4).thick(.08);
	}
}
