package io.github.mchdf.mcutil.client.relic;

import static io.github.mchdf.mcutil.client.fx.Maths.TAU;
import static io.github.mchdf.mcutil.client.fx.Maths.add;
import static io.github.mchdf.mcutil.client.fx.Maths.clamp;
import static io.github.mchdf.mcutil.client.fx.Maths.hash;
import static io.github.mchdf.mcutil.client.fx.Maths.lerp;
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
import io.github.mchdf.mcutil.client.sound.Voice;
import io.github.mchdf.mcutil.net.Wire;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * 벼락 피뢰침: held to place the mark, let go and the sky comes down three times.
 *
 * <p>From {@code aim} on the mark follows the player's look. {@code fall} says where the plugin has settled it, when the
 * strikes come and how far they reach; {@code strike} that one is there, and whom it hits.
 */
final class LightningRod extends Fading {
	private static final Light BOLT = Light.of(0x6FA0FF, 5);
	private static final Light WHITE = Light.rgb(6, 5.6, 5);
	private static final Light FLASH = Light.rgb(.9, 1.2, 2.2);
	private static final double RANGE = 24;
	private static final double SKY = 7;
	/** How far before a wall they come down. */
	private static final double WALL = .5;
	/** The mark reaches this much farther than the strikes, as mobs are wider than the place they stand on. */
	private static final double MOB = .5;

	/** So long it takes until the static around the one who aims is as thick as it gets. */
	private static final double THICK = 2.5;
	/** The iron has always the same pitch. */
	private static final double IRON = .6;
	/** How long before a strike the spark is heard to leap up. */
	private static final double LEAP = .2;
	/** How long the iron ticks after the last strike, while nothing is to be seen any more. */
	private static final double COOLING = 2.4;
	/** Strikes are heard from no farther away than this, or the sparks of a distant one would be lost. */
	private static final double NEAR = 8;
	/** So many mobs at most are heard with a strike. */
	private static final int VOICES = 3;

	private @Nullable Vec3 mark;
	private double radius = 2;
	private boolean fallen;
	private final List<Strike> strikes = new ArrayList<>();
	private double flash;
	/** How much of the dim blue light is there. */
	private double dusk;
	/** When it thunders, crackles and hisses next while they aim. */
	private double thunder = .15;
	private double crackle = .3;
	private double hiss;
	private boolean charging;
	/** What grows until the next strike. */
	private final List<Voice> charge = new ArrayList<>();
	/** Until when the iron still ticks. */
	private double cooled;

	/** One of the strikes, still to come until the server says it is there. */
	private static final class Strike {
		private static final double SECONDS = .9;
		/** Without word from the server for so long it does not come. */
		private static final double LATE = 1;

		private final Vec3 at;
		private final double seed = rnd(0, 50);
		private final boolean first;
		/** Less than 0 before it strikes. */
		private double age;
		private double waited;
		private boolean due;
		private boolean struck;
		private List<Integer> mobs = List.of();

		private Strike(Vec3 mark, int number, double in) {
			at = mark.add(Math.cos(number * 2.1) * .7, 0, Math.sin(number * 2.1) * .7);
			first = number == 0;
			age = -in;
		}

		private void step(double dt) {
			if (struck || age + dt < 0) {
				age += dt;
			} else {
				age = -1e-3;
				waited += dt;
			}
		}

		private boolean over() {
			return age > SECONDS || waited > LATE;
		}

		/** How much is left of it: 1 until it strikes, then less and less. */
		private double left() {
			return 1 - clamp(age / SECONDS);
		}
	}

	static void hear(Wire.RelicFx message) {
		LightningRod rod = Effects.find(LightningRod.class, message.who());
		switch (message.act()) {
			case "aim" -> Effects.start(new LightningRod(), message.who());
			case "fall" -> {
				if (rod == null || rod.fallen) {
					rod = Effects.start(new LightningRod(), message.who());
				}
				rod.fall(message.n());
			}
			case "strike" -> {
				int number = message.n().getFirst().intValue();
				if (rod != null && number < rod.strikes.size()) {
					rod.strikes.get(number).due = true;
					rod.strikes.get(number).mobs = message.mobs();
				}
			}
			case "end" -> cut(LightningRod.class, message.who());
			default -> {
			}
		}
	}

