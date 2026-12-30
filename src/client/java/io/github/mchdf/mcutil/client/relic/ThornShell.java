package io.github.mchdf.mcutil.client.relic;

import static io.github.mchdf.mcutil.client.fx.Maths.add;
import static io.github.mchdf.mcutil.client.fx.Maths.clamp;
import static io.github.mchdf.mcutil.client.fx.Maths.hash;
import static io.github.mchdf.mcutil.client.fx.Maths.mix;
import static io.github.mchdf.mcutil.client.fx.Maths.out3;
import static io.github.mchdf.mcutil.client.fx.Maths.rnd;
import static io.github.mchdf.mcutil.client.fx.Maths.unit;

import io.github.mchdf.mcutil.client.fx.Body;
import io.github.mchdf.mcutil.client.fx.Burst;
import io.github.mchdf.mcutil.client.fx.Draw;
import io.github.mchdf.mcutil.client.fx.Effects;
import io.github.mchdf.mcutil.client.fx.Light;
import io.github.mchdf.mcutil.client.fx.Maths;
import io.github.mchdf.mcutil.client.fx.Post;
import io.github.mchdf.mcutil.client.fx.Scene;
import io.github.mchdf.mcutil.client.fx.Style;
import io.github.mchdf.mcutil.client.sound.Clip;
import io.github.mchdf.mcutil.net.Wire;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.phys.Vec3;

/**
 * 가시 껍데기: a shell of light around the player. Blows are caught in it and leave it again as thorns.
 *
 * <p>{@code use} says how long it holds, {@code block} whose blow it has caught, or nobody's.
 */
final class ThornShell extends Fading {
	private static final Light LIME = Light.of(0xA6FF4A, 2.2);
	private static final Light WHITE = Light.rgb(6, 5.6, 5);
	private static final double RADIUS = 1.75;
	/** How high above the feet its middle is. */
	private static final double MIDDLE = 1.1;
	private static final int THORNS = 26;
	/** The plugin answers a blow this many seconds after it. */
	private static final double ANSWER = .1;

	// The sound is in F. Every blow goes one chord further: the glass of the shell rings above, the thorns fly up the chord.
	/** By then the shell has grown, and the chord with it. */
	private static final double GROWN = .35;
	/** How long the soft swell and the thorn take at their own pitch, one to its loudest moment, the other to be heard at all. */
	private static final double SPELL_PEAK = .27;
	private static final double THORN_START = .05;
	private static final int[] STRINGS = {53, 60, 65};
	private static final int[] SWELL = {65, 69, 72, 79};
	private static final int[] TIPS = {81, 84, 86, 89, 91, 96};
	private static final int[] GLASS = {84, 88, 81, 86, 91};
	private static final int[][] ANSWERS = {{57, 60, 65}, {57, 60, 64}, {57, 62, 65}, {58, 62, 65}, {55, 60, 64}};
	/** The chord that swells up to its end, and the way back home to F. */
	private static final int[] LEAVING = {58, 62, 67};
	private static final int[] HOME = {77, 72, 69, 65, 60};
	/** Blows that follow each other more quickly than this are not heard one by one. */
	private static final double APART = .15;

	private final double holding;
	/** Who struck since the last step, -1 being nobody that can be seen. */
	private final List<Integer> caught = new ArrayList<>();
	private final List<Blow> blows = new ArrayList<>();
	private boolean burst;
	/** How many blows have been heard, and when the last one was. */
	private int heard;
	private double heardAt = -1;

	/** A blow in the shell and the thorns that answer it. */
	private static final class Blow {
		private static final double SECONDS = .6;

		private final Vec3 at;
		private final int mob;
		private final double seed = rnd(0, 30);
		private double age;

		private Blow(Vec3 at, int mob) {
			this.at = at;
			this.mob = mob;
		}
	}

	private ThornShell(double seconds) {
		holding = seconds;
	}

	static void hear(Wire.RelicFx message) {
		switch (message.act()) {
			case "use" -> Effects.start(new ThornShell(message.n().getFirst()), message.who());
			case "block" -> {
				ThornShell shell = Effects.find(ThornShell.class, message.who());
				if (shell != null) {
					shell.caught.add(message.mobs().isEmpty() ? -1 : message.mobs().getFirst());
				}
			}
			case "end" -> cut(ThornShell.class, message.who());
			default -> {
			}
		}
	}

	@Override
	void begin(Scene scene) {
		scene.call("thorn_shell", LIME);
		scene.wave(scene.me().floor(), 3.4, LIME).bend(.04);
		scene.shake(.3);
		soundGrowing(scene);
		soundLeaving(scene);
	}

