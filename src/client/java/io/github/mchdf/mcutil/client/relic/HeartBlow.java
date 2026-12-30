package io.github.mchdf.mcutil.client.relic;

import static io.github.mchdf.mcutil.client.fx.Maths.add;

import io.github.mchdf.mcutil.client.fx.Body;
import io.github.mchdf.mcutil.client.fx.Burst;
import io.github.mchdf.mcutil.client.fx.Draw;
import io.github.mchdf.mcutil.client.fx.Effect;
import io.github.mchdf.mcutil.client.fx.Maths;
import io.github.mchdf.mcutil.client.fx.Post;
import io.github.mchdf.mcutil.client.fx.Scene;
import io.github.mchdf.mcutil.client.sound.Clip;
import java.util.List;
import net.minecraft.world.phys.Vec3;

/** A blow on the beat of {@link BeatingHeart}: the blade leaves a golden arc and sparks fly off the mob. */
final class HeartBlow implements Effect {
	/** A blade reaches no farther; what is hit beyond that was shot. */
	private static final double BLADE = 5;

	private final List<Integer> mobs;
	private final int cells;
	private final boolean ready;

	/** {@code cells} are full with this blow; {@code ready} if the last of them has only now become so, for its own player. */
	HeartBlow(List<Integer> mobs, int cells, boolean ready) {
		this.mobs = mobs;
		this.cells = cells;
		this.ready = ready;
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
		soundBlow(scene, add(me.eye(), me.look(), 1.8));
		return false;
	}

	/**
	 * In place of the plugin's heartbeat: a deep beat and a fist into flesh, with a squelch, harder with every cell. When the
	 * last of them has just become full, the heart swells and its sinews tighten.
	 */
	private void soundBlow(Scene scene, Vec3 at) {
		scene.sound(at, Clip.LUB, .50 + .07 * cells, .95);
		scene.sound(at, Clip.FLESH_HIT, .40 + .04 * cells, Maths.rnd(.65, .75));
		scene.sound(at, Clip.KNOCK, .28 + .05 * cells, Maths.rnd(.58, .65));
		scene.sound(at, Clip.SQUISH, .65, Maths.rnd(.7, .82));
		if (ready) {
			scene.sound(at, Clip.RAVAGER_BITE, .35, .6);
			scene.sound(at, Clip.LEATHER, 1, .5);
			scene.sound(at, Clip.LEASH, .9, .55);
		}
	}

	@Override
	public void draw(Scene scene, Draw d, Post post) {
	}
}