	private void fall(List<Double> n) {
		fallen = true;
		mark = new Vec3(n.get(0), n.get(1), n.get(2));
		radius = n.get(6);
		for (int i = 0; i < n.get(5); i++) {
			strikes.add(new Strike(mark, i, n.get(3) + i * n.get(4)));
		}
	}

	@Override
	void begin(Scene scene) {
		if (!fallen) {
			scene.call("lightning_rod", BOLT);
		}
	}

	@Override
	boolean go(Scene scene, double dt) {
		if (!fallen) {
			// Between letting go and the plugin's answer the mark stays where it is.
			if (mark == null || !scene.own() || Minecraft.getInstance().options.keySwapOffhand.isDown()) {
				mark = ground(scene);
			}
			dusk = Math.min(1, dusk + dt * 4);
			soundAim(scene);
			return true;
		}
		if (!charging) {
			charging = true;
			soundFall(scene);
		}
		flash = Math.max(0, flash - dt * 6);
		boolean over = true;
		for (Strike strike : strikes) {
			strike.step(dt);
			if (strike.due) {
				strike.due = false;
				strike(scene, strike);
			}
			over &= strike.over();
		}
		dusk = Math.min(strikes.getLast().left(), dusk + dt * 4);
		return !over || scene.t < cooled;
	}

	/**
	 * Where the strikes would fall now, found as the plugin finds it: the feet of the mob or the ground they look at, or
	 * the ground before a wall. Null if nothing is within reach.
	 */
	private static @Nullable Vec3 ground(Scene scene) {
		Aim aim = Aim.of(scene.me(), RANGE);
		if (aim == null) {
			return null;
		}
		if (aim.mob() != -1) {
			return scene.body(aim.mob()).feet();
		}
		if (aim.normal().y > .5) {
			return aim.at();
		}
		Vec3 beside = add(aim.at(), aim.normal(), WALL);
		return new Vec3(beside.x, Ground.below(beside), beside.z);
	}

	private void strike(Scene scene, Strike strike) {
		strike.struck = true;
		strike.age = 0;
		soundStrike(scene, strike);
		flash = 1;
		scene.shake(1);
		scene.wave(strike.at.add(0, .05, 0), 4.4, BOLT).bend(.08).crack(3).life(.6);
		scene.burst(strike.at.add(0, .2, 0), 60, Burst.of(BOLT, WHITE).speed(8).up(3).life(.7));
		for (int id : strike.mobs) {
			Body mob = scene.body(id);
			if (mob != null) {
				Vec3 away = mob.feet().subtract(strike.at).multiply(1, 0, 1);
				Blows.strike(scene, mob, BOLT, away.length() > .1 ? Maths.unit(away) : null);
			}
		}
	}

	// ---- what it sounds like ----

	/** Only for the one who aims: static crackles and hisses around their head, ever thicker, and it thunders far away. */
	private void soundAim(Scene scene) {
		if (!scene.own()) {
			return;
		}
		double thick = clamp(scene.t / THICK);
		Vec3 me = scene.me().eye();
		if (scene.t >= thunder) {
			thunder = scene.t + rnd(5, 8);
			scene.sound(add(me, scene.me().ahead(), 12).add(0, 14, 0), Clip.THUNDER, .2, .6);
		}
		if (scene.t >= crackle) {
			crackle = scene.t + rnd(.6, 1.4) * lerp(.34, .14, thick);
			scene.sound(me.add(rnd(-1, 1), rnd(-1, 1), rnd(-1, 1)), Clip.IGNITE, lerp(.35, .8, thick) * rnd(.8, 1.2), rnd(1.5, 1.8));
		}
		if (scene.t >= hiss) {
			boolean first = hiss == 0;
			hiss = scene.t + rnd(.8, 1.3);
			Vec3 at = me.add(rnd(-1, 1), rnd(-1, 1), rnd(-1, 1));
			if (first || rnd(0, 1) < .5) {
				scene.sound(at, Clip.TWINKLE, first ? .2 : lerp(.07, .16, thick), rnd(1.4, 1.6));
			} else {
				scene.sound(at, Clip.FUSE, lerp(.15, .45, thick), rnd(1.4, 1.6));
			}
		}
	}

