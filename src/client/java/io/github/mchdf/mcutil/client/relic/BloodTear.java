package io.github.mchdf.mcutil.client.relic;

import static io.github.mchdf.mcutil.client.fx.Maths.add;
import static io.github.mchdf.mcutil.client.fx.Maths.ease;
import static io.github.mchdf.mcutil.client.fx.Maths.lerp;
import static io.github.mchdf.mcutil.client.fx.Maths.mix;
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
import io.github.mchdf.mcutil.client.sound.Voice;
import io.github.mchdf.mcutil.net.Wire;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import net.minecraft.sounds.SoundEvents;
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

	/** A throb of flesh is at its loudest so long after its start. */
	private static final double SWELLS = .1;
	/** How long the blood of the drop splashes. */
	private static final double SPLASHES = .8;
	/** Blood is sucked out of a wound so long after it was torn. */
	private static final double SUCKED = .08;
	/** Whatever is cut within so many seconds is one cut. */
	private static final double MOMENT = .15;

	private final double lasting;
	private final List<Vec3> wounds = new ArrayList<>();
	private final Deque<Stream> streams = new ArrayDeque<>();
	/** When the last cut began and how many mobs it has met. */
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

	/** One heavy drop bursts: a slap, a thud deep in the flesh, and blood gushes out all around, until only drops of it fall. */
	private void soundUse(Scene scene) {
		Sounds.instead(SoundEvents.RESPAWN_ANCHOR_CHARGE);
		Vec3 at = scene.me().chest();
		scene.sound(at, Clip.MUD, .8, .6);
		scene.sound(at, Clip.STRONG_HIT, .75, .5);
		scene.sound(at, Clip.SQUISH, 1, .5);
		scene.sound(at, Clip.SQUIRT, .6, .6);
		Voice splash = scene.sound(at, Clip.SPLASH, .75, .7);
		// The recording splashes a second time, which would cover the first blows.
		scene.later(SPLASHES, splash::fade);
		soundDrop(scene, .62, .60);
		soundDrop(scene, .88, .50);
		soundDrop(scene, 1.30, .40);
		// The veins fade, and it drips away.
		soundDrop(scene, lasting - .60, .70);
		soundDrop(scene, lasting - .42, .55);
		soundDrop(scene, lasting - .16, .45);
	}

	private void soundDrop(Scene scene, double second, double volume) {
		later(scene, second + rnd(-.05, .05), () -> scene.sound(scene.me().floor(), Clip.SMALL_SQUISH, volume, rnd(.75, .90)));
	}

	/**
	 * Flesh swells dully with every throb of the veins, and something wet trickles after it, never quite the same; for whoever
	 * sees them. The first throb goes under in the gush. It must not be taken for the heart that beats when life is low.
	 */
	private void soundThrobs(Scene scene) {
		for (double t = Math.PI / 2 / THROB + 2 * Math.PI / THROB; t < lasting; t += 2 * Math.PI / THROB) {
			later(scene, t - SWELLS, () -> {
				if (scene.own()) {
					Sounds.inside(Clip.THUD, 1, rnd(.50, .54));
					Sounds.inside(Clip.SQUISH, rnd(.30, .50), rnd(.50, .58));
				}
			});
			later(scene, t + rnd(.15, .45), () -> {
				if (scene.own()) {
					Sounds.inside(Clip.INK, rnd(.60, 1), rnd(.65, .80));
				}
			});
		}
	}

	/**
	 * A wet tear that spurts, blood sucked along with the first stream, and a deep gulp as it reaches the hand. A second mob
	 * adds to it, more are not heard.
	 */
	private void soundCut(Scene scene, Vec3 wound) {
		if (scene.t - cutAt > MOMENT) {
			cutAt = scene.t;
			met = 0;
		}
		met++;
		if (met == 1) {
			scene.sound(wound, Clip.MUD, .8, rnd(.85, 1));
			scene.sound(wound, Clip.SPLASH, .28, rnd(1.25, 1.4));
			later(scene, scene.t + SUCKED, () -> {
				Voice stream = scene.sound(mix(wound, scene.me().chest(), .5), Clip.SQUIRT, .6, rnd(1, 1.15)).glide(1.9, ARRIVES - SUCKED);
				scene.later(ARRIVES - SUCKED, stream::fade);
			});
			later(scene, scene.t + ARRIVES, () -> {
				scene.sound(scene.me().chest(), Clip.BOTTLE, 1, rnd(.62, .74));
				scene.sound(scene.me().chest(), Clip.SQUISH, .65, rnd(.60, .70));
			});
		} else if (met == 2) {
			scene.sound(wound, Clip.FROGSPAWN, .65, rnd(.85, 1));
			later(scene, scene.t + ARRIVES + 2 * BEHIND, () -> scene.sound(scene.me().chest(), Clip.SMALL_SQUISH, .65, rnd(.62, .72)));
		}
	}

	/**
	 * Once the last stream has arrived, what is left dries and cracks. Nothing may be there to keep the scene alive, so all of
	 * it begins now.
	 */
	private void soundRest(Scene scene) {
		Vec3 at = scene.me().chest();
		scene.sound(at, Clip.EGG_CRACK, 1, .62);
		scene.sound(at, Clip.RESIN, 1, .65);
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
