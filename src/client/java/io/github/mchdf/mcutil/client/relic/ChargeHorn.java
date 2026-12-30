package io.github.mchdf.mcutil.client.relic;

import static io.github.mchdf.mcutil.client.fx.Maths.TAU;
import static io.github.mchdf.mcutil.client.fx.Maths.add;
import static io.github.mchdf.mcutil.client.fx.Maths.chance;
import static io.github.mchdf.mcutil.client.fx.Maths.clamp;
import static io.github.mchdf.mcutil.client.fx.Maths.hash;
import static io.github.mchdf.mcutil.client.fx.Maths.lerp;
import static io.github.mchdf.mcutil.client.fx.Maths.rnd;

import io.github.mchdf.mcutil.client.fx.Body;
import io.github.mchdf.mcutil.client.fx.Burst;
import io.github.mchdf.mcutil.client.fx.Draw;
import io.github.mchdf.mcutil.client.fx.Effects;
import io.github.mchdf.mcutil.client.fx.Light;
import io.github.mchdf.mcutil.client.fx.Marked;
import io.github.mchdf.mcutil.client.fx.Maths;
import io.github.mchdf.mcutil.client.fx.Post;
import io.github.mchdf.mcutil.client.fx.Scene;
import io.github.mchdf.mcutil.client.fx.Style;
import io.github.mchdf.mcutil.client.gui.View;
import io.github.mchdf.mcutil.client.pixel.PixelFont;
import io.github.mchdf.mcutil.client.pixel.Pixels;
import io.github.mchdf.mcutil.client.sound.Clip;
import io.github.mchdf.mcutil.client.sound.Sounds;
import io.github.mchdf.mcutil.client.sound.Voice;
import io.github.mchdf.mcutil.net.Wire;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;

/**
 * 돌진 뿔: held to gather, let go to charge. The horns of a ram made of light close around the player, then carry them
 * through whatever stands in the way.
 *
 * <p>What it draws of {@link Wire.RelicFx}, by its {@code act}: from {@code aim} on the player gathers; {@code dash}
 * carries them along, {@code n} being the strength, how many blocks, the seconds, the place it begins at and x and z of
 * the direction; {@code hit} strikes {@code mobs}; {@code end} takes the gathering away. The blow at the end comes by
 * itself, so {@code land} says nothing new.
 */
final class ChargeHorn implements Marked {
	/** Held to gather, let go to charge. */
	static final Handling HANDLING = new Handling() {
		@Override
		public void press() {
			Say.what("charge_horn", "aim");
		}

		@Override
		public void release(double seconds) {
			Vec3 look = Minecraft.getInstance().player.getLookAngle();
			Say.what("charge_horn", "release", look.x, look.y, look.z, Math.min(1, seconds / GATHERING));
		}

		@Override
		public void cancel() {
			Say.what("charge_horn", "cancel");
		}
	};

	private static final Light GOLD = Light.of(0xFFB43C, 3);
	private static final Light FIRE = Light.of(0xFF6A24, 4);
	private static final Light WHITE = Light.rgb(6, 5.6, 5);
	private static final double GATHERING = 1.1;
	private static final double DASH = .42;
	private static final int TEXT = 0xFFFFD66B;
	private static final int SHADOW = 0xFF150B0F;