	/** The rod rams into the stone and draws sparks to itself until the first strike. Before the others one leaps up from it. */
	private void soundFall(Scene scene) {
		scene.mute();
		Vec3 at = near(scene, mark);
		scene.sound(at, Clip.IRON_HIT, .28, IRON);
		scene.sound(at, Clip.TRIDENT_GROUND, .6, .7);
		scene.sound(at, Clip.BASALT, .6, .6);
		charge.add(scene.sound(at, Clip.ROCKET, .5, 1).glide(2, -strikes.getFirst().age));
		charge.add(scene.sound(at, Clip.TWINKLE, .35, 1.8));
		for (Strike strike : strikes) {
			if (!strike.first) {
				later(scene, -strike.age - LEAP, () -> {
					if (!strike.struck) {
						charge.add(scene.sound(at, Clip.ROCKET, .35, 2));
					}
				});
			}
		}
	}

	/**
	 * The plugin lets the thunder be heard; this is the dry snap at its front, the bolt that crackles, and the rod that takes
	 * it. Then sparks jump over to the mobs and grit comes down. After the last one the ground sizzles and the iron cools.
	 */
	private void soundStrike(Scene scene, Strike strike) {
		charge.forEach(Voice::fade);
		charge.clear();
		Vec3 at = near(scene, strike.at);
		scene.sound(at, Clip.HORN_BREAK, .55, rnd(1.43, 1.57));
		scene.sound(at, Clip.FIZZ, .35, rnd(1.43, 1.57));
		scene.sound(near(scene, strike.at.add(0, SKY / 2, 0)), Clip.TWINKLE, .35, rnd(1.28, 1.42));
		scene.sound(at, Clip.IRON_HIT, .2, IRON);
		double wait = .04;
		for (int i = 0; i < Math.min(VOICES, strike.mobs.size()); i++) {
			Body mob = scene.body(strike.mobs.get(i));
			if (mob != null) {
				Vec3 to = near(scene, mob.chest());
				wait += rnd(.03, .08);
				later(scene, wait, () -> scene.sound(to, Clip.THORN_HURT, .35, rnd(1.38, 1.62)));
			}
		}
		for (int i = 0; i < 2; i++) {
			later(scene, rnd(.14, .36), () -> scene.sound(at, Clip.GRAVEL, rnd(.28, .42), rnd(.92, 1.08)));
		}
		if (strike == strikes.getLast()) {
			soundCooling(scene, at);
		}
	}

	/** The scorched ground sizzles, and the iron ticks, ever more seldom, until it crackles a last time. */
	private void soundCooling(Scene scene, Vec3 at) {
		cooled = scene.t + COOLING;
		later(scene, .3, () -> scene.sound(at, Clip.FIZZ, .2, .7));
		for (double t = .4; t < COOLING - .1; t += rnd(.5, 1.5) * lerp(.12, .40, t / COOLING)) {
			double loud = lerp(.8, .35, t / COOLING) * rnd(.8, 1.2);
			later(scene, t, () -> scene.sound(at, Clip.LINK, loud, rnd(1.2, 1.4)));
		}
		later(scene, COOLING - .1, () -> scene.sound(at, Clip.TWINKLE, .2, .8));
	}

	/** After so many seconds, if it has not been cut short by then. */
	private void later(Scene scene, double seconds, Runnable what) {
		scene.cue(seconds, () -> {
			if (there == 1) {
				what.run();
			}
		});
	}

