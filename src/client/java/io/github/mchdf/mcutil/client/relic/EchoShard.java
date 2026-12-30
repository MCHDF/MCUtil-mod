package io.github.mchdf.mcutil.client.relic;

import static io.github.mchdf.mcutil.client.fx.Maths.clamp;
import static io.github.mchdf.mcutil.client.fx.Maths.ramp;

import io.github.mchdf.mcutil.client.fx.Body;
import io.github.mchdf.mcutil.client.fx.Draw;
import io.github.mchdf.mcutil.client.fx.Effects;
import io.github.mchdf.mcutil.client.fx.Light;
import io.github.mchdf.mcutil.client.fx.Maths;
import io.github.mchdf.mcutil.client.fx.Post;
import io.github.mchdf.mcutil.client.fx.Scene;
import io.github.mchdf.mcutil.client.sound.Clip;
import io.github.mchdf.mcutil.net.Wire;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.world.phys.Vec3;

/**
 * 메아리 조각: sound drawn on the world. Waves run over floor and walls, and every mob they have touched shows as light,
 * behind pillars too, and rings on with all the others.
 *
 * <p>{@code use} says from where and how fast the wave runs and how often the mobs ring; {@code heard} whom it has just
 * touched; {@code ring} who rings now.
 */
final class EchoShard extends Fading {
	private static final Light CYAN = Light.of(0x37E6F5, 2.6);
	/** Two more waves follow the first after these seconds. */
	private static final double[] WAVES = {0, .32, .64};
	private static final double FARTHEST = 34;
	/** How long a ring glows. */
	private static final double RING = .75;
	/** How long the light takes to leave the mobs after the last ring. */
	private static final double LEAVING = .8;
	/** A ring this late will not come: nobody is left who could. */
	private static final double LATE = .5;

	// The sound is in E, as the game's amethyst is. The melody climbs with every ring while the bass goes down.
	private static final double[] LOUDNESS = {1, .6, .36};
	private static final int[] RUN = {64, 66, 68, 71, 73, 76, 78};
	private static final int[] MELODY = {88, 90, 92, 95, 97};
	private static final Clip[] CRYSTALS = {Clip.CRYSTAL_E, Clip.CRYSTAL_TAP, Clip.CRYSTAL_GS, Clip.CRYSTAL_B, Clip.CRYSTAL_CS};
	private static final int[] BASS = {40, 39, 37, 35, 33};
	private static final int[][] CHORDS = {{59, 64, 68}, {59, 66, 71}, {61, 64, 68}, {56, 64, 71}, {61, 68, 76}};
	/** What swells up to each ring. */
	private static final int[] SWELLS = {88, 83, 85, 88, 88};
	/** So many mobs at most are heard at a time. */
	private static final int VOICES = 3;

	private final Vec3 from;
	private final double speed;
	private final double gap;
	private final int times;
	private final Set<Integer> heard = new LinkedHashSet<>();
	private final List<Integer> touched = new ArrayList<>();
	private boolean ringing;
	private int rings;
	/** Seconds since the last ring. */
	private double rung = RING;

	private EchoShard(List<Double> n) {
		from = new Vec3(n.get(0), n.get(1), n.get(2));
		speed = n.get(3);
		gap = n.get(5);
		times = n.get(6).intValue();
	}

	static void hear(Wire.RelicFx message) {
		switch (message.act()) {
			case "use" -> Effects.start(new EchoShard(message.n()), message.who());
			case "heard" -> {
				EchoShard echo = Effects.find(EchoShard.class, message.who());
				if (echo != null) {
					echo.touched.addAll(message.mobs());
				}
			}
			case "ring" -> {
				EchoShard echo = Effects.find(EchoShard.class, message.who());
				if (echo != null) {
					echo.ring(message.n().getFirst().intValue(), message.mobs());
				}
			}
			case "end" -> cut(EchoShard.class, message.who());
			default -> {
			}
		}
	}

	private void ring(int count, List<Integer> mobs) {
		rings = count;
		ringing = true;
		heard.clear();
		heard.addAll(mobs);
	}

	@Override
	void begin(Scene scene) {
		scene.call("echo_shard", CYAN);
		scene.shake(.35);
		soundScan(scene);
	}

	/** The plugin itself lets the sonic boom be heard; this is what glitters on it, and what grows towards each ring. */
	private void soundScan(Scene scene) {
		for (int i = 0; i < WAVES.length; i++) {
			double loud = LOUDNESS[i];
			later(scene, WAVES[i], () -> {
				scene.sound(from, Clip.BELL, .9 * loud, Clip.BELL.pitch(52.4));
				scene.sound(from, Clip.FLAP, .30 * loud, .8);
				scene.sound(from, Clip.VIBRAPHONE, .32 * loud, Clip.VIBRAPHONE.pitch(64));
				scene.sound(from, Clip.VIBRAPHONE, .26 * loud, Clip.VIBRAPHONE.pitch(71));
				scene.sound(from, Clip.CRYSTAL_E, .8 * loud, 1);
				scene.sound(from, Clip.CRYSTAL_B, .6 * loud, 1);
			});
		}
		scene.sound(from, Clip.SHIMMER, .7, 1);
		for (int i = 0; i < RUN.length; i++) {
			int note = RUN[i];
			later(scene, .03 + i * .035, () -> scene.sound(from, Clip.HARP, .24, Clip.HARP.pitch(note)));
		}
		for (int i = 0; i < Math.min(times, SWELLS.length); i++) {
			double pitch = Clip.BELL_SWELL.pitch(SWELLS[i]);
			later(scene, gap * (i + 1) - Clip.SWELLING / pitch, () -> {
				if (!heard.isEmpty()) {
					scene.sound(scene.me().chest(), Clip.BELL_SWELL, .55, pitch);
				}
			});
		}
	}

