package io.github.mchdf.mcutil.client.relic;

import static io.github.mchdf.mcutil.client.fx.Maths.TAU;
import static io.github.mchdf.mcutil.client.fx.Maths.add;
import static io.github.mchdf.mcutil.client.fx.Maths.clamp;
import static io.github.mchdf.mcutil.client.fx.Maths.ease;
import static io.github.mchdf.mcutil.client.fx.Maths.hash;
import static io.github.mchdf.mcutil.client.fx.Maths.lerp;
import static io.github.mchdf.mcutil.client.fx.Maths.mix;

import io.github.mchdf.mcutil.client.Settings;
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
import io.github.mchdf.mcutil.client.gui.Hud;
import io.github.mchdf.mcutil.client.gui.View;
import io.github.mchdf.mcutil.client.pixel.PixelFont;
import io.github.mchdf.mcutil.client.pixel.Pixels;
import io.github.mchdf.mcutil.client.sound.Clip;
import io.github.mchdf.mcutil.net.Wire;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * 되감는 모래시계: whoever wears it sees where they were four seconds ago, as a shape of light at the end of their trail; the
 * key winds them back there.
 *
 * <p>The trail is the mod's own and only for its player. {@code use} brings the way back and everybody near sees it;
 * the server moves the player half way through, unseen, because until {@code land} their eyes are carried along the
 * way here. {@code forget} wipes the trail out.
 */
final class RewindGlass implements Marked {
	static final Handling HANDLING = new Handling() {
		@Override
		public void press() {
			Say.what("rewind_glass", "use");
		}

		@Override
		public void tick() {
			LocalPlayer player = Minecraft.getInstance().player;
			RewindGlass glass = Effects.find(RewindGlass.class, player.getId());
			if (glass == null) {
				glass = Effects.start(new RewindGlass(), player.getId());
			}
			glass.worn = Hud.now();
		}
	};

	private static final Light GLASS = Light.of(0xB48CFF, 2.8);
	private static final Light SUN = Light.of(0xFFAE2E, 2.6);
	private static final int TEXT = 0xFFE3D0FF;
	private static final int NOTE = 0xFFD9C8FF;
	private static final int RING = 0x47D9C8FF;
	/** How far back the trail goes, in seconds, and how many places it keeps of each. */
	private static final double BACK = 4;
	private static final double EACH = 1 / 30.0;
	/** From as many places on it leads somewhere. */
	private static final int ENOUGH = 20;
	/** The relic is still worn if that was so this short a time ago. */
	private static final double FORGOTTEN = .3;
	/** From here on, of 1, the player stands where the way ends, and their own eyes take over. */
	private static final double MOVED = .7;
	private static final double LONGEST = 1.6;

	// The sound is in D: on the way back everything leans on its fifth, A, and with the landing D is there.
	/** The scale runs backwards, a note every turn; the harp plays a third below, which is two notes further on. */
	private static final int[] SCALE = {78, 76, 74, 73, 71, 69, 67, 66, 64, 62, 61, 59, 57, 55, 54};
	private static final int TURNS = SCALE.length - 2;
	/** What is wound up turns fastest after so many seconds, at its own pitch. */
	private static final double WINDING = .47;
	/** Notes closer together than this come out of a single picture, after the game stood still for a moment. */
	private static final double AT_ONCE = .01;

	private record Moment(double t, Vec3 feet, double yaw, double pitch, double health, float walk) {
	}

	/** One winding back. {@code path} leads from the place back in time to the present. */
	private static final class Run {
		private final List<Moment> path;
		private final double seconds;
		private final double health;
		private final double healthThen;
		private final double back;
		private double t;
		private boolean landed;
		/** The health last shown to the player; if theirs is another, the server has spoken since. */
		private float shown;
		/** The turn heard last, and when that was. */
		private int turn = -1;
		private double turned;

		private Run(List<Moment> path, List<Double> n, double back) {
			this.path = path;
			seconds = n.get(0);
			health = n.get(2);
			healthThen = n.get(3);
			this.back = back;
			shown = (float) health;
		}
	}

	private final List<Moment> past = new ArrayList<>();
	private double worn = Double.NEGATIVE_INFINITY;
	private double next;
	/** How much of the shadow is there. */
	private double ghost;
	private @Nullable Run run;
	private Vec3 eyes = Vec3.ZERO;
	private boolean begun;
	/** Whether what is heard on the way back has not been broken off yet. */
	private boolean sounding;

