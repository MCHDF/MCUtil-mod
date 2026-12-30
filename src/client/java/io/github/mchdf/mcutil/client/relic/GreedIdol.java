package io.github.mchdf.mcutil.client.relic;

import static io.github.mchdf.mcutil.client.fx.Maths.TAU;
import static io.github.mchdf.mcutil.client.fx.Maths.add;
import static io.github.mchdf.mcutil.client.fx.Maths.chance;
import static io.github.mchdf.mcutil.client.fx.Maths.clamp;
import static io.github.mchdf.mcutil.client.fx.Maths.count;
import static io.github.mchdf.mcutil.client.fx.Maths.ease;
import static io.github.mchdf.mcutil.client.fx.Maths.lerp;
import static io.github.mchdf.mcutil.client.fx.Maths.mix;
import static io.github.mchdf.mcutil.client.fx.Maths.out3;
import static io.github.mchdf.mcutil.client.fx.Maths.ramp;
import static io.github.mchdf.mcutil.client.fx.Maths.rnd;

import io.github.mchdf.mcutil.client.fx.Burst;
import io.github.mchdf.mcutil.client.fx.Draw;
import io.github.mchdf.mcutil.client.fx.Effects;
import io.github.mchdf.mcutil.client.fx.Light;
import io.github.mchdf.mcutil.client.fx.Post;
import io.github.mchdf.mcutil.client.fx.Scene;
import io.github.mchdf.mcutil.client.fx.Shape;
import io.github.mchdf.mcutil.client.fx.Style;
import io.github.mchdf.mcutil.client.sound.Clip;
import io.github.mchdf.mcutil.client.sound.Sounds;
import io.github.mchdf.mcutil.client.sound.Voice;
import io.github.mchdf.mcutil.net.Wire;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4d;
import org.joml.Vector3d;
import org.jspecify.annotations.Nullable;

/**
 * 탐욕의 우상: the idol rises, eats the silver and pours gold light over the player.
 *
 * <p>{@code use} says where it rises and after how many seconds it answers; {@code heal} that it has.
 */
final class GreedIdol extends Fading {
	private static final Light SUN = Light.of(0xFFAE2E, 2.6);
	private static final Light JADE = Light.of(0x2EFFA8, 3);
	private static final Light LAMP = Light.rgb(2.6, 1.9, 1.1);
	private static final Light FLASH = Light.rgb(1.1, .62, .14);
	private static final Light COIN_LIGHT = Light.rgb(1.8, 1.7, 1.4);
	private static final String GOLD = "minecraft:textures/block/gold_block.png";
	/** The two sides of a coin as wide as a block. */
	private static final Shape COIN = new Shape(List.of(
			new Shape.Face(0, 0, 0, 1, 0, 0, 0, 1, 0, 0, 0, -1, 2, 2, 12, 12),
			new Shape.Face(1, 0, .2, -1, 0, 0, 0, 1, 0, 0, 0, 1, 2, 2, 12, 12)));
	private static final int COINS = 34;
	private static final double GOING = 4.1;
	private static final double GONE = 5;

	/** When the stone has risen and stands, and when it opens its mouth. */
	private static final double STANDS = .64;
	private static final double OPENS = .86;
	/** So long before it answers it closes its teeth on what it has been given. */
	private static final double BITES = .42;

	private final Vec3 at;
	private final double answer;
	private final List<Coin> coins = new ArrayList<>();
	private int thrown;
	/** From when on another piece may be heard, of those that leave the hand and of those that fall into its mouth. */
	private double throwing;
	private double pouring;
	/** Its greedy sniffing, and the breath of the player it has healed. */
	private @Nullable Voice greed;
	private @Nullable Voice relief;
	/** Which way the player looked at it when it rose. */
	private double yaw;
	private boolean healed;
	private boolean shone;

