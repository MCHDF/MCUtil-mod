package io.github.mchdf.mcutil.client.relic;

import static io.github.mchdf.mcutil.client.fx.Maths.add;

import io.github.mchdf.mcutil.client.fx.Body;
import io.github.mchdf.mcutil.client.fx.Burst;
import io.github.mchdf.mcutil.client.fx.Draw;
import io.github.mchdf.mcutil.client.fx.Effect;
import io.github.mchdf.mcutil.client.fx.Post;
import io.github.mchdf.mcutil.client.fx.Scene;
import io.github.mchdf.mcutil.client.sound.Clip;
import java.util.List;
import net.minecraft.world.phys.Vec3;

/** A blow on the beat of {@link BeatingHeart}: the blade leaves a golden arc and sparks fly off the mob. */
final class HeartBlow implements Effect {
	/** A blade reaches no farther; what is hit beyond that was shot. */
	private static final double BLADE = 5;

	// The more cells are full, the higher: D, F, A and C over chords of D minor, and D major with all five. The last three
	// take turns while the heart stays full.
	private static final int[] TUNE = {62, 65, 69, 72, 74, 78, 69};
	private static final int[][] CHORDS = {{57, 62, 65}, {60, 65, 69}, {65, 69, 74}, {67, 72, 76}, {62, 66, 69}, {66, 69, 74}, {57, 62, 66}};
	private static final int FULL = 4;
	/** What says that the heart has just become full. */
	private static final int[] HORNS = {62, 66, 69};
	private static final int[] RUN = {62, 66, 69, 74, 78};
	private static int turn;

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

	/** On top of the plugin's heartbeat: the blow itself, and its note over a chord. */
	private void soundBlow(Scene scene, Vec3 at) {
		int step = Math.clamp(cells, 1, FULL + 1) - 1;
		if (step == FULL && !ready) {
			step += turn++ % (TUNE.length - FULL);
		}
		int note = TUNE[step];
		scene.sound(at, Clip.CRIT, .28, .9 + .05 * cells);
		scene.sound(at, Clip.VIBRAPHONE, .45, Clip.VIBRAPHONE.pitch(note));
		scene.sound(at, Clip.GLOCKENSPIEL, .50, Clip.GLOCKENSPIEL.pitch(note + 24));
		if (ready) {
			soundReady(scene, at);
			return;
		}
		int[] chord = CHORDS[step];
		for (int i = 0; i < chord.length; i++) {
			int string = chord[i];
			scene.cue(i * .018, () -> scene.sound(at, Clip.HARP, .36, Clip.HARP.pitch(string)));
		}
	}

	private void soundReady(Scene scene, Vec3 at) {
		scene.sound(at, Clip.BELL, .85, Clip.BELL.pitch(50));
		for (int horn : HORNS) {
			scene.sound(at, Clip.HORN, .20, Clip.HORN.pitch(horn));
		}
		for (int i = 0; i < RUN.length; i++) {
			int string = RUN[i];
			scene.cue(.03 + i * .04, () -> scene.sound(at, Clip.HARP, .42, Clip.HARP.pitch(string)));
		}
		scene.cue(.2, () -> scene.sound(at, Clip.SHIMMER, .7, 1));
	}

	@Override
	public void draw(Scene scene, Draw d, Post post) {
	}
}
