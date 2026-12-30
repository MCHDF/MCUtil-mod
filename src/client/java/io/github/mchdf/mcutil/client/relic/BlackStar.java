package io.github.mchdf.mcutil.client.relic;

import static io.github.mchdf.mcutil.client.fx.Maths.TAU;
import static io.github.mchdf.mcutil.client.fx.Maths.add;
import static io.github.mchdf.mcutil.client.fx.Maths.chance;
import static io.github.mchdf.mcutil.client.fx.Maths.clamp;
import static io.github.mchdf.mcutil.client.fx.Maths.lerp;
import static io.github.mchdf.mcutil.client.fx.Maths.out3;
import static io.github.mchdf.mcutil.client.fx.Maths.rnd;

import io.github.mchdf.mcutil.client.fx.Body;
import io.github.mchdf.mcutil.client.fx.Burst;
import io.github.mchdf.mcutil.client.fx.Draw;
import io.github.mchdf.mcutil.client.fx.Effect;
import io.github.mchdf.mcutil.client.fx.Effects;
import io.github.mchdf.mcutil.client.fx.Ground;
import io.github.mchdf.mcutil.client.fx.Light;
import io.github.mchdf.mcutil.client.fx.Maths;
import io.github.mchdf.mcutil.client.fx.Post;
import io.github.mchdf.mcutil.client.fx.Scene;
import io.github.mchdf.mcutil.client.fx.Style;
import io.github.mchdf.mcutil.client.sound.Clip;
import io.github.mchdf.mcutil.client.sound.Sounds;
import io.github.mchdf.mcutil.net.Wire;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * 검은 별: held, the way it will fly; let go, a star that swallows the light around it, draws the mobs into its whirl and
 * then bursts.
 *
 * <p>{@code throw} sends it off, {@code open} hangs it up, {@code pull} names the mobs it has just caught and
 * {@code burst} ends it. The server flings the mobs about; here they only tumble.
 */
final class BlackStar implements Effect {
	private static final Light VOID = Light.of(0xB060FF, 3);
	private static final Light DISK = Light.of(0xFF8A3C, 3.4);
	private static final Light WHITE = Light.rgb(6, 5.6, 5);
	private static final Light BLACK = Light.rgb(0, 0, 0);
	private static final Light HURT = Light.rgb(1.6, .10, .08);

	// The throw, as the plugin reckons it.
	private static final double SPEED = 20.7;
	private static final double LIFT = 2.7;
	private static final double GRAVITY = 29.16;
	private static final double LOWEST = .5;
	private static final double WALL_GAP = .9;
	private static final double LONGEST = 2;
	private static final double LINE_STEP = 1 / 60.0;

	/** Seconds in which it goes out, before it bursts or when it is cut short. */
	private static final double FADING = .18;
	private static final double AFTERGLOW = 1;
	/** How far its disk is tilted towards whoever looks. */
	private static final double TILT = .30;

	// The horns' chord when it bursts, C with everything it takes, and the run that follows.
	private static final int[] HORNS = {48, 55, 60, 64, 67, 72};
	private static final int[] RUN = {60, 64, 67, 72, 76};
	/** So many mobs at most are heard when they are caught. */
	private static final int VOICES = 3;

	/** How a caught mob is whirled about. */
	private static final class Caught {
		private final double pace;
		private double turn;
		private double tilt;
		private double roll;
		private double hurt;

		private Caught(double pace) {
			this.pace = pace;
		}
	}

	private enum Stage {
		AIMING, FLYING, OPEN, BURST
	}

	private final int cast;
	private Stage stage = Stage.AIMING;
	/** Seconds since this stage began. */
	private double age;
	private boolean begun;
	private List<Vec3> line = List.of();
	private Vec3 start = Vec3.ZERO;
	private Vec3 speed = Vec3.ZERO;
	private double gravity;
	private double flight;
	private Vec3 star = Vec3.ZERO;
	private double seconds;
	private final Map<Integer, Caught> caught = new LinkedHashMap<>();
	private final List<Integer> seized = new ArrayList<>();
	private List<Integer> struck = List.of();
	private boolean stopped;
	private double fading;
	private boolean silent;

	private BlackStar(int cast) {
		this.cast = cast;
	}

