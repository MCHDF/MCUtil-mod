package io.github.mchdf.mcutil.client.relic;

import static io.github.mchdf.mcutil.client.fx.Maths.TAU;
import static io.github.mchdf.mcutil.client.fx.Maths.add;
import static io.github.mchdf.mcutil.client.fx.Maths.clamp;
import static io.github.mchdf.mcutil.client.fx.Maths.hash;
import static io.github.mchdf.mcutil.client.fx.Maths.out3;
import static io.github.mchdf.mcutil.client.fx.Maths.ramp;
import static io.github.mchdf.mcutil.client.fx.Maths.rnd;
import static io.github.mchdf.mcutil.client.fx.Maths.unit;

import io.github.mchdf.mcutil.client.fx.Body;
import io.github.mchdf.mcutil.client.fx.Burst;
import io.github.mchdf.mcutil.client.fx.Draw;
import io.github.mchdf.mcutil.client.fx.Effects;
import io.github.mchdf.mcutil.client.fx.Ground;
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
import io.github.mchdf.mcutil.net.Wire;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.phys.Vec3;

/**
 * 멈춘 시계: a clock face covers the floor, its hands stop, and so do the mobs. Blows on them hang in the air as cuts
 * until time goes on, and then all of them burst at once.
 *
 * <p>{@code use} says where, how far it reaches, how long the hands turn and how long the mobs then stand still;
 * {@code stop} who does, and for how long each; {@code cut} who was struck meanwhile; {@code go} whose cuts burst now.
 */
final class StoppedClock extends Fading implements Marked {
	private static final Light VIOLET = Light.of(0x9A6BFF, 3);
	private static final Light ICE = Light.of(0x9FE8FF, 3);
	private static final Light STILL = Light.rgb(.16, .20, .52);
	private static final Light SHATTER = Light.rgb(.7, .9, 1.5);
	private static final int TEXT = 0xFFCFE0FF;
	/** The reach the sizes below belong to. */
	private static final double DESIGNED = 8;
	/** How far ahead the second face stands upright, and how near it may come before a wall. */
	private static final double AHEAD = 7.4;
	private static final double NEAREST = 3;
	private static final double HIGH = 3.5;
	/** How long the ice takes to break when time goes on. */
	private static final double BREAKING = .5;
	/** The server has forgotten to say that time goes on. */
	private static final double LATE = 1;
	/** The minute hand turns this many radians times the square of the time, which runs up to the second here until it stops. */
	private static final double TURNING = 38;
	private static final double STOPPING = .55;

	/** The clock ticks once for every sixth of a turn of the minute hand. */
	private static final double SIXTH = TAU / 6;
	/** How long the clank rings that the hands stop with. */
	private static final double RINGS = .25;
	/** From when on anything is heard again once the hands have stopped, and how far apart the ticks are that follow. */
	private static final double SILENCE = .5;
	private static final double SLOW = .95;
	/** So long before time goes on the gears catch again, and with how many ticks. */
	private static final double CATCHING = .42;
	private static final int CAUGHT = 5;
	/** So many at most are heard at a time, of blows on stopped mobs and of mobs whose cuts burst. */
	private static final int BLOWS = 2;
	private static final int BURSTS = 3;
	/** The burst is at its loudest with so many cuts. */
	private static final double MANY = 12;

	private final Vec3 at;
	private final double scale;
	private final double wind;
	private final double lasting;
	private final Map<Integer, Double> still = new LinkedHashMap<>();
	private final List<Cut> cuts = new ArrayList<>();
	private Set<Integer> bursting = Set.of();
	/** Along the ground, to the upright face. */
	private Vec3 ahead = Draw.NORTH;
	private double far;
	/** How many of the cuts have been heard. */
	private int heard;
	private boolean halted;
	private boolean over;
	/** Seconds until all the ice has gone, once time goes on. */
	private double breaking;

	private record Cut(int mob, double angle, double height) {
	}

	private StoppedClock(List<Double> n) {
		at = new Vec3(n.get(0), n.get(1) + .035, n.get(2));
		scale = n.get(3) / DESIGNED;
		wind = n.get(4);
		lasting = wind + n.get(5);
	}