	// The sound is in D. The plugin's goat horn calls on G during the dash and holds a chord of D major from .6 s on, so the
	// gathering grows on A with its seventh, the dash is on G, and the landing on D.
	/** A roll that gets faster until the horns have closed, and what the harp plays on it. */
	private static final double[] ROLL = {.30, .54, .74, .89, 1.0};
	private static final int[] RISING = {57, 61, 64, 67, 69};
	/** When a hoof scrapes the ground; the last ones only if the key stays down for long. */
	private static final double[] PAWS = {0, .42, .80, 2.4, 4, 5.8};
	/** So many of them come while the horns are closing. */
	private static final int CLOSING = 3;
	/** At this pitch the charge hums on C sharp, which leads to D. */
	private static final double CHARGED = 1.5;
	/** The gallop, and the bass under it, which climbs to the D. */
	private static final double[] GALLOP = {0, .13, .23, .31, .37};
	private static final int[] STEPS = {43, 43, 45, 47, 49};
	private static final int[] CHORD = {59, 62, 67};
	/** One note for each mob struck. */
	private static final int[] BLOWS = {59, 62, 67, 71, 74};
	/** So many mobs at most are heard at a time. */
	private static final int VOICES = 3;
	/** The horns at the end: one short note after the other, then all of them together. */
	private static final int[] FANFARE = {62, 66, 69};
	private static final int[] LANDING = {57, 62, 69, 74};

	/** How far the horns have closed, 0 to 1. */
	private double gathered;
	private boolean dashing;
	private double length;
	private Vec3 ahead = Draw.NORTH;
	/** How much of the dash is over, 0 to 1. */
	private double dash;
	private boolean stopped;
	private List<Integer> struck = List.of();
	private boolean gatheringHeard;
	private boolean dashHeard;
	private int blowsHeard;
	/** Those of the dash, whose long notes must not reach into the landing. */
	private final List<Voice> horns = new ArrayList<>();

	static void hear(Wire.RelicFx message) {
		ChargeHorn horn = Effects.find(ChargeHorn.class, message.who());
		switch (message.act()) {
			case "aim" -> {
				if (horn == null || horn.dashing) {
					Effects.start(new ChargeHorn(), message.who());
				}
			}
			case "dash" -> {
				if (horn == null || horn.dashing) {
					horn = Effects.start(new ChargeHorn(), message.who());
				}
				List<Double> n = message.n();
				horn.charge(n.get(1), new Vec3(n.get(6), 0, n.get(7)));
			}
			case "hit" -> {
				if (horn != null) {
					horn.struck = message.mobs();
				}
			}
			case "end" -> {
				if (horn != null) {
					horn.stopped = true;
				}
			}
			default -> {
			}
		}
	}

	private void charge(double blocks, Vec3 direction) {
		length = blocks;
		ahead = direction;
		dashing = true;
	}

	@Override
	public boolean step(Scene scene, double dt) {
		Body me = scene.me();
		if (!struck.isEmpty()) {
			strike(scene);
		}
		if (stopped || scene.gone()) {
			stopped = true;
			scene.mute();
			return false;
		}
		if (!dashing) {
			gather(scene, me, dt);
			return true;
		}
		if (!dashHeard) {
			dashHeard = true;
			soundDash(scene);
		}
		if (dash == 0) {
			scene.shake(.5);
			scene.burst(me.feet().add(0, .42, 0), 40, Burst.of(GOLD, FIRE).speed(5).life(.6).up(1));
			scene.wave(me.floor(), 3, GOLD).life(.5);
		}
		dash += dt / DASH;
		scene.fov = lerp(scene.fov, 98, Math.min(1, dt * 16));
		scene.burst(me.feet().add(rnd(-1, 1), rnd(.1, 2), rnd(-1, 1)), Maths.count(300, dt), Burst.of(GOLD, FIRE).speed(2).life(.5).size(.06));
		if (dash < 1) {
			return true;
		}
		soundLanding(scene);
		scene.shake(1);
		scene.wave(add(me.floor(), ahead, 1.2), 5.5, FIRE).bend(.06).crack(3.6).life(.8);
		scene.burst(add(me.feet().add(0, .3, 0), ahead, 1.4), 70, Burst.of(GOLD, FIRE).speed(8).life(.8).up(2));
		return false;
	}

