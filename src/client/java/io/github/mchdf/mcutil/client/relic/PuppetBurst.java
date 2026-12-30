package io.github.mchdf.mcutil.client.relic;

import static io.github.mchdf.mcutil.client.fx.Maths.rnd;
import static io.github.mchdf.mcutil.client.fx.Maths.unit;

import io.github.mchdf.mcutil.client.fx.Body;
import io.github.mchdf.mcutil.client.fx.Burst;
import io.github.mchdf.mcutil.client.fx.Draw;
import io.github.mchdf.mcutil.client.fx.Effect;
import io.github.mchdf.mcutil.client.fx.Ground;
import io.github.mchdf.mcutil.client.fx.Post;
import io.github.mchdf.mcutil.client.fx.Scene;
import io.github.mchdf.mcutil.client.sound.Clip;
import java.util.List;
import net.minecraft.world.phys.Vec3;

/** The last thread of {@link PuppetString} has snapped: the puppet bursts and throws back whoever stands near. */
final class PuppetBurst implements Effect {
	/** So many pieces of the puppet are heard to fall, from the first second to the last one, the last ones farther apart. */
	private static final int PIECES = 9;
	private static final double FIRST = .24;
	private static final double LAST = 1.4;
	/** What it was made of. */
	private static final Clip[] PARTS = {Clip.BONE, Clip.WOOD_CLICK, Clip.STEM, Clip.WOOD};

	private final Vec3 at;
	private final List<Integer> mobs;

	PuppetBurst(Vec3 at, List<Integer> mobs) {
		this.at = at;
		this.mobs = mobs;
	}

	@Override
	public boolean step(Scene scene, double dt) {
		soundBurst(scene);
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

	/** Wood cracks and splinters over the plugin's explosion, then arms, bones and pegs clatter to the ground all about and bounce once more. */
	private void soundBurst(Scene scene) {
		scene.sound(at, Clip.WOOD_BREAK, .45, .85);
		scene.sound(at, Clip.HORN_BREAK, .6, .75);
		Vec3 ground = new Vec3(at.x, Ground.below(at) + .1, at.z);
		for (int i = 0; i < PIECES; i++) {
			double u = (double) i / PIECES;
			Clip part = PARTS[i % PARTS.length];
			Vec3 place = ground.add(rnd(-2.5, 2.5), 0, rnd(-2.5, 2.5));
			double when = FIRST + (LAST - FIRST) * Math.pow(u, 1.4) + rnd(-.03, .03);
			double loud = rnd(.8, 1) * (1 - .5 * u);
			scene.cue(when, () -> scene.sound(place, part, loud, rnd(.78, .92)));
			if (i % 2 == 0) {
				scene.cue(when + rnd(.08, .13), () -> scene.sound(place, part, loud * .45, rnd(.9, 1.05)));
			}
		}
	}

	@Override
	public void draw(Scene scene, Draw d, Post post) {
	}
}