	static void hear(Wire.RelicFx message) {
		if (message.act().equals("use")) {
			Effects.start(new StoppedClock(message.n()), message.who());
			return;
		}
		StoppedClock clock = Effects.find(StoppedClock.class, message.who());
		if (clock == null) {
			return;
		}
		switch (message.act()) {
			case "stop" -> clock.stop(message.mobs(), message.n());
			case "cut" -> message.mobs().forEach(mob -> clock.cuts.add(new Cut(mob, rnd(-1, 1), rnd(-.4, .5))));
			case "go" -> clock.goOn(message.mobs());
			case "end" -> clock.cut();
			default -> {
			}
		}
	}

	private void stop(List<Integer> mobs, List<Double> seconds) {
		halted = true;
		for (int i = 0; i < mobs.size(); i++) {
			still.put(mobs.get(i), seconds.get(i));
		}
	}

	private void goOn(List<Integer> mobs) {
		bursting = mobs.stream().filter(mob -> cuts.stream().anyMatch(cut -> cut.mob == mob)).collect(Collectors.toSet());
		over = true;
	}

	/** Once time goes on it ends by itself, soon enough. */
	@Override
	void cut() {
		if (!over) {
			super.cut();
		}
	}

	@Override
	void begin(Scene scene) {
		scene.call("stopped_clock", VIOLET);
		scene.shake(.5);
		scene.wave(at, 8.4 * scale, VIOLET).bend(.08).life(.7);
		ahead = scene.me().ahead();
		far = Ground.free(at.add(0, HIGH, 0), ahead, AHEAD);
		soundWinding(scene);
	}

	@Override
	boolean go(Scene scene, double dt) {
		if (over) {
			if (breaking == 0) {
				goOn(scene);
			}
			breaking -= dt;
			return breaking > 0;
		}
		if (halted) {
			halted = false;
			scene.stopped = true;
			scene.shake(.5);
			soundStop(scene);
		}
		soundCuts(scene);
		if (scene.stopped && scene.struck()) {
			scene.swing(ICE, 1.15);
		}
		still.replaceAll((mob, left) -> left - dt);
		still.values().removeIf(left -> left <= 0);
		still.keySet().forEach(scene::hold);
		return scene.t < lasting + LATE;
	}

	private void goOn(Scene scene) {
		breaking = BREAKING;
		scene.stopped = false;
		scene.shake(1);
		scene.wave(at, 9 * scale, ICE).bend(.09);
		for (int id : bursting) {
			Body mob = scene.body(id);
			if (mob != null) {
				Blows.strike(scene, mob, ICE, scene.me().look());
				scene.wave(mob.chest(), 1.7, ICE.times(.5)).life(.45).plane(scene.me().side(), Maths.UP).thick(.06);
				scene.burst(mob.chest(), 40, Burst.of(ICE, VIOLET).speed(7).life(.7));
			}
		}
		soundGo(scene);
		cuts.clear();
		still.clear();
	}

	// ---- what it sounds like ----

	/** A heavy catch falls in, a lever is drawn, a spring is wound up, and the clock ticks as fast as its hands turn. */
	private void soundWinding(Scene scene) {
		Sounds.instead(SoundEvents.BELL_RESONATE);
		scene.sound(at, Clip.SPAWNER, .9, .6);
		scene.sound(at, Clip.IRON_DOOR_OPEN, .8, .6);
		scene.sound(at, Clip.CRANK, 1, clamp(.58 / wind, .5, 2));
		for (int i = 1; i * SIXTH < TURNING * STOPPING * STOPPING; i++) {
			double loud = .32 + .05 * i;
			scene.cue(Math.sqrt(i * SIXTH / TURNING) * wind / STOPPING, () -> {
				if (there == 1 && !scene.stopped && !over) {
					soundTick(scene, loud);
				}
			});
		}
	}

	private void soundTick(Scene scene, double loud) {
		scene.sound(at, Clip.WOOD_CLICK, loud, rnd(1.33, 1.43));
	}

