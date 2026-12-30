package io.github.mchdf.mcutil.client.relic;

import static io.github.mchdf.mcutil.client.fx.Maths.add;
import static io.github.mchdf.mcutil.client.fx.Maths.ease;
import static io.github.mchdf.mcutil.client.fx.Maths.lerp;
import static io.github.mchdf.mcutil.client.fx.Maths.rnd;

import io.github.mchdf.mcutil.client.fx.Burst;
import io.github.mchdf.mcutil.client.fx.Draw;
import io.github.mchdf.mcutil.client.fx.Effects;
import io.github.mchdf.mcutil.client.fx.Light;
import io.github.mchdf.mcutil.client.fx.Post;
import io.github.mchdf.mcutil.client.fx.Scene;
import io.github.mchdf.mcutil.client.fx.Style;
import io.github.mchdf.mcutil.client.sound.Clip;
import io.github.mchdf.mcutil.client.sound.Sounds;
import io.github.mchdf.mcutil.net.Wire;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import net.minecraft.world.phys.Vec3;

/**
 * 핏빛 눈물: what is cut out of a mob flows back to the player as streams of blood.
 *
 * <p>{@code use} says for how long; {@code flow} from which place blood comes just now.
 */
final class BloodTear extends Fading {
	private static final Light RED = Light.of(0xFF1626, 3.6);
	private static final Light BLOOD = Light.of(0xC4001C, 3);
	private static final Light HAND = Light.rgb(1.6, .05, .10);
	/** A weapon that hits many at once does not need more streams than these. */
	private static final int MOST = 36;
	/** How quickly the veins throb: they do whenever the sine of this times the seconds is 1. */
	private static final double THROB = 6.5;
	/** A stream reaches the hand after so many seconds, the next one of the same wound a little later. */
	private static final double ARRIVES = .55;
	private static final double BEHIND = .06;

	// The sound is in A minor, as the respawn anchor hums an A. Every cut goes one chord further; their highest notes are a lament.
	private static final int[] OPENING = {64, 69, 71, 76};
	private static final int[][] CHORDS = {{64, 72, 76}, {65, 69, 77}, {67, 72, 76}, {62, 67, 74}, {60, 65, 72}, {57, 62, 69}, {59, 64, 71}, {59, 64, 68}};
	/** What throbs, in turn. */
	private static final int[] DEEP = {33, 40};
	/** Whatever is cut within so many seconds is one cut. */
	private static final double MOMENT = .15;

	private final double lasting;
	private final List<Vec3> wounds = new ArrayList<>();
	private final Deque<Stream> streams = new ArrayDeque<>();
	/** How many cuts there have been, when the last one began and how many mobs it has met. */
	private int cuts;
	private double cutAt = -1;
	private int met;

	private static final class Stream {
		private final Vec3 wound;
		private final double seed = rnd(0, 30);
		/** How far it swings out to the side and upwards on its way. */
		private final double aside = rnd(-.9, .9);
		private final double up = rnd(.2, 1.2);
		private double age;

		private Stream(Vec3 wound, double delay) {
			this.wound = wound;
			age = -delay;
		}

		private void draw(double t, double there, Draw d) {
			if (age < 0) {
				return;
			}
			Vec3 to = d.view(.05, -.62, -.95);
			Vec3 middle = add(add(wound, to, 1).scale(.5), d.right(), aside).add(0, up, 0);
			double head = ease(age / ARRIVES);
			double tail = ease((age - .4) / .6);
			List<Vec3> points = new ArrayList<>(21);
			for (int i = 0; i <= 20; i++) {
				double u = lerp(tail, head, i / 20.0);
				double q = 1 - u;
				Vec3 p = add(add(wound.scale(q * q), middle, 2 * q * u), to, u * u);
				double wave = u * 14 + seed + t * 9;
				points.add(p.add(Math.sin(wave) * .04, Math.sin(wave + 1) * .04, Math.sin(wave + 2) * .04));
			}
			d.ribbon(points, u -> .055 * Math.sin(u * Math.PI * .9 + .2), u -> RED.fade(.95 * there), Style.ENERGY, 6, 6, seed);
			d.glow(points.getLast(), .16, RED.fade(.7 * (1 - age) * there));
		}
	}

	private BloodTear(double seconds) {
		lasting = seconds;
	}

	static void hear(Wire.RelicFx message) {
		switch (message.act()) {
			case "use" -> Effects.start(new BloodTear(message.n().getFirst()), message.who());
			case "flow" -> {
				BloodTear tear = Effects.find(BloodTear.class, message.who());
				if (tear != null) {
					List<Double> n = message.n();
					tear.wounds.add(new Vec3(n.get(1), n.get(2), n.get(3)));
				}
			}
			case "end" -> cut(BloodTear.class, message.who());
			default -> {
			}
		}
	}

	@Override
	void begin(Scene scene) {
		scene.call("blood_tear", RED);
		scene.shake(.4);
		scene.wave(scene.me().floor(), 5, RED).bend(.05);
		scene.burst(add(scene.me().eye(), scene.me().look(), 1), 40, Burst.of(RED).speed(3).life(.8).size(.05));
		soundUse(scene);
		soundThrobs(scene);
	}

