package io.github.mchdf.mcutil.client.relic;

import static io.github.mchdf.mcutil.client.fx.Maths.TAU;
import static io.github.mchdf.mcutil.client.fx.Maths.count;
import static io.github.mchdf.mcutil.client.fx.Maths.hash;
import static io.github.mchdf.mcutil.client.fx.Maths.lerp;
import static io.github.mchdf.mcutil.client.fx.Maths.out3;
import static io.github.mchdf.mcutil.client.fx.Maths.ramp;
import static io.github.mchdf.mcutil.client.fx.Maths.rnd;

import io.github.mchdf.mcutil.client.fx.Body;
import io.github.mchdf.mcutil.client.fx.Burst;
import io.github.mchdf.mcutil.client.fx.Draw;
import io.github.mchdf.mcutil.client.fx.Effects;
import io.github.mchdf.mcutil.client.fx.Ground;
import io.github.mchdf.mcutil.client.fx.Light;
import io.github.mchdf.mcutil.client.fx.Maths;
import io.github.mchdf.mcutil.client.fx.Post;
import io.github.mchdf.mcutil.client.fx.Scene;
import io.github.mchdf.mcutil.client.fx.Style;
import io.github.mchdf.mcutil.client.sound.Clip;
import io.github.mchdf.mcutil.net.Wire;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import net.minecraft.world.phys.Vec3;

/**
 * 돌풍 막대: a wall of wind races outwards and throws everything into the air.
 *
 * <p>{@code use} says from where, how far and how long it runs; {@code hit} whom it has just reached.
 */
final class GustRod extends Fading {
	private static final Light MINT = Light.of(0x6FF5DA, 2.2);
	private static final Light WHITE = Light.rgb(6, 5.6, 5);
	/**
	 * How far the wall runs in the design, which the sizes below are taken from. A shorter one is all of it made smaller
	 * round the player's eyes, so that it looks the same to them.
	 */
	private static final double DESIGNED = 7;
	private static final double EYES = 1.62;
	private static final double GONE = 1.25;

	/** The wall rolls past again and again as it turns, slower and slower: parts of the time it runs. */
	private static final double[] ROLLS = {.10, .27, .47, .70, .96};
	/** At this pitch the air is drawn back in. */
	private static final double BACK = 1.3;
	/** Mobs thrown in the same moment are heard one after the other, but only those that need not wait longer than this. */
	private static final double WAITING = .15;
	/** Mobs that come down more quickly after each other than this are not heard one by one. */
	private static final double APART = .06;

	private final Vec3 from;
	private final double scale;
	private final double running;
	private final List<Integer> met = new ArrayList<>();
	private final Map<Integer, Thrown> thrown = new HashMap<>();
	/** When the last one was heard flying off, and when the last one coming down. */
	private double flungAt = -1;
	private double downAt = -1;

	/** Somebody turning over in the air until they are down again. */
	private static final class Thrown {
		/** Whoever does not get this high within these seconds was only nudged and stays upright. */
		private static final double HIGH = .3;
		private static final double RISING = .3;
		/** Those that can fly never come down. */
		private static final double LONGEST = 1.2;

		private final double spin = rnd(5, 9);
		private double age;
		private double tilt;
		private double turn;
		/** Whether they have come down again after they were in the air. */
		private boolean down;

		boolean step(Scene scene, int id, double dt) {
			Body mob = scene.body(id);
			age += dt;
			if (mob == null || age > LONGEST) {
				return false;
			}
			double height = mob.feet().y - Ground.below(mob.feet());
			if (tilt == 0 && height < HIGH) {
				return age < RISING;
			}
			if (height < .05) {
				down = true;
				return false;
			}
			tilt += spin * dt * .4;
			turn += spin * dt;
			scene.tumble(id, turn, tilt, 0);
			return true;
		}
	}

	private GustRod(List<Double> n) {
		from = new Vec3(n.get(0), n.get(1), n.get(2));
		scale = n.get(3) / DESIGNED;
		running = n.get(4);
	}

