package io.github.mchdf.mcutil.client.weapon;

import io.github.mchdf.mcutil.client.fx.Body;
import io.github.mchdf.mcutil.client.fx.Light;
import io.github.mchdf.mcutil.client.fx.Scene;
import net.minecraft.world.phys.Vec3;

/** What every weapon leaves on a mob it hits. */
final class Hits {
	private Hits() {
	}

	/** Sparks along the blow, a ring on the floor from the highest tier, and light that rises if the mob dies of it. */
	static void land(Strike strike, Weapon weapon, Body mob, Vec3 direction, Light c) {
		graze(strike, weapon, mob, direction, c);
		if (weapon.tier() == 6) {
			strike.scene().wave(mob.floor(), 1.5, weapon.tone(1.5)).life(.5).thick(.08);
		}
	}

	/** The same without the ring: for small blows that follow each other so fast that their rings would never fade. */
	static void graze(Strike strike, Weapon weapon, Body mob, Vec3 direction, Light c) {
		Scene scene = strike.scene();
		double k = weapon.force();
		scene.burst(mob.chest(), (int) Math.round(4 + 5 * k), Pieces.drops(c, Hues.WHITE).speed(4 + 1.5 * k).towards(direction, .8));
		strike.ifKilled(mob, body -> scene.burst(body.chest(), 16, Pieces.drops(c).speed(1.8).life(1.1).gravity(-1.4).drag(1.4).from(.4)));
	}
}