	@Override
	boolean go(Scene scene, double dt) {
		if (scene.struck() && scene.t < lasting) {
			scene.swing(RED, 1.35);
		}
		for (Vec3 wound : wounds) {
			Blows.strike(scene, wound, RED, scene.me().look());
			scene.burst(wound, 22, Burst.of(RED, BLOOD).speed(4).life(.7).gravity(12).size(.06));
			scene.shake(.3);
			soundCut(scene, wound);
			for (int i = 0; i < 3; i++) {
				streams.add(new Stream(wound, i * BEHIND));
			}
		}
		wounds.clear();
		while (streams.size() > MOST) {
			streams.removeFirst();
		}
		streams.forEach(stream -> stream.age += dt);
		streams.removeIf(stream -> stream.age >= 1);
		if (scene.t < lasting || !streams.isEmpty()) {
			return true;
		}
		soundRest(scene);
		return false;
	}

	// ---- what it sounds like ----

	/** A gush, and a dark chord on the plugin's anchor. The harp rises to a note that hangs in the air and falls like a tear. */
	private void soundUse(Scene scene) {
		Vec3 at = scene.me().chest();
		scene.sound(at, Clip.HORN_DEEP, .20, Clip.HORN_DEEP.pitch(33));
		scene.sound(at, Clip.HORN, .24, Clip.HORN.pitch(52));
		scene.sound(at, Clip.HORN, .19, Clip.HORN.pitch(60));
		scene.sound(at, Clip.SQUISH, .40, .7);
		scene.sound(at, Clip.SQUIRT, .30, .7);
		for (int i = 0; i < OPENING.length; i++) {
			int note = OPENING[i];
			later(scene, .06 + i * .07, () -> scene.sound(at, Clip.HARP, .38, Clip.HARP.pitch(note)));
		}
		later(scene, .66, () -> {
			scene.sound(at, Clip.HARP, .50, Clip.HARP.pitch(72));
			scene.sound(at, Clip.VIBRAPHONE, .22, Clip.VIBRAPHONE.pitch(64));
			scene.sound(at, Clip.BUBBLE, .70, 1.3);
		});
	}

	/**
	 * A single soft string with every throb of the veins, for whoever sees them. It must not be taken for the heart that
	 * beats when life is low.
	 */
	private void soundThrobs(Scene scene) {
		int throb = 0;
		for (double t = Math.PI / 2 / THROB; t < lasting; t += 2 * Math.PI / THROB) {
			int note = DEEP[throb++ % DEEP.length];
			later(scene, t, () -> {
				if (scene.own()) {
					Sounds.inside(Clip.BASS, .36, Clip.BASS.pitch(note));
				}
			});
		}
	}

	/** A wet cut, and the next chord note by note as its streams reach the hand. A second mob makes it fuller, more are not heard. */
	private void soundCut(Scene scene, Vec3 wound) {
		if (scene.t - cutAt > MOMENT) {
			cutAt = scene.t;
			met = 0;
			cuts++;
		}
		int[] chord = CHORDS[(cuts - 1) % CHORDS.length];
		met++;
		if (met == 1) {
			scene.sound(wound, Clip.SQUISH, .34, 1.25 + cuts % 3 * .12);
			scene.sound(wound, Clip.SQUIRT, .18, 1.5 + cuts % 4 * .1);
			for (int i = 0; i < chord.length; i++) {
				int note = chord[i];
				double volume = i == chord.length - 1 ? .70 : .42;
				later(scene, scene.t + ARRIVES + i * BEHIND, () -> scene.sound(scene.me().chest(), Clip.HARP, volume, Clip.HARP.pitch(note)));
			}
		} else if (met == 2) {
			scene.sound(wound, Clip.SPLAT, .45, 1.3);
			later(scene, scene.t + ARRIVES, () -> scene.sound(scene.me().chest(), Clip.VIBRAPHONE, .26, Clip.VIBRAPHONE.pitch(chord[0])));
		}
	}

	/**
	 * Once the last stream has arrived, everything comes to rest on A. Nothing may be left to keep the scene alive, so all
	 * of it begins now.
	 */
	private void soundRest(Scene scene) {
		scene.mute();
		Vec3 at = scene.me().chest();
		scene.sound(at, Clip.BASS, .45, Clip.BASS.pitch(33));
		scene.sound(at, Clip.HORN, .14, Clip.HORN.pitch(57));
		scene.sound(at, Clip.HORN, .10, Clip.HORN.pitch(64));
		scene.sound(at, Clip.VIBRAPHONE, .22, Clip.VIBRAPHONE.pitch(60));
		scene.sound(at, Clip.HARP, .42, Clip.HARP.pitch(69));
	}

	/** At this second of the tear, if it has not been cut short by then. */
	private void later(Scene scene, double second, Runnable what) {
		scene.cue(second - scene.t, () -> {
			if (there == 1) {
				what.run();
			}
		});
	}

	@Override
	public void draw(Scene scene, Draw d, Post post) {
		double k = Math.clamp((lasting - scene.t) * 1.5, 0, 1) * there;
		if (k > 0) {
			double beat = .5 + .5 * Math.pow(Math.max(0, Math.sin(scene.t * THROB)), 6);
			post.veins(k * (.65 + .35 * beat));
			post.tint(1.18, .82, .82, .5 * k);
			post.hand(HAND, .55 * k);
			d.lamp(d.view(.4, -.2, -1), 4, RED.times(.28 * k));
		}
		for (Stream stream : streams) {
			stream.draw(scene.t, there, d);
		}
	}
}