	static void hear(Wire.RelicFx message) {
		BlackStar star = Effects.find(BlackStar.class, message.who());
		if (star == null || star.cast != message.cast()) {
			if (!message.act().equals("aim") && !message.act().equals("throw") && !message.act().equals("open")) {
				return;
			}
			star = Effects.start(new BlackStar(message.cast()), message.who());
		}
		List<Double> n = message.n();
		switch (message.act()) {
			case "throw" -> star.launch(n);
			case "open" -> {
				star.star = place(n, 0);
				star.seconds = n.get(3);
				star.begin(Stage.OPEN);
			}
			case "pull" -> star.take(message.mobs());
			case "burst" -> {
				star.star = place(n, 0);
				star.struck = message.mobs();
				star.begin(Stage.BURST);
			}
			case "end" -> star.stopped = true;
			default -> {
			}
		}
	}

	private static Vec3 place(List<Double> n, int from) {
		return new Vec3(n.get(from), n.get(from + 1), n.get(from + 2));
	}

	private void begin(Stage next) {
		stage = next;
		age = 0;
		begun = false;
	}

	private void launch(List<Double> n) {
		start = place(n, 0);
		speed = place(n, 3);
		gravity = n.get(6);
		star = place(n, 7);
		flight = n.get(10);
		begin(Stage.FLYING);
	}

	private void take(List<Integer> mobs) {
		for (int mob : mobs) {
			if (caught.putIfAbsent(mob, new Caught(3 + caught.size() * .4)) == null) {
				seized.add(mob);
			}
		}
	}

	@Override
	public boolean step(Scene scene, double dt) {
		if (stopped) {
			fading += dt;
			silence(scene);
			return fading < FADING;
		}
		boolean first = !begun;
		begun = true;
		age += dt;
		return switch (stage) {
			case AIMING -> {
				if (first) {
					scene.call("black_star", VOID);
				}
				line = line(scene.me());
				yield !scene.gone();
			}
			case FLYING -> {
				if (first) {
					scene.shake(.3);
					soundThrow(scene);
				}
				yield age < flight + 1;
			}
			case OPEN -> {
				if (first) {
					scene.shake(.6);
					scene.wave(floor(star), 6, VOID).bend(.05);
					soundOpen(scene);
				}
				if (age >= seconds - FADING) {
					silence(scene);
				}
				soundSeized(scene);
				whirl(scene, dt);
				yield age < seconds + 1;
			}
			case BURST -> {
				if (first) {
					burst(scene);
				}
				yield age < AFTERGLOW;
			}
		};
	}

	/** The way it will fly, until it comes down or meets a block. */
	private static List<Vec3> line(Body me) {
		Level level = Minecraft.getInstance().level;
		Entity player = level.getEntity(me.id());
		Vec3 p = add(me.eye(), me.look(), .5).add(0, -.2, 0);
		Vec3 v = me.look().scale(SPEED).add(0, LIFT, 0);
		List<Vec3> line = new ArrayList<>(List.of(p));
		for (double t = 0; t < LONGEST && player != null; t += LINE_STEP) {
			v = v.add(0, -GRAVITY * LINE_STEP, 0);
			Vec3 next = add(p, v, LINE_STEP);
			Vec3 ahead = add(next, Maths.unit(v), WALL_GAP);
			if (v.y < 0 && next.y < Ground.below(next) + LOWEST || level.clip(new ClipContext(p, ahead, ClipContext.Block.COLLIDER,
					ClipContext.Fluid.NONE, player)).getType() != HitResult.Type.MISS) {
				break;
			}
			p = next;
			line.add(p);
		}
		return line;
	}

	private void whirl(Scene scene, double dt) {
		scene.shake(.16 + age * .08);
		caught.forEach((id, mob) -> {
			Body body = scene.body(id);
			if (body == null) {
				return;
			}
			mob.turn += dt * mob.pace;
			mob.tilt = lerp(mob.tilt, .9, dt);
			mob.roll += dt * 1.2;
			mob.hurt = chance(5, dt) ? Math.max(mob.hurt, .5) : Math.max(0, mob.hurt - dt * 3.2);
			scene.tumble(id, mob.turn, mob.tilt, mob.roll);
			scene.burst(body.chest(), Maths.count(20, dt), Burst.of(VOID).speed(1.2).up(1).life(.8).size(.06).drag(1.5).gravity(0).pull(30, () -> star));
		});
		double ground = Ground.below(star);
		for (int i = Maths.count(180, dt); i > 0; i--) {
			double h = rnd(0, TAU);
			double r = rnd(3, 6);
			Vec3 from = new Vec3(star.x + Math.cos(h) * r, ground + rnd(.1, 3.5), star.z + Math.sin(h) * r);
			scene.burst(from, 1, Burst.of(chance(1, .5) ? DISK : VOID).towards(new Vec3(-Math.sin(h), 0, Math.cos(h)), 0).speed(7)
					.life(1.1).size(.047).drag(.9).gravity(0).pull(26, () -> star));
		}
	}