	/** This place, or if it is too far away for a small sound, the one on the way there that is {@link #NEAR} enough. */
	private static Vec3 near(Scene scene, Vec3 at) {
		Vec3 me = scene.me().chest();
		return Maths.mix(me, at, Math.min(1, NEAR / Math.max(NEAR, me.distanceTo(at))));
	}

	@Override
	public void draw(Scene scene, Draw d, Post post) {
		double t = scene.t;
		if (!fallen && mark != null) {
			drawMark(d, mark, .8 * there, clamp(t * 3), t);
			d.lamp(mark.add(0, 1, 0), 5, BOLT.times(.18 * there));
		}
		for (Strike strike : strikes) {
			if (strike.over()) {
				continue;
			}
			if (strike.struck) {
				drawStrike(scene, d, strike);
			} else {
				drawComing(d, strike, t);
			}
		}
		if (flash > 0) {
			post.flash(FLASH, .34 * flash * flash * there);
			post.chroma(.014 * flash * there);
		}
		post.tint(.84, .92, 1.16, .55 * dusk * there);
	}

	/** A circle on the ground, {@code whole} saying how much of it is drawn, beams at its edge and one high beam in its middle. */
	private void drawMark(Draw d, Vec3 at, double k, double whole, double t) {
		d.flat(at.add(0, .04, 0), radius + MOB, BOLT.fade(.9 * k), Style.CIRCLE, whole, t * 1.2, 3);
		for (int i = 0; i < 5; i++) {
			double h = i / 5.0 * TAU + t;
			double r = radius + MOB - .2;
			drawBeam(d, at.add(Math.cos(h) * r, 0, Math.sin(h) * r), 2.4, .10, .5 * k, i);
		}
		drawBeam(d, at, SKY, .5, .30 * k, 7);
	}

	private static void drawBeam(Draw d, Vec3 foot, double high, double wide, double k, double seed) {
		d.ribbon(List.of(foot, foot.add(0, high / 2, 0), foot.add(0, high, 0)), wide, BOLT.fade(k), Style.MIST, 0, 0, seed);
	}

	/** The mark goes out, and just before the strike a spark leaps up from the ground to meet it. */
	private void drawComing(Draw d, Strike strike, double t) {
		if (strike.first || strike.age > -.4) {
			drawMark(d, strike.at, (1 + strike.age) * there, 1, t);
		}
		if (strike.age > -.28) {
			double high = SKY * (1 + strike.age / .28) - .4;
			d.streak(strike.at.add(0, Math.max(.6, high), 0), Maths.UP, 1.2, .10, WHITE.fade(there));
		}
	}

	private void drawStrike(Scene scene, Draw d, Strike strike) {
		Vec3 at = strike.at;
		double seed = strike.seed;
		double q = 1 - strike.age / .34;
		if (q > 0) {
			for (int j = 0; j < 2; j++) {
				Vec3 sky = at.add((hash(seed + j) - .5) * 2, SKY, (hash(seed + 4) - .5) * 2);
				d.bolt(sky, at, seed + Math.floor(strike.age * 26) * 3 + j * 11, .10 * q + .02, BOLT.fade(1.2 * q * there), 5, .11);
			}
			d.glow(at.add(0, .4, 0), 3.2 * q, BOLT.fade(.6 * q * there));
		}
		double hurt = 1 - strike.age * 3.2;
		if (hurt > .2) {
			for (int i = 0; i < strike.mobs.size(); i++) {
				Body mob = scene.body(strike.mobs.get(i));
				if (mob != null) {
					d.bolt(at, mob.chest(), seed + i + Math.floor(scene.t * 22), .03, BOLT.fade(hurt * there), 1, .2);
				}
			}
		}
		double left = strike.left();
		d.lamp(at.add(0, 1.6, 0), 14, BOLT.times(1.1 * left * left * there));
	}
}