	/**
	 * The works jam with one heavy clank and everything breaks off, the clank too. After a moment of nothing ice creeps over the mobs and
	 * cracks here and there, and the clock ticks on slowly, as if under snow. At last the ice strains and the gears catch.
	 */
	private void soundStop(Scene scene) {
		scene.hush();
		scene.sound(at, Clip.IRON_HIT, .6, .55);
		scene.sound(at, Clip.RAVAGER_STEP, .75, .5);
		scene.later(RINGS, () -> {
			if (!over) {
				scene.mute();
			}
		});
		whileStill(scene, scene.t + SILENCE, () -> scene.sound(at, Clip.FREEZE, .5, .6));
		whileStill(scene, scene.t + rnd(1.2, 1.5), () -> scene.sound(at, Clip.CREAKING_FREEZE, .8, .75));
		whileStill(scene, scene.t + rnd(1.9, 2.2), () -> scene.sound(at, Clip.CREAKING_FREEZE, .7, .70));
		for (double left = CATCHING + SLOW; left < lasting - scene.t - SILENCE; left += SLOW) {
			whileStill(scene, lasting - left, () -> scene.sound(at, Clip.WOOD_CLICK, .55, .5));
		}
		whileStill(scene, lasting - CATCHING - .08, () -> scene.sound(at, Clip.CRACK, .35, .55));
		for (int i = 0; i < CAUGHT; i++) {
			double loud = .40 + .08 * i;
			whileStill(scene, lasting - CATCHING * (1 - Math.sqrt((double) i / CAUGHT)), () -> soundTick(scene, loud));
		}
	}

	/** A blow on a stopped mob is dull and dry, as on something frozen through. */
	private void soundCuts(Scene scene) {
		for (int voices = 0; heard < cuts.size(); heard++) {
			Body mob = scene.body(cuts.get(heard).mob);
			if (mob == null || voices == BLOWS) {
				continue;
			}
			if (voices++ == 0) {
				scene.sound(mob.chest(), Clip.HEAVY_CORE, 1, rnd(.55, .65));
				scene.sound(mob.chest(), Clip.KNOCK, .4, rnd(.55, .65));
			} else {
				scene.sound(mob.chest(), Clip.BONE, .8, rnd(.60, .70));
			}
		}
	}

	/**
	 * The frozen world bursts loose and rains down in splinters, every kept cut lands at last, one mob right after the other,
	 * and the gears run on until the clock snaps shut. Without a cut it is all much softer.
	 */
	private void soundGo(Scene scene) {
		scene.mute();
		double loud = bursting.isEmpty() ? .5 : .75 + .25 * Math.min(1, cuts.size() / MANY);
		scene.sound(at, Clip.SMASH_AIR, loud, .8);
		scene.sound(at, Clip.CRACK, .8 * loud, .8);
		scene.sound(at, Clip.EGG_BREAK, .9 * loud, .7);
		int burst = 0;
		for (int id : bursting) {
			Body mob = scene.body(id);
			if (mob != null && burst < BURSTS) {
				Vec3 chest = mob.chest();
				afterwards(scene, burst++ * rnd(.06, .10), () -> scene.sound(chest, Clip.CRIT, .45, rnd(.65, .75)));
			}
		}
		afterwards(scene, .05, () -> scene.sound(at, Clip.CRANK, 1, 1.2));
		afterwards(scene, BREAKING - .05, () -> scene.sound(at, Clip.SPAWNER, .7, .75));
	}

	/** At this second, if time still stands still by then. */
	private void whileStill(Scene scene, double second, Runnable what) {
		scene.cue(second - scene.t, () -> {
			if (there == 1 && scene.stopped && !over) {
				what.run();
			}
		});
	}

	/** So many seconds after time has gone on. It has to be within {@link #BREAKING}. */
	private void afterwards(Scene scene, double seconds, Runnable what) {
		scene.cue(seconds, () -> {
			if (there == 1) {
				what.run();
			}
		});
	}

	@Override
	public void draw(Scene scene, Draw d, Post post) {
		if (over) {
			double k = breaking / BREAKING * there;
			post.ice(k * 1.2);
			post.flash(SHATTER, .30 * k * k);
			post.chroma(.03 * k);
			return;
		}
		double t = scene.t;
		double stop = ramp(t, wind - .05, wind + .05);
		double go = clamp((lasting - t) * 6) * there;
		drawFaces(d, t, stop > 0, go);
		post.grey(.85 * stop * go);
		post.ice(.75 * stop * go);
		post.chroma(.009 * (1 - stop) * clamp(t * 3) * there);
		post.tint(.80, .86, 1.2, .7 * stop * go);
		d.lamp(at.add(0, 1.4, 0), 9, VIOLET.times(.55 * go));
		int i = 0;
		for (int id : still.keySet()) {
			drawStill(scene, d, id, i++, go);
		}
		for (Cut cut : cuts) {
			drawCut(scene, d, cut);
		}
	}