	private void burst(Scene scene) {
		silence(scene);
		soundBurst(scene);
		Vec3 ahead = scene.me().ahead();
		scene.shake(1.2);
		scene.wave(star, 5, DISK).life(.7).thick(.05).bend(.12).plane(new Vec3(-ahead.z, 0, ahead.x), Maths.UP);
		scene.wave(floor(star), 8, VOID).life(.9).bend(.08).crack(5);
		scene.burst(star, 120, Burst.of(DISK, VOID, WHITE).speed(11).life(1).size(.08));
		for (int id : struck) {
			Body mob = scene.body(id);
			if (mob != null) {
				Blows.strike(scene, mob, DISK, Maths.unit(mob.chest().subtract(star)));
			}
		}
	}

	// ---- what it sounds like ----

	/** Air is drawn in while it flies, until it opens. */
	private void soundThrow(Scene scene) {
		double pitch = clamp(Clip.INHALING / Math.max(.1, flight), .5, 2);
		scene.cue(flight - Clip.INHALING / pitch, () -> scene.sound(star, Clip.INHALE, .9, pitch));
	}

	/**
	 * It falls in on itself: the horns sink all the way, whatever circles it goes round faster and faster, and two charges
	 * grow until both break off in the moment the star goes out.
	 */
	private void soundOpen(Scene scene) {
		double cut = seconds - FADING;
		scene.sound(star, Clip.POWER_DOWN, .75, .5);
		scene.sound(star, Clip.SMASH, .55, .6);
		scene.sound(star, Clip.DRAIN, .55, .6);
		scene.sound(star, Clip.HORN_DEEP, .50, 1).glide(.667, cut);
		scene.sound(star, Clip.HORN, .32, Clip.HORN.pitch(55)).glide(.5, cut);
		whileOpen(scene, cut - Clip.CHARGING / .8, () -> scene.sound(star, Clip.CHARGE, .45, .8));
		whileOpen(scene, cut - Clip.CHARGING / 1.6, () -> scene.sound(star, Clip.CHARGE, .30, 1.6));
		whileOpen(scene, cut - Clip.INHALING / .5, () -> scene.sound(star, Clip.INHALE, .9, .5));
		int turn = 0;
		for (double t = .18; t < cut - .05; t += lerp(.40, .075, Math.pow(t / cut, .7))) {
			double u = t / cut;
			whileOpen(scene, t, () -> scene.sound(star, Clip.FLAP, lerp(.22, .50, u), lerp(.7, 1.9, u * u)));
			double note = 100 - 3 * (turn++ % 6);
			whileOpen(scene, t + .03, () -> scene.sound(star, Clip.CRYSTAL_TAP, lerp(.35, .6, u), Clip.CRYSTAL_TAP.pitch(note)).glide(.5, .5));
		}
	}

	/** The mobs just caught lose their footing. */
	private void soundSeized(Scene scene) {
		for (int i = 0; i < Math.min(VOICES, seized.size()); i++) {
			Body mob = scene.body(seized.get(i));
			if (mob != null) {
				double pitch = .75 + i * .12;
				whileOpen(scene, age + i * .07, () -> scene.sound(mob.chest(), Clip.TELEPORT, .28, pitch).glide(.5, .4));
			}
		}
		seized.clear();
	}

	/** Not a sound any more, the plugin's own portal and beacon included. */
	private void silence(Scene scene) {
		if (!silent) {
			silent = true;
			scene.hush();
			Sounds.hushPlugin(SoundEvents.PORTAL_TRIGGER);
			Sounds.hushPlugin(SoundEvents.BEACON_AMBIENT);
		}
	}

	/** Everything comes out again at once, on top of the plugin's explosion: a blow, and a chord of six horns over it. */
	private void soundBurst(Scene scene) {
		scene.sound(star, Clip.EXPLOSION, .55, .5);
		scene.sound(star, Clip.SMASH, .75, .5);
		scene.sound(star, Clip.BLAST, .75, .6);
		scene.sound(star, Clip.TOTEM, .22, .8);
		scene.sound(star, Clip.THUNDER, .30, 1);
		for (int i = 0; i < HORNS.length; i++) {
			scene.sound(star, Clip.HORN, .46 - i * .05, Clip.HORN.pitch(HORNS[i]));
		}
		for (int i = 0; i < RUN.length; i++) {
			int note = RUN[i];
			scene.cue(.16 + i * .045, () -> {
				scene.sound(star, Clip.HARP, .34, Clip.HARP.pitch(note));
				scene.sound(star, Clip.CRYSTAL_TAP, .7, Clip.CRYSTAL_TAP.pitch(note + 24));
			});
		}
		scene.cue(.2, () -> scene.sound(star, Clip.SHIMMER, .8, 1));
	}