	static void hear(Wire.RelicFx message) {
		RewindGlass glass = Effects.find(RewindGlass.class, message.who());
		switch (message.act()) {
			case "use" -> {
				if (glass == null) {
					glass = Effects.start(new RewindGlass(), message.who());
				}
				glass.wind(message.n());
			}
			case "land" -> {
				if (glass != null && glass.run != null) {
					glass.run.landed = true;
				}
			}
			case "forget" -> {
				if (glass != null) {
					glass.past.clear();
				}
			}
			case "end" -> {
				if (glass != null && glass.run != null) {
					glass.release(glass.run, glass.run.health);
					glass.run = null;
				}
			}
			default -> {
			}
		}
	}

	private void wind(List<Double> n) {
		double back = past.isEmpty() ? BACK : past.getLast().t - past.getFirst().t;
		float walk = past.isEmpty() ? 0 : past.getFirst().walk;
		List<Moment> path = new ArrayList<>();
		for (int i = n.size() - 5; i >= 4; i -= 5) {
			path.add(new Moment(0, new Vec3(n.get(i), n.get(i + 1), n.get(i + 2)), (n.get(i + 3) + 180) * Maths.RAD, -n.get(i + 4) * Maths.RAD, n.get(3), walk));
		}
		past.clear();
		run = new Run(path, n, back);
		begun = false;
	}

	@Override
	public boolean step(Scene scene, double dt) {
		if (scene.gone()) {
			scene.mute();
			return false;
		}
		if (run == null && sounding) {
			sounding = false;
			scene.mute();
		}
		if (run != null) {
			rewind(scene, run, dt);
			return true;
		}
		if (Hud.now() - worn > FORGOTTEN) {
			return false;
		}
		Body me = scene.me();
		eyes = me.eye();
		if (scene.t >= next) {
			next = scene.t + EACH;
			LocalPlayer player = Minecraft.getInstance().player;
			past.add(new Moment(scene.t, me.feet(), me.yaw(), me.pitch(), player.getHealth(), player.walkAnimation.position()));
			while (scene.t - past.getFirst().t > BACK) {
				past.removeFirst();
			}
		}
		ghost = clamp(ghost + dt * (past.size() > ENOUGH ? 1.5 : -4));
		return true;
	}

	private void rewind(Scene scene, Run run, double dt) {
		if (!begun) {
			begun = true;
			scene.call("rewind_glass", GLASS);
			scene.shake(.5);
			soundWay(scene, run);
		}
		run.t += dt / run.seconds;
		double u = ease(run.t);
		scene.fov = 70 + Math.sin(u * Math.PI) * 24;
		carry(scene, run, u);
		soundTurn(scene, run, (int) (u * TURNS));
		if (scene.own()) {
			LocalPlayer player = Minecraft.getInstance().player;
			if (player.getHealth() == run.shown) {
				run.shown = (float) lerp(run.health, run.healthThen, u);
				player.setHealth(run.shown);
			}
		}
		if (run.landed && run.t >= 1 || run.t > LONGEST) {
			this.run = null;
			ghost = 0;
			next = 0;
			scene.fov = 70;
			scene.shake(.6);
			scene.wave(scene.me().floor(), 6, GLASS).bend(.08);
			scene.burst(scene.me().feet().add(0, 1, 0), 50, Burst.of(GLASS, SUN).speed(5).life(.8));
			soundLanding(scene);
		}
	}

	// ---- what it sounds like ----

	/**
	 * Everything grows as if played backwards, and breaks off with the landing. It comes from where the way ends, so whoever
	 * is wound back flies into it.
	 */
	private void soundWay(Scene scene, Run run) {
		// What is left of the last time.
		scene.mute();
		sounding = true;
		Vec3 end = run.path.getFirst().feet.add(0, 1, 0);
		scene.sound(end, Clip.INHALE, .9, clamp(Clip.INHALING / run.seconds, .5, 2));
		scene.sound(end, Clip.CRANK, .7, clamp(WINDING / (run.seconds / 2), .5, 2));
		scene.sound(end, Clip.HORN_DEEP, .2, Clip.HORN_DEEP.pitch(45));
		double bell = Clip.BELL_SWELL.pitch(93);
		scene.cue(run.seconds - Clip.SWELLING / bell, () -> {
			if (this.run == run) {
				scene.sound(end, Clip.BELL_SWELL, 1, bell);
			}
		});
	}