	/** A piece of silver on its way into the idol's mouth. */
	private static final class Coin {
		private final double aside = rnd(-1.6, 1.6);
		private final double up = rnd(.4, 2);
		private final double spin = rnd(5, 11);
		/** From 0 to 1, when it is eaten. */
		private double way;
	}

	private GreedIdol(List<Double> n) {
		at = new Vec3(n.get(0), n.get(1), n.get(2));
		answer = n.get(4);
	}

	static void hear(Wire.RelicFx message) {
		switch (message.act()) {
			case "use" -> Effects.start(new GreedIdol(message.n()), message.who());
			case "heal" -> {
				GreedIdol idol = Effects.find(GreedIdol.class, message.who());
				if (idol != null) {
					idol.healed = true;
				}
			}
			case "end" -> cut(GreedIdol.class, message.who());
			default -> {
			}
		}
	}

	@Override
	void cut() {
		super.cut();
		if (relief != null) {
			relief.fade();
		}
	}

	@Override
	void begin(Scene scene) {
		Vec3 way = at.subtract(scene.me().feet());
		yaw = way.horizontalDistance() < .5 ? scene.me().yaw() : Math.atan2(way.x, -way.z);
		scene.call("greed_idol", SUN);
		scene.shake(.5);
		scene.wave(at.add(0, .05, 0), 4, SUN).bend(.04).crack(2.4);
		scene.burst(at, 50, Burst.of(SUN).speed(5).up(3));
		soundRise(scene);
	}

	@Override
	boolean go(Scene scene, double dt) {
		double t = scene.t;
		while (thrown < Math.min(COINS, (int) ((t - .8) * 30))) {
			thrown++;
			coins.add(new Coin());
			soundThrown(scene);
		}
		for (Coin coin : coins) {
			coin.way += dt / .75;
			if (coin.way >= 1) {
				scene.burst(at.add(0, 1.55, 0), 3, Burst.of(SUN).speed(2.4).life(.4).size(.05));
				if (!shone) {
					soundEaten(scene);
				}
			}
		}
		coins.removeIf(coin -> coin.way >= 1);
		if (healed && !shone) {
			shone = true;
			scene.shake(.8);
			scene.wave(scene.me().floor(), 6, SUN).bend(.06);
			soundHeal(scene);
		}
		if (t > answer - .1 && t < answer + 1.7) {
			for (int i = count(180, dt); i > 0; i--) {
				double h = rnd(0, TAU);
				double r = rnd(.6, 3);
				scene.burst(scene.me().feet().add(Math.cos(h) * r, rnd(0, .4), Math.sin(h) * r), 1,
						Burst.of(chance(1, .3) ? JADE : SUN).speed(0).up(rnd(2, 4.5)).life(1).size(.06).drag(.6).gravity(-1));
			}
		}
		return t < GONE;
	}

	// ---- what it sounds like ----

	/**
	 * The floor cracks and a heavy block scrapes its way up out of the ground until it sets down. Its mouth opens, and it
	 * sniffs at the silver greedily until it bites. What it falls to pieces with in the end begins here too.
	 */
	private void soundRise(Scene scene) {
		Sounds.instead(SoundEvents.RESPAWN_ANCHOR_AMBIENT);
		Vec3 idol = idol();
		scene.sound(at, Clip.BASALT, 1, .6);
		scene.sound(at, Clip.CRACK, .7, .6);
		scene.sound(at, Clip.CUT, 1, .5);
		Voice rising = scene.sound(at, Clip.EMERGE, 1, 1.4);
		scene.later(STANDS - scene.t, rising::fade);
		later(scene, STANDS, () -> {
			scene.sound(at, Clip.RAVAGER_STEP, 1, .5);
			scene.sound(at, Clip.SMASH, .5, .7);
			scene.sound(at, Clip.ROCK_PLACE, 1, .5);
		});
		later(scene, STANDS + .07, () -> scene.sound(at, Clip.GRAVEL, .8, .7));
		later(scene, OPENS, () -> scene.sound(idol, Clip.GATE, .6, .75));
		later(scene, OPENS + .14, () -> greed = scene.sound(idol, Clip.SNIFF, .8, .8));
		scene.later(answer - BITES - scene.t, () -> {
			if (greed != null) {
				greed.fade();
			}
		});
		later(scene, answer - BITES, () -> scene.sound(idol, Clip.RAVAGER_BITE, .75, .75));
		soundCrumbling(scene, idol);
	}