	/** At this second after it has opened, unless it has gone out by then. */
	private void whileOpen(Scene scene, double second, Runnable what) {
		scene.cue(second - age, () -> {
			if (stage == Stage.OPEN && !silent) {
				what.run();
			}
		});
	}

	private static Vec3 floor(Vec3 at) {
		return new Vec3(at.x, Ground.below(at) + .05, at.z);
	}

	@Override
	public void draw(Scene scene, Draw d, Post post) {
		double left = 1 - clamp(fading / FADING);
		switch (stage) {
			case AIMING -> drawLine(scene, d, left);
			case FLYING -> drawFlying(d, left);
			case OPEN -> {
				double k = out3(age * 2.4) * clamp((seconds - age) / FADING) * left;
				if (k > 0) {
					drawStar(d, post, k);
				}
				caught.forEach((id, mob) -> d.wash(id, HURT.fade(mob.hurt * .55)));
			}
			case BURST -> {
				double u = age / .7;
				post.flash(Light.rgb(.8, .5, 1.1), .4 * Math.max(0, 1 - u * 3));
				post.chroma(.03 * Math.max(0, 1 - u));
				d.lamp(star, 16, DISK.times(.9 * Math.max(0, 1 - u)));
			}
		}
	}

	private void drawLine(Scene scene, Draw d, double left) {
		if (line.size() < 2) {
			return;
		}
		List<Vec3> points = new ArrayList<>(line.size() / 2 + 1);
		for (int i = 0; i < line.size(); i += 2) {
			points.add(line.get(i));
		}
		d.ribbon(points, u -> .04, u -> VOID.fade((.3 + .7 * Math.pow(.5 + .5 * Math.sin(u * 34 - scene.t * 18), 3)) * left), Style.ENERGY, 3, 3, 0);
		Vec3 end = line.getLast();
		d.flat(floor(end), 5.2, VOID.fade(.55 * left), Style.CIRCLE, clamp(scene.t * 3), scene.t * .7, 2);
		d.dome(end, .35, DISK.fade(.8 * left), Style.AURA, .2, 0, 0, -.5);
	}

	private void drawFlying(Draw d, double left) {
		Vec3 at = age < flight ? add(add(start, speed, age), Maths.UP, -gravity * age * age / 2) : star;
		d.flat(at, .30, BLACK.fade(left), Style.BLACK, 0, 0, 0, d.right(), d.up());
		d.glow(at, .9, DISK.fade(.8 * left), 0);
		d.lamp(at, 5, VOID.times(.8 * left));
	}

	private void drawStar(Draw d, Post post, double k) {
		Vec3 into = d.forward();
		Vec3 ahead = Maths.unit(new Vec3(into.x, 0, into.z));
		Vec3 side = new Vec3(-ahead.z, 0, ahead.x);
		Vec3 back = add(ahead.scale(Math.cos(TILT)), Maths.UP, Math.sin(TILT));
		post.hole(star, .60 * k * (1 + .04 * Math.sin(age * 13)), k);
		d.flat(star, 2.9 * k, DISK.fade(.42 * k), Style.VORTEX, 1, 0, 0, side, back);
		d.flat(star, 4.3 * k, VOID.fade(.20 * k), Style.VORTEX, 1, 0, 0, side, back);
		for (int v = -1; v <= 1; v += 2) {
			d.ribbon(List.of(star, star.add(0, v * 1.6, 0), star.add(0, v * 4, 0)), u -> .16 * k * (1 - u * .6), u -> VOID.fade((1 - u) * .8 * k),
					Style.ENERGY, 8, 10 * v, 0);
		}
		d.lamp(star, 8, DISK.times(.30 * k));
		d.lamp(star.add(0, 1.6, 0), 8, VOID.times(.25 * k));
		post.tint(.70, .62, .95, .75 * k);
		post.chroma(.003 * k);
		post.vignette(Light.rgb(.02, 0, .05), .6 * k);
	}
}
