package io.github.mchdf.mcutil.client.relic;

import static io.github.mchdf.mcutil.client.fx.Maths.TAU;
import static io.github.mchdf.mcutil.client.fx.Maths.lerp;
import static io.github.mchdf.mcutil.client.fx.Maths.out3;
import static io.github.mchdf.mcutil.client.fx.Maths.unit;

import io.github.mchdf.mcutil.client.fx.Body;
import io.github.mchdf.mcutil.client.fx.Burst;
import io.github.mchdf.mcutil.client.fx.Draw;
import io.github.mchdf.mcutil.client.fx.Effect;
import io.github.mchdf.mcutil.client.fx.Light;
import io.github.mchdf.mcutil.client.fx.Post;
import io.github.mchdf.mcutil.client.fx.Scene;
import io.github.mchdf.mcutil.client.fx.Style;
import io.github.mchdf.mcutil.client.sound.Clip;
import io.github.mchdf.mcutil.client.sound.Voice;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.phys.Vec3;

/** The full {@link BeatingHeart} bursts: three waves run out from the player and throw back whom they reach. */
final class HeartBurst implements Effect {
	private static final double LENGTH = 1.2;
	private static final int FLAMES = 12;
	/** Seconds from one of the three waves to the next. */
	private static final double GAP = .16;

	// A chord for every wave, up to D major: B flat, C and D. A mob that is struck adds a note of the one that sounds.
	private static final int[][] HORNS = {{58, 62, 65}, {60, 64, 67}, {50, 62, 66, 69}};
	private static final int[] GROUND = {34, 36, 38};
	private static final int[][] STRUCK = {{82, 86, 89}, {84, 88, 91}, {86, 90, 93}};
	private static final int[] RUN = {62, 66, 69, 74, 78};
	/** So many mobs at most are heard at a time, a time being so many seconds, and in all. */
	private static final int VOICES = 3;
	private static final double MOMENT = .05;
	private static final int MOST = 8;

	private final List<Integer> mobs;
	/** Seconds the wave takes for every block. */
	private final double pace;
	/** Where the player stood; they may walk on. */
	private Vec3 at = Vec3.ZERO;
	private boolean begun;
	private final List<Voice> horns = new ArrayList<>();
	private int heard;
	private int together;
	private double moment = -1;

	HeartBurst(List<Integer> mobs, double pace) {
		this.mobs = mobs;
		this.pace = pace;
	}

	@Override
	public boolean step(Scene scene, double dt) {
		if (!begun) {
			begun = true;
			begin(scene);
		}
		scene.fov = lerp(scene.fov, 70, Math.min(1, dt * 4));
		return scene.t < LENGTH;
	}

	private void begin(Scene scene) {
		at = scene.me().feet();
		scene.call("beating_heart", BeatingHeart.HEART);
		scene.shake(1);
		scene.fov = 92;
		for (int i = 0; i < 3; i++) {
			Light c = i % 2 == 0 ? BeatingHeart.HEART : BeatingHeart.BEAT;
			double crack = i == 0 ? 6 : 0;
			int wave = i;
			scene.cue(i * GAP, () -> soundWave(scene, wave));
			scene.later(i * GAP, () -> scene.wave(at.add(0, .06, 0), 9, c).bend(.08).crack(crack).life(.9).thick(.06));
		}
		scene.burst(at.add(0, .4, 0), 90, Burst.of(BeatingHeart.BEAT, BeatingHeart.HEART).speed(9).up(3).life(.9));
		for (int id : mobs) {
			Body mob = scene.body(id);
			if (mob != null) {
				Vec3 away = mob.feet().subtract(at).multiply(1, 0, 1);
				scene.later(away.length() * pace, () -> strike(scene, id, unit(away)));
			}
		}
	}

	private void strike(Scene scene, int id, Vec3 away) {
		Body mob = scene.body(id);
		if (mob != null) {
			Blows.strike(scene, mob, BeatingHeart.HEART, away);
			soundStruck(scene, mob);
		}
	}

	/** Horns, bell and drum on every wave, each chord giving way to the next; the plugin's explosion lies below. */
	private void soundWave(Scene scene, int wave) {
		Vec3 from = at.add(0, 1, 0);
		horns.forEach(Voice::fade);
		horns.clear();
		boolean last = wave == HORNS.length - 1;
		for (int i = 0; i < HORNS[wave].length; i++) {
			horns.add(scene.sound(from, Clip.HORN, last ? .36 - .03 * i : .26, Clip.HORN.pitch(HORNS[wave][i])));
		}
		scene.sound(from, Clip.KICK, .5, .8 + .1 * wave);
		scene.sound(from, Clip.BASS, .45, Clip.BASS.pitch(GROUND[wave]));
		scene.sound(from, Clip.BELL, .7 + .1 * wave, Clip.BELL.pitch(GROUND[wave] + 12));
		if (last) {
			for (int i = 0; i < RUN.length; i++) {
				int note = RUN[i];
				scene.cue(.05 + i * .04, () -> scene.sound(from, Clip.HARP, .42, Clip.HARP.pitch(note)));
			}
			scene.cue(.25, () -> scene.sound(from, Clip.SHIMMER, .7, 1));
		}
	}

	private void soundStruck(Scene scene, Body mob) {
		if (scene.t - moment > MOMENT) {
			moment = scene.t;
			together = 0;
		}
		if (together++ < VOICES && heard < MOST) {
			int[] chord = STRUCK[Math.min(STRUCK.length - 1, (int) (scene.t / GAP))];
			scene.sound(mob.chest(), Clip.GLOCKENSPIEL, .5, Clip.GLOCKENSPIEL.pitch(chord[heard++ % chord.length]));
		}
	}

	@Override
	public void draw(Scene scene, Draw d, Post post) {
		double k = 1 - scene.t / LENGTH;
		post.speed(1.2 * k * k);
		post.flash(Light.rgb(1.3, .12, .06), .45 * Math.max(0, 1 - scene.t * 4));
		post.chroma(.02 * k);
		d.lamp(at.add(0, 1.5, 0), 14, BeatingHeart.HEART.times(.7 * k));
		double r = 8 * out3(scene.t / .8);
		for (int i = 0; i < FLAMES; i++) {
			double h = (double) i / FLAMES * TAU + .2;
			List<Vec3> leap = List.of(around(h, r * .3, .1), around(h + .1, r * .7, .8), around(h, r, .1));
			d.ribbon(leap, .16 * k, (i % 2 == 0 ? BeatingHeart.HEART : BeatingHeart.BEAT).fade(k), Style.ENERGY, 6, 8, i);
		}
	}

	private Vec3 around(double angle, double r, double up) {
		return at.add(Math.cos(angle) * r, up, Math.sin(angle) * r);
	}
}
