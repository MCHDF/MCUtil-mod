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
import io.github.mchdf.mcutil.net.Wire;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4d;
import org.joml.Vector3d;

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

	// The sound is in C sharp, minor while it eats and major when it answers; the plugin's hum lies on the G sharp below.
	/** Whose fall into its mouth is heard, counted from 1: they follow each other faster towards the end. */
	private static final int[] HEARD = {1, 5, 9, 13, 17, 20, 23, 26, 29, 31, 33};
	/** The scale that climbs with them, up to just below C sharp. */
	private static final int[] SCALE = {56, 57, 59, 61, 63, 64, 66, 68, 69, 71, 72};
	/** The idol's own voice under these steps of the scale, 0 where it is silent. */
	private static final int[] VOICE = {37, 0, 0, 40, 0, 0, 42, 0, 44, 0, 0};
	/** From this step on drums roll towards the answer. */
	private static final int DRUMS = 5;
	/** What silver rings at: C sharp, E and G sharp. */
	private static final double[] CLINKS = {.66, .785, .99};
	/** So many coins leave the hand for one that is heard. */
	private static final int THROWN = 5;
	/** When it stands and speaks for the first time. */
	private static final double STANDS = .55;
	private static final int[] HORNS = {49, 56, 61, 65, 68};
	private static final int[] RUN = {61, 65, 68, 73, 77};
	private static final int[][] AMEN = {{66, 70, 73}, {68, 73, 77}};

	private final Vec3 at;
	private final double answer;
	private final List<Coin> coins = new ArrayList<>();
	private int thrown;
	private int eaten;
	/** How far the scale has climbed. */
	private int climbed;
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
			if (thrown % THROWN == 1) {
				soundThrown(scene);
			}
		}
		for (Coin coin : coins) {
			coin.way += dt / .75;
			if (coin.way >= 1) {
				scene.burst(at.add(0, 1.55, 0), 3, Burst.of(SUN).speed(2.4).life(.4).size(.05));
				eaten++;
				if (!shone && climbed < HEARD.length && eaten == HEARD[climbed]) {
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

	/** The ground cracks and stone grinds until it stands: a gong, and its voice. All that grows towards the answer starts here too. */
	private void soundRise(Scene scene) {
		Vec3 idol = idol();
		scene.sound(idol, Clip.SMASH, .35, 1);
		scene.sound(idol, Clip.GATE, .5, .63);
		scene.sound(idol, Clip.GRIND, .32, .736);
		scene.sound(idol, Clip.HORN_DEEP, .26, Clip.HORN_DEEP.pitch(37));
		later(scene, STANDS, () -> {
			scene.sound(idol, Clip.BELL, .95, Clip.BELL.pitch(49));
			scene.sound(idol, Clip.BELL, .8, Clip.BELL.pitch(44));
			speak(scene, 37, .7);
		});
		later(scene, STANDS + .23, () -> speak(scene, 40, .6));
		double breath = .6;
		later(scene, answer - Clip.INHALING / breath, () -> scene.sound(idol, Clip.INHALE, .5, breath));
		for (int note : new int[] {87, 90}) {
			double pitch = Clip.BELL_SWELL.pitch(note);
			later(scene, answer - Clip.SWELLING / pitch, () -> scene.sound(idol, Clip.BELL_SWELL, .45, pitch));
		}
		later(scene, GOING, () -> {
			scene.sound(idol, Clip.GRIND, .16, .55);
			scene.sound(idol, Clip.GATE, .4, .63);
		});
		later(scene, GONE - .3, () -> {
			scene.sound(idol, Clip.BELL, .8, Clip.BELL.pitch(44));
			speak(scene, 37, .6);
		});
	}

	private void soundThrown(Scene scene) {
		int count = thrown / THROWN;
		scene.sound(scene.me().chest(), Clip.COINS, .7, 1.3 + .1 * count);
		scene.sound(scene.me().chest(), Clip.LINK, .09, CLINKS[count % CLINKS.length]);
	}

	/** Another step up the scale, with more and more to it. */
	private void soundEaten(Scene scene) {
		int step = climbed++;
		int note = SCALE[step];
		Vec3 idol = idol();
		scene.sound(idol, Clip.HARP, .5 + .03 * step, Clip.HARP.pitch(note));
		scene.sound(idol, Clip.GLOCKENSPIEL, .20 + .03 * step, Clip.GLOCKENSPIEL.pitch(note + 24));
		scene.sound(idol, Clip.LINK, .12, CLINKS[step % CLINKS.length]);
		if (VOICE[step] > 0) {
			speak(scene, VOICE[step], .5);
		}
		if (step >= DRUMS) {
			scene.sound(idol, Clip.KICK, .12 + .04 * (step - DRUMS), 1.42);
		}
	}

	/**
	 * Gold pours over the player: C sharp major at last. The horns blow twice, once short on the blow and then long, the
	 * highest first and the deepest last; the harp runs up between, and says amen as the light fades.
	 */
	private void soundHeal(Scene scene) {
		Vec3 me = scene.me().chest();
		scene.sound(me, Clip.BASS, .7, Clip.BASS.pitch(37));
		scene.sound(me, Clip.BELL, .9, Clip.BELL.pitch(49));
		for (int i = 0; i < HORNS.length; i++) {
			scene.sound(me, Clip.HORN, .50 - .03 * i, Clip.HORN.pitch(HORNS[i]));
		}
		for (int i = 0; i < RUN.length; i++) {
			int note = RUN[i];
			later(scene, scene.t + .05 + i * .05, () -> pluck(scene, me, note, 1));
		}
		// This one rings on G sharp and C sharp, the other, a little lower than it was recorded, on E sharp.
		later(scene, scene.t + .3, () -> {
			scene.sound(me, Clip.CRYSTAL_GS, .8, 1);
			scene.sound(me, Clip.CRYSTAL_CS, .8, Clip.CRYSTAL_CS.pitch(84));
			scene.sound(me, Clip.SPELL, .5, Clip.SPELL.pitch(73));
		});
		for (int i = 0; i < AMEN.length; i++) {
			for (int j = 0; j < AMEN[i].length; j++) {
				int note = AMEN[i][j];
				later(scene, scene.t + .8 + i * .42 + j * .06, () -> pluck(scene, me, note, .8));
			}
		}
	}

	/** A string of the harp, and a bell two octaves above it. */
	private static void pluck(Scene scene, Vec3 from, int note, double loud) {
		scene.sound(from, Clip.HARP, .5 * loud, Clip.HARP.pitch(note));
		scene.sound(from, Clip.GLOCKENSPIEL, .4 * loud, Clip.GLOCKENSPIEL.pitch(note + 24));
	}

	private void speak(Scene scene, int note, double loud) {
		scene.sound(idol(), Clip.DIDGERIDOO, loud, Clip.DIDGERIDOO.pitch(note));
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