	private void gather(Scene scene, Body me, double dt) {
		if (!gatheringHeard) {
			gatheringHeard = true;
			soundGathering(scene);
		}
		if (gathered == 0) {
			scene.call("charge_horn", GOLD);
		}
		gathered = Math.min(1, gathered + dt / GATHERING);
		scene.fov = lerp(scene.fov, 62, Math.min(1, dt * 6));
		if (chance(60, dt)) {
			Vec3 from = add(me.eye(), me.look(), 2.2).add(rnd(-2, 2), rnd(-1.4, 1.2), rnd(-1, 1));
			scene.burst(from, 1, Burst.of(GOLD).speed(0).life(.7).size(.05).gravity(0).pull(26, () -> add(scene.me().eye(), scene.me().look(), 1.5)));
		}
	}

	private void strike(Scene scene) {
		int voices = 0;
		for (int id : struck) {
			Body mob = scene.body(id);
			if (mob != null) {
				if (voices < VOICES && blowsHeard < BLOWS.length) {
					soundBlow(scene, mob.chest(), voices++ * .05);
				}
				Vec3 away = mob.feet().subtract(scene.me().feet());
				double side = away.x * -ahead.z + away.z * ahead.x > 0 ? 1 : -1;
				Blows.strike(scene, mob, GOLD, Maths.unit(new Vec3(ahead.x - ahead.z * side * .7, 0, ahead.z + ahead.x * side * .7)));
				scene.wave(mob.chest(), 2, GOLD).life(.35).bend(.05).plane(Draw.EAST, Maths.UP);
				scene.shake(.9);
			}
		}
		struck = List.of();
	}

	// ---- what it sounds like ----

	/**
	 * The ram paws the ground and snorts, and a deep horn swells. All that grows ends in the moment the horns have closed;
	 * a small chime tells the player so. If the key stays down, the horn dies away and there is a scrape now and then.
	 */
	private void soundGathering(Scene scene) {
		double loud = scene.own() ? 1 : .5;
		double swell = Clip.BELL_SWELL.pitch(93);
		scene.sound(scene.me().chest(), Clip.HORN_DEEP, .36 * loud, Clip.HORN_DEEP.pitch(45));
		scene.sound(scene.me().chest(), Clip.HORN, .14 * loud, Clip.HORN.pitch(57));
		whileGathering(scene, .45, () -> scene.sound(scene.me().chest(), Clip.HORN, .16 * loud, Clip.HORN.pitch(64)));
		whileGathering(scene, .06, () -> scene.sound(scene.me().eye(), Clip.SNORT, .24 * loud, .8));
		whileGathering(scene, GATHERING - Clip.CHARGING / CHARGED, () -> scene.sound(scene.me().chest(), Clip.CHARGE, .24 * loud, CHARGED));
		whileGathering(scene, GATHERING - Clip.SWELLING / swell, () -> scene.sound(scene.me().chest(), Clip.BELL_SWELL, .5 * loud, swell));
		for (int i = 0; i < ROLL.length; i++) {
			int note = RISING[i];
			double grown = ROLL[i] * loud;
			whileGathering(scene, ROLL[i], () -> {
				scene.sound(scene.me().chest(), Clip.BASS, .42 * grown, Clip.BASS.pitch(45));
				scene.sound(scene.me().chest(), Clip.HARP, .38 * grown, Clip.HARP.pitch(note));
			});
		}
		for (int i = 0; i < PAWS.length; i++) {
			double hard = (i < CLOSING ? .28 + .05 * i : .16) * loud;
			double pitch = .8 + .05 * (i % CLOSING);
			whileGathering(scene, PAWS[i], () -> scene.sound(scene.me().floor(), Clip.HOOF, hard, pitch));
			whileGathering(scene, PAWS[i] + .06, () -> scene.sound(scene.me().floor(), Clip.SAND, hard * 1.2, pitch));
		}
		if (scene.own()) {
			whileGathering(scene, GATHERING, () -> {
				Sounds.inside(Clip.CHIME, .5, Clip.CHIME.pitch(88));
				Sounds.inside(Clip.GLOCKENSPIEL, .4, Clip.GLOCKENSPIEL.pitch(88));
			});
			whileGathering(scene, GATHERING + .07, () -> Sounds.inside(Clip.GLOCKENSPIEL, .5, Clip.GLOCKENSPIEL.pitch(93)));
		}
	}

