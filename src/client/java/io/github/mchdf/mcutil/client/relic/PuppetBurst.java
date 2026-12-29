package io.github.mchdf.mcutil.client.relic;

import static io.github.mchdf.mcutil.client.fx.Maths.unit;

import io.github.mchdf.mcutil.client.fx.Body;
import io.github.mchdf.mcutil.client.fx.Burst;
import io.github.mchdf.mcutil.client.fx.Draw;
import io.github.mchdf.mcutil.client.fx.Effect;
import io.github.mchdf.mcutil.client.fx.Ground;
import io.github.mchdf.mcutil.client.fx.Post;
import io.github.mchdf.mcutil.client.fx.Scene;
import java.util.List;
import net.minecraft.world.phys.Vec3;

/** The last thread of {@link PuppetString} has snapped: the puppet bursts and throws back whoever stands near. */
final class PuppetBurst implements Effect {
	private final Vec3 at;
	private final List<Integer> mobs;

	PuppetBurst(Vec3 at, List<Integer> mobs) {
		this.at = at;
		this.mobs = mobs;
	}

	@Override
	public boolean step(Scene scene, double dt) {
		scene.shake(.8);
		scene.wave(new Vec3(at.x, Ground.below(at) + .05, at.z), 5, PuppetString.THREAD).bend(.07).crack(3);
		scene.burst(at, 26, Burst.of(PuppetString.THREAD).speed(2.2).life(1.3).size(.06).gravity(-1.6).drag(1.4).from(.5));
		for (int id : mobs) {
			Body mob = scene.body(id);
			if (mob != null) {
				Vec3 away = mob.feet().subtract(at).multiply(1, 0, 1);
				Blows.strike(scene, mob, PuppetString.THREAD, away.length() < .3 ? null : unit(away));
			}
		}
		return false;
	}

	@Override
	public void draw(Scene scene, Draw d, Post post) {
	}
}