	@Override
	boolean go(Scene scene, double dt) {
		for (int id : caught) {
			catchBlow(scene, id);
		}
		caught.clear();
		blows.forEach(blow -> blow.age += dt);
		blows.removeIf(blow -> blow.age > Blow.SECONDS);
		if (scene.t > holding && !burst) {
			burst = true;
			scene.burst(scene.me().feet().add(0, 1.2, 0), 60, Burst.of(LIME).speed(4).from(1.6).life(.8));
			scene.wave(scene.me().floor(), 5, LIME).bend(.04);
			soundBurst(scene);
		}
		return !burst || !blows.isEmpty();
	}

	private void catchBlow(Scene scene, int id) {
		Vec3 middle = middle(scene);
		Body mob = scene.body(id);
		Vec3 out = mob == null ? scene.me().ahead() : unit(mob.chest().subtract(middle));
		Vec3 at = add(middle, out, RADIUS);
		blows.add(new Blow(at, id));
		scene.wave(at, 1.1, LIME).life(.4).plane(unit(out.cross(Maths.UP)), Maths.UP);
		soundBlow(scene, at, id);
		scene.later(ANSWER, () -> {
			Body struck = scene.body(id);
			if (struck != null) {
				Blows.strike(scene, struck, LIME, out);
				scene.burst(struck.chest(), 20, Burst.of(LIME).speed(5).towards(out, .3).life(.5));
				scene.shake(.4);
			}
		});
	}

	// ---- what it sounds like ----

	/** Wood and leaves creak open, a chord spreads upwards until the shell stands, and the tips of the thorns glitter. A deep horn stays. */
	private void soundGrowing(Scene scene) {
		Vec3 at = scene.me().chest();
		scene.sound(at, Clip.BASS, .38, Clip.BASS.pitch(41));
		scene.sound(at, Clip.HORN_DEEP, .08, Clip.HORN_DEEP.pitch(41));
		scene.sound(at, Clip.HORN, .14, Clip.HORN.pitch(53));
		scene.sound(at, Clip.HORN, .11, Clip.HORN.pitch(60));
		scene.sound(at, Clip.BRANCH, .50, .7);
		later(scene, .14, () -> scene.sound(at, Clip.BRANCH, .42, 1));
		for (int i = 0; i < 3; i++) {
			double pitch = .8 + i * .22;
			later(scene, .05 + i * .10, () -> scene.sound(at, Clip.LEAVES, .8, pitch));
		}
		for (int i = 0; i < STRINGS.length; i++) {
			int note = STRINGS[i];
			later(scene, .05 + i * .05, () -> scene.sound(at, Clip.GUITAR, .42, Clip.GUITAR.pitch(note)));
		}
		for (int note : SWELL) {
			double pitch = Clip.SPELL.pitch(note);
			later(scene, GROWN - SPELL_PEAK / pitch, () -> scene.sound(at, Clip.SPELL, .36, pitch));
		}
		for (int i = 0; i < TIPS.length; i++) {
			int note = TIPS[i];
			later(scene, .20 + i * .03, () -> scene.sound(at, Clip.XYLOPHONE, .5, Clip.XYLOPHONE.pitch(note)));
		}
		later(scene, GROWN, () -> scene.sound(at, Clip.CHIME, .40, Clip.CHIME.pitch(TIPS[TIPS.length - 1])));
	}

	/** Shortly before its end another chord swells, loudest in the moment the shell bursts. */
	private void soundLeaving(Scene scene) {
		for (int note : LEAVING) {
			double pitch = Clip.SPELL.pitch(note);
			later(scene, holding - SPELL_PEAK / pitch, () -> scene.sound(scene.me().chest(), Clip.SPELL, .34, pitch));
		}
		later(scene, holding - .4, () -> scene.sound(scene.me().chest(), Clip.BRANCH, .32, .6));
	}

	/**
	 * On top of the plugin's shield the shell rings like wood and glass. The thorns are heard when they strike, if there is
	 * somebody to strike.
	 */
	private void soundBlow(Scene scene, Vec3 at, int id) {
		if (scene.t - heardAt < APART) {
			return;
		}
		heardAt = scene.t;
		int blow = heard++ % ANSWERS.length;
		scene.sound(at, Clip.XYLOPHONE, .9, Clip.XYLOPHONE.pitch(GLASS[blow]));
		scene.sound(at, Clip.CHIME, .70, Clip.CHIME.pitch(GLASS[blow]));
		for (int i = 0; i < ANSWERS[blow].length; i++) {
			int note = ANSWERS[blow][i];
			double pitch = Clip.THORN.pitch(note + 12);
			double strikes = scene.t + ANSWER + i * .045;
			later(scene, strikes - THORN_START / pitch, () -> soundStruck(scene, id, Clip.THORN, .46, pitch));
			later(scene, strikes, () -> soundStruck(scene, id, Clip.GUITAR, .68, Clip.GUITAR.pitch(note)));
		}
	}