	/** Whatever has grown breaks off. Horns pile up on the plugin's own, over a gallop that gets faster and a rush of air. */
	private void soundDash(Scene scene) {
		scene.mute();
		Vec3 halfway = add(scene.me().chest(), ahead, length / 2);
		scene.sound(halfway, Clip.RIPTIDE, .32, 1.335);
		scene.sound(halfway, Clip.FLAP, .34, 1.1);
		for (int i = 0; i < CHORD.length; i++) {
			int note = CHORD[i];
			whileDashing(scene, i * .04, () -> horns.add(scene.sound(halfway, Clip.HORN, .22, Clip.HORN.pitch(note))));
		}
		for (int i = 0; i < GALLOP.length; i++) {
			int note = STEPS[i];
			double u = i / (GALLOP.length - 1.0);
			whileDashing(scene, GALLOP[i], () -> {
				scene.sound(scene.me().floor(), Clip.HOOF, lerp(.24, .38, u), lerp(.9, 1.2, u));
				scene.sound(scene.me().floor(), Clip.BASS, lerp(.26, .34, u), Clip.BASS.pitch(note));
			});
		}
	}

	/** A heavy blow, and bone and metal on the next note of the chord. */
	private void soundBlow(Scene scene, Vec3 at, double after) {
		int note = BLOWS[blowsHeard++];
		whileDashing(scene, after, () -> {
			scene.sound(at, Clip.KNOCK, .52, .8);
			scene.sound(at, Clip.CRIT, .28, 1);
			scene.sound(at, Clip.VIBRAPHONE, .36, Clip.VIBRAPHONE.pitch(note));
			scene.sound(at, Clip.XYLOPHONE, .8, Clip.XYLOPHONE.pitch(note + 24));
		});
	}

	/**
	 * Hooves, a bell and a low D just before the plugin's mace, over it an open chord on the harp. Its third comes with
	 * the long note of the plugin's horn, and then the other horns answer.
	 */
	private void soundLanding(Scene scene) {
		horns.forEach(Voice::fade);
		Vec3 at = scene.me().chest();
		scene.sound(at, Clip.HOOF, .42, .6);
		scene.sound(at, Clip.SAND, .5, .7);
		scene.sound(at, Clip.BASS, .45, Clip.BASS.pitch(38));
		scene.sound(at, Clip.BASS, .28, Clip.BASS.pitch(50));
		scene.sound(at, Clip.BELL, .95, Clip.BELL.pitch(50.2));
		for (int i = 0; i < LANDING.length; i++) {
			int note = LANDING[i];
			scene.cue(i * .03, () -> scene.sound(at, Clip.HARP, .36, Clip.HARP.pitch(note)));
		}
		scene.cue(.19, () -> {
			scene.sound(at, Clip.HARP, .40, Clip.HARP.pitch(78));
			scene.sound(at, Clip.GLOCKENSPIEL, .42, Clip.GLOCKENSPIEL.pitch(90));
		});
		double together = Clip.CALLING / Clip.HORN.pitch(FANFARE[0]);
		for (int note : FANFARE) {
			double pitch = Clip.HORN.pitch(note);
			scene.cue(together - Clip.CALLING / pitch, () -> scene.sound(at, Clip.HORN, .22, pitch));
		}
	}

	/** At this second of the gathering, if it still goes on by then. */
	private void whileGathering(Scene scene, double second, Runnable what) {
		scene.cue(second - scene.t, () -> {
			if (!dashing && !stopped) {
				what.run();
			}
		});
	}