	/** A first crack, pebbles, then the whole of it comes down and the last stones roll away. */
	private void soundCrumbling(Scene scene, Vec3 idol) {
		later(scene, GOING, () -> scene.sound(idol, Clip.BASALT, 1, .65));
		later(scene, GOING + rnd(.10, .16), () -> scene.sound(at, Clip.GRAVEL, .6, .6));
		later(scene, GOING + rnd(.24, .30), () -> scene.sound(idol, Clip.POT, 1, .6));
		later(scene, GOING + .42, () -> {
			scene.sound(idol, Clip.SHARDS, 1, .6);
			scene.sound(at, Clip.RAVAGER_STEP, .8, .5);
		});
		later(scene, GOING + rnd(.52, .58), () -> scene.sound(at, Clip.GRAVEL, .8, .55));
		later(scene, GOING + rnd(.68, .74), () -> scene.sound(at, Clip.DRIPSTONE, .8, .65));
		later(scene, GOING + rnd(.82, .87), () -> scene.sound(at, Clip.ROCK, 1, .7));
	}

	/** A handful of silver leaves the hand; only every few pieces are heard. */
	private void soundThrown(Scene scene) {
		if (scene.t >= throwing) {
			throwing = scene.t + rnd(.09, .17);
			soundMetal(scene, scene.me().chest(), .7);
		}
	}

	/** It pours into the idol's mouth as onto a heap, for as long as pieces arrive. */
	private void soundEaten(Scene scene) {
		if (scene.t >= pouring) {
			pouring = scene.t + rnd(.04, .10);
			soundMetal(scene, idol(), 1);
		}
	}

	/** Coins rustle, and every other time something harder clinks among them: a ring, a cup or a chain. */
	private static void soundMetal(Scene scene, Vec3 from, double loud) {
		scene.sound(from, Clip.COINS, loud, rnd(.80, 1.05));
		double pitch = rnd(.80, 1.05);
		switch ((int) rnd(0, 6)) {
			case 0 -> scene.sound(from, Clip.LINK, .65 * loud, pitch);
			case 1 -> scene.sound(from, Clip.LANTERN, .60 * loud, pitch);
			case 2 -> scene.sound(from, Clip.CHAIN, .35 * loud, pitch);
			default -> {
			}
		}
	}

	/**
	 * The stone mouth falls shut and all the gold goes down in one gulp, with a rumble in its belly. A warm gust reaches the
	 * player with the last coins, and they breathe out deeply, which only they hear.
	 */
	private void soundHeal(Scene scene) {
		Sounds.instead(SoundEvents.AMETHYST_BLOCK_CHIME);
		Vec3 idol = idol();
		Vec3 me = scene.me().chest();
		scene.sound(idol, Clip.GATE_CLOSE, 1, .5);
		scene.sound(idol, Clip.SHULKER_CLOSE, 1, .5);
		scene.sound(idol, Clip.EXPLOSION, .25, .6);
		scene.sound(me, Clip.GUST, .9, .6);
		later(scene, scene.t + rnd(.08, .13), () -> scene.sound(me, Clip.COINS, 1, rnd(.75, .90)));
		later(scene, scene.t + rnd(.20, .25), () -> scene.sound(me, Clip.COINS, .8, rnd(.75, .90)));
		later(scene, scene.t + rnd(.40, .46), () -> scene.sound(me, Clip.COINS, .6, rnd(.75, .90)));
		later(scene, scene.t + .3, () -> {
			if (scene.own()) {
				relief = Sounds.inside(Clip.BREATH, 1, .6);
			}
		});
	}

