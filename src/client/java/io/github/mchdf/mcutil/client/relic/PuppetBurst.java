package io.github.mchdf.mcutil.client.relic;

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
	// B minor at last, which the music box of the threads has not come back to.
	private static final int[] HORNS = {54, 59, 62, 66};
	private static final int[] RUN = {78, 76, 74, 73, 70, 66, 62, 59};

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

	/** All threads break at once and the music box falls to pieces, over a low B and dark horns; the plugin adds the explosion. */
	private void soundBurst(Scene scene) {
		scene.sound(at, Clip.BASS, .65, Clip.BASS.pitch(35));
		scene.sound(at, Clip.BELL, .8, Clip.BELL.pitch(47));
		for (int i = 0; i < HORNS.length; i++) {
			scene.sound(at, Clip.HORN, .36 - i * .04, Clip.HORN.pitch(HORNS[i]));
		}
		for (int i = 0; i < 3; i++) {
			double pitch = 1.9 - i * .3;
			scene.cue(i * .05, () -> scene.sound(at, Clip.SNAP, .55, pitch));
		}
		for (int i = 0; i < RUN.length; i++) {
			int note = RUN[i];
			scene.cue(.06 + i * .035, () -> {
				scene.sound(at, Clip.HARP, .45, Clip.HARP.pitch(note));
				scene.sound(at, Clip.GLOCKENSPIEL, .45, Clip.GLOCKENSPIEL.pitch(note + 24));
			});
		}
	}

	@Override
	public void draw(Scene scene, Draw d, Post post) {
	}
}