	private static void soundStruck(Scene scene, int id, Clip clip, double volume, double pitch) {
		Body struck = scene.body(id);
		if (struck != null) {
			scene.sound(struck.chest(), clip, volume, pitch);
		}
	}

	/** Leaves scatter, and the chord falls back home. The sparks last longer than the fall. */
	private void soundBurst(Scene scene) {
		scene.mute();
		Vec3 at = scene.me().chest();
		scene.sound(at, Clip.HORN, .15, Clip.HORN.pitch(53));
		scene.sound(at, Clip.HORN, .12, Clip.HORN.pitch(57));
		scene.sound(at, Clip.BRANCH, .50, .85);
		for (int i = 0; i < 3; i++) {
			double pitch = 1.3 - i * .25;
			later(scene, scene.t + i * .11, () -> scene.sound(at, Clip.LEAVES, .8, pitch));
		}
		for (int i = 0; i < HOME.length; i++) {
			int note = HOME[i];
			later(scene, scene.t + i * .075, () -> {
				scene.sound(at, Clip.VIBRAPHONE, .26, Clip.VIBRAPHONE.pitch(note));
				scene.sound(at, Clip.GLOCKENSPIEL, .24, Clip.GLOCKENSPIEL.pitch(note + 24));
			});
		}
		later(scene, scene.t + HOME.length * .075, () -> {
			scene.sound(at, Clip.BASS, .40, Clip.BASS.pitch(41));
			scene.sound(at, Clip.GUITAR, .50, Clip.GUITAR.pitch(53));
		});
	}

	/** At this second of the shell, if it has not been cut short by then. */
	private void later(Scene scene, double second, Runnable what) {
		scene.cue(second - scene.t, () -> {
			if (there == 1) {
				what.run();
			}
		});
	}

	private static Vec3 middle(Scene scene) {
		return scene.me().feet().add(0, MIDDLE, 0);
	}

	@Override
	public void draw(Scene scene, Draw d, Post post) {
		if (!burst) {
			drawShell(scene, d, post);
		}
		for (Blow blow : blows) {
			drawThorns(scene, d, blow);
		}
	}

	private void drawShell(Scene scene, Draw d, Post post) {
		double t = scene.t;
		double k = Math.min(1, t * 4) * Math.min(1, (holding - t) * 3) * there;
		double r = RADIUS * (.4 + .6 * out3(t * 3));
		Vec3 middle = middle(scene);
		d.dome(middle, r, LIME.fade(.5 * k), Style.SHIELD, 1, 26, 0, -.35);
		for (int i = 0; i < THORNS; i++) {
			double e = Math.asin(1 - (i + .5) / THORNS * 1.35);
			double h = i * 2.39996;
			Vec3 out = new Vec3(Math.cos(e) * Math.cos(h), Math.sin(e), Math.cos(e) * Math.sin(h));
			Vec3 foot = add(middle, out, r * .98);
			Vec3 tip = add(middle, out, r + .55 + Math.sin(t * 5 + i) * .06);
			Light c = (i % 4 == 0 ? WHITE : LIME).fade(.9 * k);
			d.ribbon(List.of(foot, mix(foot, tip, .5), tip), u -> .075 * (1 - u) + .004, u -> c, Style.ENERGY, 3, 2, i);
		}
		d.flat(scene.me().feet().add(0, .03, 0), 2.5, LIME.fade(.7 * k), Style.CIRCLE, clamp(t * 2), t * .6, 1);
		d.lamp(scene.me().feet().add(0, 1.6, 0), 6, LIME.times(.25 * k));
		post.tint(.92, 1.05, .88, .4 * k);
	}

	private void drawThorns(Scene scene, Draw d, Blow blow) {
		double k = (1 - blow.age / Blow.SECONDS) * there;
		d.over().glow(blow.at, .8 * k, LIME.fade(.8 * k));
		d.lamp(blow.at, 6, LIME.times(k));
		Body mob = scene.body(blow.mob);
		if (mob == null) {
			return;
		}
		for (int i = 0; i < 3; i++) {
			Vec3 from = blow.at.add((hash(blow.seed + i) - .5) * .8, (hash(blow.seed + i + 4) - .5) * .8, 0);
			d.bolt(from, mob.chest(), blow.seed + i * 5 + Math.floor(blow.age * 24), .055, LIME.fade(k), 1, .08);
		}
	}
}