	static void hear(Wire.RelicFx message) {
		switch (message.act()) {
			case "use" -> Effects.start(new GustRod(message.n()), message.who());
			case "hit" -> {
				GustRod gust = Effects.find(GustRod.class, message.who());
				if (gust != null) {
					gust.met.addAll(message.mobs());
				}
			}
			case "end" -> cut(GustRod.class, message.who());
			default -> {
			}
		}
	}

	@Override
	void begin(Scene scene) {
		scene.call("gust_rod", MINT);
		scene.shake(.7);
		scene.wave(from.add(0, .06, 0), 6.6 * scale, MINT).bend(.07).life(.8);
		scene.fov = 84;
		soundGust(scene);
	}

	/**
	 * The plugin itself lets the burst be heard. This is the wall that rolls away from it, lower and lower, round and round the
	 * player, whose clothes flap, with the grit and the leaves it sweeps along. Behind it the air is drawn back in; as the wall stops, so
	 * does all wind, and what was in the air trickles down.
	 */
	private void soundGust(Scene scene) {
		Vec3 middle = from.add(0, EYES, 0);
		double began = rnd(0, TAU);
		later(scene, .05, () -> scene.sound(middle, Clip.SMASH_AIR, .7, .75).glide(.5, .6));
		for (int i = 0; i < ROLLS.length; i++) {
			double u = i / (ROLLS.length - 1.0);
			double second = ROLLS[i] * running;
			double heavy = lerp(1, .55, u) * rnd(.95, 1.05);
			double light = lerp(1.4, .75, u);
			later(scene, second, () -> {
				scene.sound(wall(second, began), Clip.FLAP, lerp(.65, .3, u), heavy).glide(Math.max(.5, heavy * .75), .5);
				scene.sound(wall(second, began), Clip.BREEZE, 1, light).glide(light * .7, .6);
			});
		}
		double gap = .06;
		for (double second = .12; second < running; second += gap * rnd(.75, 1.25), gap *= 1.22) {
			double loud = lerp(1, .4, second / running);
			later(scene, second, () -> scene.sound(scene.me().chest(), Clip.CLOTH_EQUIP, loud, rnd(1.1, 1.3)));
		}
		boolean grit = true;
		for (double second = .09; second < running; second += rnd(.12, .22), grit = !grit) {
			Vec3 at = wall(second, rnd(0, TAU));
			Clip clip = grit ? Clip.SAND : Clip.LEAF_LITTER;
			double loud = grit ? lerp(1, .5, second / running) : 1;
			later(scene, second, () -> scene.sound(at, clip, loud, rnd(1.2, 1.4)));
		}
		later(scene, running - Clip.INHALING / BACK, () -> scene.sound(middle, Clip.INHALE, .9, BACK));
		later(scene, running + .04, () -> scene.sound(wall(running, began), Clip.SAND, .5, .8));
		later(scene, running + .11, () -> scene.sound(wall(running, began + 2), Clip.LEAVES, 1, .8));
		later(scene, running + .20, () -> scene.sound(wall(running, began + 4), Clip.LEAF_LITTER, .8, .75));
	}

	/** Somebody whooshes past, or two or three of them if they are thrown in the same moment. */
	private void soundThrown(Scene scene, Vec3 at) {
		double second = Math.max(scene.t, flungAt + rnd(.05, .09));
		if (second - scene.t > WAITING) {
			return;
		}
		flungAt = second;
		later(scene, second, () -> scene.sound(at, Clip.SWEEP, .5, rnd(.55, .65)));
	}

	/** Somebody drops to the ground, dull and heavy. */
	private void soundDown(Scene scene, Vec3 at) {
		if (scene.t - downAt < APART) {
			return;
		}
		downAt = scene.t;
		scene.sound(at, Clip.FALL, .7, rnd(.55, .65));
		scene.sound(at, Clip.KNOCK, .35, rnd(.5, .55));
	}

	/** At this second of the gust, if it has not been cut short by then. */
	private void later(Scene scene, double second, Runnable what) {
		scene.cue(second - scene.t, () -> {
			if (there == 1) {
				what.run();
			}
		});
	}