	private void drawFaces(Draw d, double t, boolean stopped, double go) {
		// The hands turn faster and faster until they stop.
		double h = Math.min(t, wind) * STOPPING / wind;
		double minute = -h * h * TURNING + Math.PI / 2;
		double hour = -h * h * 7 + 1.1;
		double r = 7.6 * scale * out3(t * 2.2);
		Light hands = stopped ? ICE : VIOLET;
		d.flat(at, r, VIOLET.fade(go), Style.CIRCLE, 1, stopped ? .4 : t * 2, 0);
		drawHand(d, at, Draw.EAST, Draw.NORTH, minute, r, .84, .14, hands.fade(1.3 * go));
		drawHand(d, at, Draw.EAST, Draw.NORTH, hour, r, .54, .22, hands.fade(1.3 * go));
		if (far < NEAREST) {
			return;
		}
		Vec3 middle = add(at, ahead, far).add(0, HIGH - .035, 0);
		Vec3 side = new Vec3(-ahead.z, 0, ahead.x);
		double big = 3.1 * out3(t * 2.6);
		d.flat(middle, big, VIOLET.fade(.95 * go), Style.CIRCLE, 1, stopped ? .4 : t * 3, 0, side, Maths.UP);
		drawHand(d, middle, side, Maths.UP, minute, big, .62, .10, hands.fade(1.5 * go));
		drawHand(d, middle, side, Maths.UP, hour, big, .40, .15, hands.fade(1.5 * go));
	}

	/** A hand on the face of x and y, {@code angle} counting from x to y. */
	private static void drawHand(Draw d, Vec3 middle, Vec3 x, Vec3 y, double angle, double r, double length, double wide, Light c) {
		Vec3 along = x.scale(Math.cos(angle)).add(y.scale(Math.sin(angle)));
		Vec3 across = x.scale(-Math.sin(angle)).add(y.scale(Math.cos(angle)));
		d.ribbon(List.of(add(middle, along, -r * .10), add(middle, along, r * length * .5), add(middle, along, r * length)),
				u -> wide * (1.2 - u), u -> c, Style.ENERGY, 3, 1, wide, across);
	}

	/** A stopped mob behind ice, with splinters hanging around it. */
	private static void drawStill(Scene scene, Draw d, int id, int number, double go) {
		Body mob = scene.body(id);
		if (mob == null || !mob.alive()) {
			return;
		}
		// Half of what the design lays over them: the game's mobs are darker than its own and would lose their faces.
		d.wash(id, STILL.fade(.2 * go));
		d.aura(id, ICE.fade(.14 * go), 0, 0);
		for (int j = 0; j < 7; j++) {
			double q = number * 11 + j;
			double h = hash(q) * TAU;
			double r = .6 + hash(q + 2) * .5;
			double s = .05 + hash(q + 6) * .10;
			Vec3 x = unit(new Vec3(hash(q + 1) - .5, hash(q + 3) - .5, hash(q + 5) - .5));
			Vec3 y = unit(x.cross(new Vec3(.3, 1, .2)));
			d.quad(mob.chest().add(Math.cos(h) * r, hash(q + 4) * 2 - 1, Math.sin(h) * r), x.scale(s), y.scale(s * 1.6), ICE.fade(.7 * go), Style.FRAME, 0, 0, 0);
		}
	}

	private void drawCut(Scene scene, Draw d, Cut cut) {
		Body mob = scene.body(cut.mob);
		if (mob == null) {
			return;
		}
		Vec3 middle = mob.chest().add(0, cut.height, 0);
		Vec3 along = d.right().scale(Math.cos(cut.angle)).add(d.up().scale(Math.sin(cut.angle)));
		Light c = ICE.fade((.8 + .25 * Math.sin(scene.t * 20)) * there);
		d.over().ribbon(List.of(add(middle, along, -1.25), middle, add(middle, along, 1.25)), u -> .032 * Math.sin(u * Math.PI) + .002, u -> c,
				Style.ENERGY, 3, 1, cut.angle);
	}

	@Override
	public void marks(Scene scene, View view, Pixels px) {
		double left = lasting - scene.t;
		if (left > 0 && scene.t > wind + .05 && !over) {
			String text = String.format(Locale.ROOT, "%.1f", left);
			Caption.write(px, PixelFont.NORMAL, text, view.width() / 2.0, view.height() / 2.0 + 24, TEXT);
		}
	}
}