	/** So many seconds from now, unless the dash has been cut short by then. */
	private void whileDashing(Scene scene, double seconds, Runnable what) {
		scene.cue(seconds, () -> {
			if (!stopped) {
				what.run();
			}
		});
	}

	@Override
	public void draw(Scene scene, Draw d, Post post) {
		double k = dashing ? 1 : gathered;
		double on = dashing ? 1 - Math.pow(clamp(dash), 5) : 1;
		drawHorns(d, k, on);
		post.vignette(Light.rgb(.5, .16, .02), .35 * k * on);
		if (dashing) {
			drawRush(scene, d, on);
			post.speed(1.6 * on);
			post.chroma(.012 * on);
			post.rush();
		} else {
			drawPath(scene, d);
		}
	}

	private void drawHorns(Draw d, double k, double on) {
		double grown = clamp(k * 1.3);
		double strength = (dashing ? .75 : .45 * k) * on;
		for (int s = -1; s <= 1; s += 2) {
			for (int j = 0; j < 3; j++) {
				List<Vec3> points = new ArrayList<>(27);
				for (int i = 0; i <= 26; i++) {
					double u = i / 26.0;
					double h = -.5 + u * 5.2;
					double r = lerp(.52, .10, u) * (1 + j * .06);
					points.add(d.view(s * (.62 - Math.cos(h) * r * .85 + (1 - k) * .4), .10 + Math.sin(h) * r, -1.35 - u * .10 + j * .03));
				}
				d.over().ribbon(points, u -> u < grown ? .075 * (1 - u * .75) : 0, u -> (u < .2 ? FIRE : GOLD).fade(strength), Style.ENERGY, 4, 5, j * 3 + s);
			}
		}
		d.over().glow(d.view(0, .30, -1.4), .5 * k, GOLD.fade(.22 * k * on));
		d.lamp(d.view(0, 0, -1.6), 7, GOLD.times(.8 * k * on));
	}

	/** Arrows running along the way the dash will take, and a circle where it ends. */
	private void drawPath(Scene scene, Draw d) {
		Vec3 f = scene.me().ahead();
		Vec3 side = new Vec3(-f.z, 0, f.x);
		Vec3 ground = scene.me().feet().add(0, .04, 0);
		double far = reach();
		for (double at = 1.4; at < far; at += 1.05) {
			double u = clamp(1 - Math.abs(scene.t * 7 % far - at) / 1.8);
			Vec3 tip = add(ground, f, at);
			d.ribbon(List.of(add(add(tip, side, .85), f, -.5), tip, add(add(tip, side, -.85), f, -.5)), w -> .10, w -> GOLD.fade(.35 + u), Style.ENERGY, 3, 2, at, f);
		}
		d.flat(add(ground, f, far), 1.3, FIRE.fade(.8), Style.CIRCLE, 1, scene.t * 1.4, 2);
	}

	/** Lines of light flying past. */
	private static void drawRush(Scene scene, Draw d, double on) {
		Vec3 along = scene.me().look();
		for (int i = 0; i < 16; i++) {
			double h = i / 16.0 * TAU + hash(i) * .4;
			double r = 1.1 + hash(i + 9) * .8;
			double z = -((scene.t * 14 + hash(i + 3) * 6) % 6) - .8;
			d.over().streak(d.view(Math.cos(h) * r, Math.sin(h) * r * .8, z), along, 1.1, .02, (i % 3 == 0 ? WHITE : GOLD).fade(.7 * on));
		}
	}

	private double reach() {
		return dashing ? length : 6 + 4 * gathered;
	}

	@Override
	public void marks(Scene scene, View view, Pixels px) {
		if (!dashing) {
			String text = Math.round(reach()) + "블록";
			px.centered(PixelFont.NORMAL, text, view.width() / 2 + 1, view.height() / 2 + 27, SHADOW);
			px.centered(PixelFont.NORMAL, text, view.width() / 2, view.height() / 2 + 26, TEXT);
		}
	}
}