	/** A place on the wall as it is at this second, turning with it, {@code side} being where it began. */
	private Vec3 wall(double t, double side) {
		double h = side + t * 7;
		return from.add(Math.cos(h) * reach(t), EYES, Math.sin(h) * reach(t));
	}

	@Override
	boolean go(Scene scene, double dt) {
		scene.fov = lerp(scene.fov, 70, Math.min(1, dt * 4));
		if (scene.t < running) {
			double r = reach(scene.t);
			for (int i = count(360, dt); i > 0; i--) {
				double h = rnd(0, TAU);
				double x = Math.cos(h);
				double z = Math.sin(h);
				scene.burst(from.add(x * r, height(rnd(.1, 2.6)), z * r), 1,
						Burst.of(MINT).speed(0).drift(new Vec3(-z * 9 + x * 3, rnd(.5, 3), x * 9 + z * 3).scale(scale)).life(.6).size(.05).drag(1.6).gravity(-1));
			}
		}
		for (int id : met) {
			Body mob = scene.body(id);
			if (mob != null) {
				soundThrown(scene, mob.chest());
				Blows.strike(scene, mob, MINT, Maths.unit(mob.feet().subtract(from).multiply(1, 0, 1)));
				thrown.put(id, new Thrown());
			}
		}
		met.clear();
		stepThrown(scene, dt);
		return scene.t < GONE || !thrown.isEmpty();
	}

	private void stepThrown(Scene scene, double dt) {
		for (Iterator<Map.Entry<Integer, Thrown>> all = thrown.entrySet().iterator(); all.hasNext();) {
			Map.Entry<Integer, Thrown> one = all.next();
			if (!one.getValue().step(scene, one.getKey(), dt)) {
				all.remove();
				Body mob = scene.body(one.getKey());
				if (one.getValue().down && mob != null) {
					soundDown(scene, mob.floor());
				}
			}
		}
	}

	private double height(double y) {
		return EYES + (y - EYES) * scale;
	}

	/** How far the wall has come. */
	private double reach(double t) {
		return DESIGNED * scale * out3(t / running);
	}

	@Override
	public void draw(Scene scene, Draw d, Post post) {
		double t = scene.t;
		if (t > GONE) {
			return;
		}
		double k = (1 - ramp(t, .45, GONE)) * there;
		for (int j = 0; j < 3; j++) {
			double r = Math.max(.4 * scale, reach(t - j * .10));
			List<Vec3> points = new ArrayList<>(49);
			for (int i = 0; i <= 48; i++) {
				double h = i / 48.0 * TAU + t * (6 + j * 2);
				points.add(from.add(Math.cos(h) * r, height(.9 + j * .5), Math.sin(h) * r));
			}
			double wide = (1.5 - j * .35) * scale;
			Light c = MINT.fade(.55 * k * ramp(t, .05, .45));
			d.ribbon(points, u -> wide, u -> c, Style.MIST, 0, 0, j, Maths.UP);
		}
		for (int i = 0; i < 9; i++) {
			double far = (6.6 * out3(t / .9) + .5) * scale;
			List<Vec3> points = new ArrayList<>(23);
			for (int j = 0; j <= 22; j++) {
				double u = j / 22.0;
				double h = i / 9.0 * TAU - u * 2.1 + t * 5;
				double r = far * (1 - u * .35);
				points.add(from.add(Math.cos(h) * r, height(.2 + u * (1.4 + hash(i) * 2.2) + hash(i + 5)), Math.sin(h) * r));
			}
			Light c = (i % 3 == 0 ? WHITE : MINT).fade(.8 * k);
			d.ribbon(points, u -> (.10 * Math.sin(u * Math.PI) + .01) * scale, u -> c, Style.ENERGY, 5, 5, i);
		}
		d.lamp(from.add(0, 1.2, 0), 11 * scale, MINT.times(.45 * k));
		double start = 1 - ramp(t, 0, .5);
		post.speed(.7 * start);
		post.chroma(.01 * start);
		post.tint(.75, 1.12, 1.08, .5 * k);
	}
}