	private void soundHeard(Scene scene, Body mob) {
		int count = Math.min(heard.size(), MELODY.length) - 1;
		scene.sound(mob.chest(), Clip.SCULK_CLICK, .30, 1.2 + count * .08);
		scene.sound(mob.chest(), Clip.CRYSTAL_TAP, .8, Clip.CRYSTAL_TAP.pitch(MELODY[count]));
	}

	private void soundRing(Scene scene) {
		int ring = Math.clamp(rings, 1, MELODY.length) - 1;
		double loud = .72 + .07 * ring;
		Vec3 at = scene.me().chest();
		scene.sound(at, Clip.BASS, .55 * loud, Clip.BASS.pitch(BASS[ring]));
		scene.sound(at, Clip.VIBRAPHONE, .34 * loud, Clip.VIBRAPHONE.pitch(CHORDS[ring][0]));
		scene.sound(at, Clip.GLOCKENSPIEL, .34 * loud, Clip.GLOCKENSPIEL.pitch(MELODY[ring]));
		scene.sound(at, CRYSTALS[ring], loud, CRYSTALS[ring].pitch(MELODY[ring]));
		for (int i = 0; i < CHORDS[ring].length; i++) {
			int note = CHORDS[ring][i];
			later(scene, scene.t + i * .02, () -> scene.sound(at, Clip.HARP, .36 * loud, Clip.HARP.pitch(note)));
		}
		if (rings == times) {
			scene.sound(at, Clip.SHIMMER, .7, 1);
		}
	}

	/** At this second of the scan, if it has not been cut short by then. */
	private void later(Scene scene, double second, Runnable what) {
		scene.cue(second - scene.t, () -> {
			if (there == 1) {
				what.run();
			}
		});
	}

	@Override
	boolean go(Scene scene, double dt) {
		Vec3 side = scene.me().side();
		int voices = 0;
		for (int id : touched) {
			Body mob = scene.body(id);
			if (mob != null) {
				if (heard.add(id) && voices++ < VOICES) {
					soundHeard(scene, mob);
				}
				Blows.strike(scene, mob, CYAN, null);
				scene.wave(mob.chest(), 1.6, CYAN).life(.5).plane(side, Maths.UP);
			}
		}
		touched.clear();
		rung += dt;
		if (ringing) {
			ringing = false;
			rung = 0;
			soundRing(scene);
			for (int id : heard) {
				Body mob = scene.body(id);
				if (mob != null) {
					Blows.strike(scene, mob, CYAN, null);
					scene.wave(mob.chest(), 1.3, CYAN.times(.6)).life(.6).thick(.06).plane(side, Maths.UP);
					scene.wave(mob.floor(), 1.4, CYAN.times(.6)).life(.7);
				}
			}
		}
		if (rings < times && scene.t > gap * (rings + 1) + LATE) {
			rings++;
			heard.clear();
		}
		return scene.t < gap * times + LEAVING;
	}

	@Override
	public void draw(Scene scene, Draw d, Post post) {
		double t = scene.t;
		double k = (1 - ramp(t, 0, 2.4)) * there;
		for (double after : WAVES) {
			double r = (t - after) * speed;
			if (r < FARTHEST) {
				post.scan(from, r, CYAN.times(.55 * there));
			}
		}
		if (t < .5) {
			post.ripple(t * 2, .05 * (1 - t * 2));
		}
		post.tint(.55, .92, 1.15, .75 * k + .25 * (1 - ramp(t, 4, 5)) * there);
		post.chroma(.010 * k);
		d.lamp(from, 9, CYAN.times(.8 * k));
		drawHeard(scene, d);
	}

	private void drawHeard(Scene scene, Draw d) {
		double last = gap * times;
		double left = (1 - ramp(scene.t, last, last + LEAVING)) * there;
		double u = clamp(rung / RING);
		// The glow swells before it rings.
		double next = rings < times ? Math.pow(clamp(scene.t / gap - rings), 4) : 0;
		Light c = CYAN.fade((.30 + .22 * next + .20 * (1 - u) * (1 - u)) * left);
		for (int id : heard) {
			Body mob = scene.body(id);
			if (mob != null && mob.alive()) {
				d.through().aura(id, c, .1 + .10 * (1 - u) * u * 4, .9);
				if (u < 1) {
					d.lamp(mob.chest(), 3.5, CYAN.times(.22 * (1 - u) * left));
				}
			}
		}
	}
}