	/** One turn of the glass, faster and slower as the way goes by: two notes, a tick and sand, left behind where they were heard. */
	private void soundTurn(Scene scene, Run run, int turn) {
		if (turn == run.turn || turn >= TURNS) {
			return;
		}
		run.turn = turn;
		double now = Hud.now();
		if (now - run.turned < AT_ONCE) {
			return;
		}
		run.turned = now;
		boolean tick = turn % 2 == 0;
		double fast = Math.sin(clamp(run.t) * Math.PI);
		Vec3 at = add(eyes, scene.me().side(), tick ? 1.5 : -1.5);
		scene.sound(at, Clip.VIBRAPHONE, .20 + .08 * fast, Clip.VIBRAPHONE.pitch(SCALE[turn]));
		scene.sound(at, Clip.HARP, .24 + .12 * fast, Clip.HARP.pitch(SCALE[turn + 2]));
		scene.sound(at, Clip.TICK, .30, tick ? 1.4 : 1.18);
		if (tick) {
			scene.sound(at, Clip.SAND, .2 + .3 * fast, .8 + .9 * fast);
		}
	}

	/** The way breaks off and D major is there at once, bright, under the plugin's beacon; then a breath, and the clock ticks on. */
	private void soundLanding(Scene scene) {
		sounding = false;
		scene.hush();
		Vec3 at = scene.me().chest();
		scene.sound(at, Clip.BELL, 1, Clip.BELL.pitch(62));
		scene.sound(at, Clip.BASS, .45, Clip.BASS.pitch(38));
		scene.sound(at, Clip.GLOCKENSPIEL, .8, Clip.GLOCKENSPIEL.pitch(90));
		scene.sound(at, Clip.CRYSTAL_GS, .9, Clip.CRYSTAL_GS.pitch(93));
		scene.sound(at, Clip.VIBRAPHONE, .4, Clip.VIBRAPHONE.pitch(74));
		scene.sound(at, Clip.HARP, .5, Clip.HARP.pitch(62));
		scene.sound(at, Clip.SPELL, .6, Clip.SPELL.pitch(62));
		scene.sound(at, Clip.SPELL, .45, Clip.SPELL.pitch(69));
		ifThere(scene, .06, () -> {
			scene.sound(at, Clip.GLOCKENSPIEL, .6, Clip.GLOCKENSPIEL.pitch(98));
			scene.sound(at, Clip.CRYSTAL_CS, .8, Clip.CRYSTAL_CS.pitch(81));
			scene.sound(at, Clip.HARP, .5, Clip.HARP.pitch(69));
			scene.sound(at, Clip.HARP, .5, Clip.HARP.pitch(78));
		});
		ifThere(scene, .12, () -> scene.sound(at, Clip.BREEZE, .8, .85));
		ifThere(scene, .35, () -> scene.sound(at, Clip.TICK, .5, .93));
	}

	private static void ifThere(Scene scene, double seconds, Runnable what) {
		scene.cue(seconds, () -> {
			if (!scene.gone()) {
				what.run();
			}
		});
	}

	/** Leads the eyes back along the way. Without shaking they stay, and the picture closes over the jump instead. */
	private void carry(Scene scene, Run run, double u) {
		Body me = scene.me();
		double at = (run.path.size() - 1) * (1 - u);
		int i = (int) at;
		Moment a = run.path.get(i);
		Moment b = run.path.get(Math.min(run.path.size() - 1, i + 1));
		double f = at - i;
		double home = ease((run.t - MOVED) / (1 - MOVED));
		eyes = mix(mix(a.feet, b.feet, f).add(0, me.eyeHeight(), 0), me.eye(), home);
		if (!Settings.calm()) {
			double yaw = turn(turn(a.yaw, b.yaw, f), me.yaw(), home);
			scene.carry(eyes, yaw, lerp(lerp(a.pitch, b.pitch, f), me.pitch(), home));
		}
	}

	private static double turn(double from, double to, double t) {
		return from + Mth.wrapDegrees((to - from) / Maths.RAD) * Maths.RAD * t;
	}

	/** Gives the player the health back that the server last spoke of. */
	private void release(Run run, double health) {
		LocalPlayer player = Minecraft.getInstance().player;
		if (run.shown == player.getHealth()) {
			player.setHealth((float) health);
		}
	}

	@Override
	public void draw(Scene scene, Draw d, Post post) {
		Run run = this.run;
		List<Moment> way = run == null ? past : run.path;
		double k = run == null ? ghost : 1;
		if (!way.isEmpty() && k > .02) {
			drawShadow(scene, d, way.getFirst(), k);
			// The server sends five places a second, the trail here has thirty.
			drawTrail(scene, d, way, run == null ? 5 : 1, run == null ? 12 : 2, k);
		}
		if (run != null) {
			double u = Math.sin(clamp(run.t) * Math.PI);
			post.rewind(u);
			post.grey(.55 * u);
			post.chroma(.03 * u);
			post.speed(.5 * u);
			post.tint(.98, .86, 1.12, .8 * u);
			post.cut(clamp(1.35 * u));
			if (!scene.own() || !Settings.calm()) {
				drawClock(scene, d, u);
			}
		}
	}