	/** Its face. */
	private Vec3 idol() {
		return at.add(0, 1.5, 0);
	}

	/** At this second, if it has not been cut short by then. */
	private void later(Scene scene, double second, Runnable what) {
		scene.cue(second - scene.t, () -> {
			if (there == 1) {
				what.run();
			}
		});
	}

	@Override
	public void draw(Scene scene, Draw d, Post post) {
		double t = scene.t;
		double up = out3(t / .9);
		double go = Math.max(ramp(t, GOING, GONE), 1 - there);
		double k = up * (1 - go);
		double beat = ramp(t, answer - .4, answer) * (1 - ramp(t, answer + .7, answer + 1.7)) * there;
		double big = 3.3 * (1 + beat * .10);
		Matrix4d idol = new Matrix4d().translation(at.x, at.y - 2.6 + up * 4.4 + Math.sin(t * 2) * .06, at.z)
				.rotateY(-yaw + Math.sin(t * 1.3) * .10).scale(big, big, big * 2.6);
		d.sprite("mcutil:textures/relic/greed_idol.png", idol, .62 + beat * .7, SUN.times(.8).fade(beat * .12), go);
		d.flat(at.add(0, .03, 0), 2.9, SUN.fade(.9 * k), Style.CIRCLE, clamp(t * 1.5), t * .5, 2);
		for (int i = 0; i < 7; i++) {
			double h = i / 7.0 * TAU + t * .25;
			double x = Math.cos(h);
			double z = Math.sin(h);
			Vec3 foot = at.add(x * 1.4, 0, z * 1.4);
			d.ribbon(List.of(foot, foot.add(x * .8, 3.4, z * .8), foot.add(x * 1.7, 7, z * 1.7)), .55, SUN.fade((.22 + beat * .5) * k), Style.MIST, 0, 0, i);
		}
		d.lamp(at.add(0, 3.4, 0), 10, LAMP.times((.30 + beat * .8) * k));
		if (beat > 0) {
			drawEyes(d, idol, beat);
		}
		for (Coin coin : coins) {
			drawCoin(d, coin, t);
		}
		if (t > answer - .05) {
			post.flash(FLASH, .45 * (1 - ramp(t, answer, answer + .6)) * there);
		}
	}

	/** Light out of its eyes, down to the player's hands. */
	private static void drawEyes(Draw d, Matrix4d idol, double beat) {
		for (int s = -1; s <= 1; s += 2) {
			Vector3d p = idol.transformPosition(new Vector3d(s * .105, .035, .06));
			Vec3 eye = new Vec3(p.x, p.y, p.z);
			d.over().glow(eye, .9 * beat, JADE.fade(.9));
			d.over().ribbon(List.of(eye, mix(eye, d.view(0, -.4, -.6), .5), d.view(s * .1, -.5, -.5)), .06, JADE.fade(.8 * beat), Style.ENERGY, 8, 9, s);
		}
	}

	private void drawCoin(Draw d, Coin coin, double t) {
		Vec3 from = d.view(.42, -.42, -.9);
		Vec3 mouth = at.add(-Math.sin(yaw) * .3, 1.35, Math.cos(yaw) * .3);
		Vec3 middle = add(add(from, mouth, 1).scale(.5), d.right(), coin.aside).add(0, coin.up, 0);
		double u = ease(coin.way);
		double q = 1 - u;
		Vec3 p = add(add(from.scale(q * q), middle, 2 * q * u), mouth, u * u);
		double s = lerp(.05, .17, clamp(u * 2.5));
		d.solid(GOLD, COIN, new Matrix4d().translation(p.x, p.y, p.z).rotateY(coin.way * coin.spin + t * 6).rotateX(coin.way * coin.spin)
				.scale(s).translate(-.5, -.5, -.1), COIN_LIGHT, Light.NONE, 1 - there);
		d.glow(p, s * 1.3, SUN.fade(.16 * there), 0);
	}
}
