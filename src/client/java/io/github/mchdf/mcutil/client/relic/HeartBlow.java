package io.github.mchdf.mcutil.client.relic;

import static io.github.mchdf.mcutil.client.fx.Maths.add;

import io.github.mchdf.mcutil.client.fx.Body;
import io.github.mchdf.mcutil.client.fx.Burst;
import io.github.mchdf.mcutil.client.fx.Draw;
import io.github.mchdf.mcutil.client.fx.Effect;
import io.github.mchdf.mcutil.client.fx.Post;
import io.github.mchdf.mcutil.client.fx.Scene;
import java.util.List;

/** A blow on the beat of {@link BeatingHeart}: the blade leaves a golden arc and sparks fly off the mob. */
final class HeartBlow implements Effect {
	/** A blade reaches no farther; what is hit beyond that was shot. */
	private static final double BLADE = 5;
	private final List<Integer> mobs;

	HeartBlow(List<Integer> mobs) {
		this.mobs = mobs;
	}

	@Override
	public boolean step(Scene scene, double dt) {
		Body me = scene.me();
		for (int id : mobs) {
			Body mob = scene.body(id);
			if (mob == null) {
				continue;
			}
			Blows.strike(scene, mob, BeatingHeart.BEAT, me.look());
			if (mob.feet().distanceTo(me.feet()) < BLADE) {
				scene.swing(BeatingHeart.BEAT, 1.45);
			}
		}
		scene.burst(add(me.eye(), me.look(), 1.8), 24, Burst.of(BeatingHeart.BEAT, BeatingHeart.HEART).speed(4).life(.5));
		scene.shake(.5);
		return false;
	}

	@Override
	public void draw(Scene scene, Draw d, Post post) {
	}
}