	/** How much of the shadow is seen: nothing of it while the player stands in it. */
	private double apart(Moment then) {
		return clamp((eyes.subtract(then.feet).horizontalDistance() - .8) / 1.4);
	}

	private void drawShadow(Scene scene, Draw d, Moment then, double k) {
		double there = k * apart(then);
		if (there <= .02) {
			return;
		}
		int me = scene.me().id();
		d.through().ghost(me, then.feet, state -> stand(state, then), GLASS.fade(.20 * there), .1, .8);
		d.ghost(me, then.feet, state -> stand(state, then), SUN.fade(.16 * there), .05, .4);
		d.flat(then.feet.add(0, .04, 0), 1.3, GLASS.fade(.9 * there), Style.CIRCLE, 1, -scene.t * 1.5, 0);
		d.lamp(then.feet.add(0, 1.2, 0), 4, GLASS.times(.35 * there));
	}

	private static void stand(LivingEntityRenderState state, Moment then) {
		state.bodyRot = (float) (then.yaw / Maths.RAD - 180);
		state.yRot = 0;
		state.xRot = (float) (-then.pitch / Maths.RAD);
		state.walkAnimationPos = then.walk;
		state.walkAnimationSpeed = .5f;
	}

	private static void drawTrail(Scene scene, Draw d, List<Moment> way, int band, int sparks, double k) {
		List<Vec3> line = new ArrayList<>(way.size() / band + 1);
		for (int i = 0; i < way.size(); i += band) {
			line.add(way.get(i).feet.add(0, .06, 0));
		}
		if (line.size() > 3) {
			d.trail(line, u -> .13, u -> GLASS.fade((1 - u * .75) * .75 * k), Style.ENERGY, 16, -5, 0);
		}
		for (int i = 0; i < way.size(); i += sparks) {
			d.glow(way.get(i).feet.add(0, .22 + .08 * Math.sin(scene.t * 4 + i), 0), .10, SUN.fade(.8 * k));
		}
	}

	/** A clock running backwards before the eyes, and light streaming past it. */
	private static void drawClock(Scene scene, Draw d, double u) {
		Vec3 c = d.view(0, 0, -2.4);
		Draw over = d.over();
		over.flat(c, 1.25, GLASS.fade(.8 * u), Style.CIRCLE, 1, -scene.t * 6, 0, d.right(), d.up());
		drawHand(d, c, -scene.t * 15, .8, .05, u);
		drawHand(d, c, -scene.t * 3, .5, .07, u);
		for (int i = 0; i < 30; i++) {
			double h = hash(i) * TAU;
			double r = .4 + hash(i + 7) * 1.4;
			double z = (hash(i + 3) * 5 + scene.t * 9) % 5 + .6;
			over.streak(d.view(Math.cos(h) * r, Math.sin(h) * r, -z), d.forward(), .5, .015, (i % 2 == 1 ? GLASS : SUN).fade(.8 * u));
		}
	}

	private static void drawHand(Draw d, Vec3 c, double angle, double length, double wide, double u) {
		Vec3 out = add(d.right().scale(Math.cos(angle)), d.up(), Math.sin(angle));
		d.over().ribbon(List.of(c, add(c, out, length * .5), add(c, out, length)), n -> wide * (1 - n * .8), n -> SUN.fade(1.2 * u), Style.ENERGY, 2, 2, 0);
	}

	@Override
	public boolean crosshair() {
		return run == null;
	}

	@Override
	public void marks(Scene scene, View view, Pixels px) {
		double cx = view.width() / 2.0;
		double cy = view.height() / 2.0;
		if (run != null) {
			double u = ease(run.t);
			if (view.calm()) {
				px.arc(cx, cy, 24, 0, TAU, 1.5, RING);
				px.arc(cx, cy, 24, -Math.PI / 2 - TAU * u, -Math.PI / 2, 2.5, TEXT);
			}
			Caption.write(px, PixelFont.BOLD, String.format(Locale.ROOT, "-%.1f초", u * run.back), cx, cy + 34, TEXT);
		} else if (ghost > .5 && !past.isEmpty()) {
			Moment then = past.getFirst();
			Vec3 spot = Effects.spot(then.feet.add(0, 2.25, 0), view);
			if (spot != null && apart(then) > .5) {
				Caption.write(px, PixelFont.NORMAL, Math.round(scene.t - then.t) + "초 전 · 체력 " + (int) Math.ceil(then.health), spot.x, spot.y, NOTE);
			}
		}
	}
}
