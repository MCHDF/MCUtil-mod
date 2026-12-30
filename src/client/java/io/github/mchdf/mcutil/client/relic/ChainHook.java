package io.github.mchdf.mcutil.client.relic;

import static io.github.mchdf.mcutil.client.fx.Maths.add;
import static io.github.mchdf.mcutil.client.fx.Maths.clamp;
import static io.github.mchdf.mcutil.client.fx.Maths.ease;
import static io.github.mchdf.mcutil.client.fx.Maths.lerp;
import static io.github.mchdf.mcutil.client.fx.Maths.mix;

import io.github.mchdf.mcutil.client.fx.Body;
import io.github.mchdf.mcutil.client.fx.Burst;
import io.github.mchdf.mcutil.client.fx.Draw;
import io.github.mchdf.mcutil.client.fx.Effects;
import io.github.mchdf.mcutil.client.fx.Light;
import io.github.mchdf.mcutil.client.fx.Marked;
import io.github.mchdf.mcutil.client.fx.Maths;
import io.github.mchdf.mcutil.client.fx.Post;
import io.github.mchdf.mcutil.client.fx.Scene;
import io.github.mchdf.mcutil.client.fx.Shape;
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
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4d;
import org.jspecify.annotations.Nullable;

/**
 * 갈고리 사슬: held, a line shows what the hook will catch; let go, it flies there on its chain and drags the mob here
 * or carries the player to the wall.
 *
 * <p>From {@code aim} on the line follows the player's look. {@code throw} sends the hook off, {@code hit} is when it
 * holds, {@code land} when what it pulled has arrived. The server moves whoever is pulled.
 */
final class ChainHook implements Marked {
	private static final Light EMBER = Light.of(0xFF5A30, 3.4);
	private static final Light STEEL = Light.of(0xFFB08A, 2.4);
	private static final Light INK = Light.of(0xFF1022, 3.2);
	private static final double REACH = 17;
	/** From the catch to the pull. */
	private static final double CATCH = .1;
	/** After the pull should be over nothing more is waited for: a boss stays where it is, and the dead say nothing. */
	private static final double SLACK = .25;
	private static final double LINK_LENGTH = .20;
	private static final String STEEL_PICTURE = "minecraft:textures/block/polished_deepslate.png";
	private static final Shape LINK = link();
	private static final int PULL_TEXT = 0xFFFF8A86;
	private static final int FLY_TEXT = 0xFFFFD9C8;

	// The sound is in G minor. It waits on the D below; the chain runs out up to F sharp, the bite is a chord of E flat, and only
	// what is landed brings it home to G.
	/** Two beats of the bass while they aim, at a wall and at a mob. */
	private static final int[] AT_WALL = {38, 45};
	private static final int[] AT_MOB = {38, 39};
	private static final double BEAT = .6;
	/** After so many beats it only plucks half as often. */
	private static final int PATIENCE = 8;
	private static final int[] RUN_OUT = {55, 57, 60, 62, 67, 69, 72, 74, 78};
	private static final int[] REEL_IN = {43, 45, 46, 48, 50, 53, 55, 57, 58, 60, 62, 65};
	private static final int[] BITE = {58, 63};
	private static final int[] HOME = {67, 70};
	/** A horn blows a short note and, so many seconds later at its own pitch, a long one. */
	private static final double LONG_NOTE = .55;
	/** After so many seconds the horns of the bite are between the two. */
	private static final double BETWEEN = .33;
	/** The server says that something has landed a tick after the pull. */
	private static final double TICK = .05;
	/** Seconds for each note while the chain runs out and is reeled in, about. */
	private static final double OUT_STEP = .045;
	private static final double IN_STEP = .055;

	private final int cast;
	private @Nullable Aim aim;
	private boolean called;
	private boolean thrown;
	/** The mob that is caught, or -1 for a wall. */
	private int mob = -1;
	private Vec3 target = Vec3.ZERO;
	private Vec3 normal = Maths.UP;
	private double flight;
	private double move;
	/** Seconds since the throw. */
	private double age;
	private boolean caught;
	/** Seconds since the hook holds. */
	private double held;
	private boolean landed;
	private boolean stopped;
	/** Whether nothing more of it may be heard. */
	private boolean silent;
	/** Whether the chain has been drawn taut. */
	private boolean drawn;
	private int beats;
	/** When the bass plucks next while they aim. */
	private double beat = BEAT;
	/** What the line met last: a mob, or -1. */
	private int met = -1;
	private @Nullable Voice wind;

	private ChainHook(int cast) {
		this.cast = cast;
	}

	static void hear(Wire.RelicFx message) {
		ChainHook hook = Effects.find(ChainHook.class, message.who());
		if (hook == null || hook.cast != message.cast()) {
			if (!message.act().equals("aim") && !message.act().equals("throw")) {
				return;
			}
			hook = Effects.start(new ChainHook(message.cast()), message.who());
		}
		switch (message.act()) {
			case "throw" -> hook.launch(message.n(), message.mobs());
			case "hit" -> hook.caught = true;
			case "land" -> hook.landed = true;
			case "end" -> hook.stopped = true;
			default -> {
			}
		}
	}

	private void launch(List<Double> n, List<Integer> mobs) {
		mob = mobs.isEmpty() ? -1 : mobs.getFirst();
		target = new Vec3(n.get(1), n.get(2), n.get(3));
		normal = new Vec3(n.get(4), n.get(5), n.get(6));
		flight = n.get(7);
		move = n.get(8);
		thrown = true;
	}

	@Override
	public boolean step(Scene scene, double dt) {
		if (stopped || scene.gone()) {
			silent = true;
			scene.mute();
			return false;
		}
		if (!called) {
			called = true;
			scene.call("chain_hook", EMBER);
		}
		if (!thrown) {
			aim = Aim.of(scene.me(), REACH);
			soundAim(scene);
			scene.fov = lerp(scene.fov, 58, Math.min(1, dt * 8));
			return true;
		}
		if (age == 0) {
			scene.shake(.3);
			soundThrow(scene);
		}
		age += dt;
		if (!caught) {
			return age < flight + SLACK * 4;
		}
		if (held == 0) {
			bite(scene);
			soundBite(scene);
		}
		held += dt;
		double e = pulled();
		Body body = mob < 0 ? null : scene.body(mob);
		if (body != null) {
			scene.tumble(mob, 0, -.7 * Math.sin(e * Math.PI), 0);
			scene.burst(body.chest(), Maths.count(120, dt), Burst.of(EMBER).speed(1.4).life(.4));
		} else if (mob < 0) {
			scene.roll = Math.sin(e * Math.PI) * -.16;
			scene.fov = lerp(scene.fov, 94, Math.min(1, dt * 10));
		}
		if (landed && body != null) {
			scene.wave(body.floor(), 2.4, EMBER).bend(.05).crack(1.6);
			scene.shake(.5);
		}
		if (!landed && held < CATCH + move + SLACK) {
			return true;
		}
		silent = true;
		soundEnd(scene);
		return false;
	}

	/** How much of the way is done, slow at both ends. */
	private double pulled() {
		return move == 0 ? 0 : ease((held - CATCH) / move);
	}

	private void bite(Scene scene) {
		scene.shake(.6);
		if (mob >= 0) {
			Body body = scene.body(mob);
			if (body != null) {
				Vec3 ahead = scene.me().ahead();
				Blows.strike(scene, body, EMBER, null);
				scene.wave(body.chest(), 1.8, EMBER).life(.4).bend(.04).plane(new Vec3(-ahead.z, 0, ahead.x), Maths.UP);
			}
			return;
		}
		Vec3[] plane = Aim.plane(normal);
		scene.wave(add(target, normal, .04), 2, EMBER).life(.5).crack(1.5).plane(plane[0], plane[1]);
		scene.burst(target, 30, Burst.of(EMBER, STEEL).speed(5).towards(normal, .8));
	}

	// ---- what it sounds like ----

	/**
	 * Only for the one who aims: the chain is drawn taut, a bass waits, more softly after a while, now and then the links
	 * stir, and one of them clicks for each mob the line meets.
	 */
	private void soundAim(Scene scene) {
		if (!drawn && scene.own()) {
			drawn = true;
			scene.sound(scene.me().chest(), Clip.CRANK, .5, 1);
		}
		int mob = aim == null ? -1 : aim.mob();
		if (scene.own() && aim != null) {
			if (mob >= 0 && mob != met) {
				Sounds.inside(Clip.LINK, .25, 1.5);
			}
			if (scene.t >= beat) {
				beat = scene.t + (beats < PATIENCE ? BEAT : 2 * BEAT);
				double loud = Math.max(.5, 1 - beats * .06);
				int note = (mob >= 0 ? AT_MOB : AT_WALL)[beats % 2];
				Sounds.inside(Clip.BASS, .40 * loud, Clip.BASS.pitch(note));
				if (beats++ % 4 == 1) {
					Sounds.inside(Clip.CHAIN, .7 * loud, .8);
				}
			}
		}
		met = mob;
	}

	/** On top of the plugin's trident: it is shot off, and link after link runs out, faster and higher, until the hook is there. */
	private void soundThrow(Scene scene) {
		Vec3 hand = scene.me().chest();
		scene.sound(hand, Clip.CROSSBOW, .5, .8);
		scene.sound(hand, Clip.BASS, .6, Clip.BASS.pitch(38));
		int links = links(flight, OUT_STEP, RUN_OUT);
		for (int i = 0; i < links; i++) {
			double u = (double) i / links;
			int note = RUN_OUT[RUN_OUT.length - links + i];
			later(scene, flight * Math.pow(u, .75), () -> {
				if (!caught) {
					scene.sound(hand, Clip.BANJO, .35, Clip.BANJO.pitch(note));
					scene.sound(mix(hand, target, u), Clip.LINK_STEP, .8, lerp(1, 1.9, u));
				}
			});
		}
	}

	/** On top of the plugin's chain: the iron rings where the hook holds, and the horns blow one short chord. */
	private void soundBite(Scene scene) {
		if (landed) {
			return;
		}
		Vec3 hand = scene.me().chest();
		scene.sound(target, Clip.ANVIL, .40, Clip.ANVIL.pitch(79));
		scene.sound(target, mob < 0 ? Clip.CLANK : Clip.KNOCK, .6, .8);
		scene.sound(hand, Clip.BASS, .65, Clip.BASS.pitch(39));
		scene.sound(hand, Clip.GUITAR, .7, Clip.GUITAR.pitch(51));
		scene.sound(hand, Clip.GUITAR, .6, Clip.GUITAR.pitch(58));
		for (int note : BITE) {
			Voice horn = scene.sound(hand, Clip.HORN, .45, Clip.HORN.pitch(note));
			later(scene, BETWEEN, horn::hush);
		}
		// A boss is not pulled.
		if (move > 0) {
			soundPull(scene, hand);
		}
	}

	/**
	 * Air rushes, and the chain is reeled in with a run as long as the pull, a note for each part of the way. The horns start
	 * on the way, so that their long note is there with whatever lands.
	 */
	private void soundPull(Scene scene, Vec3 hand) {
		later(scene, CATCH, () -> {
			if (mob < 0) {
				wind = scene.sound(target, Clip.RIPTIDE, .65, .8).glide(1.4, move);
			} else {
				scene.sound(target, Clip.FLAP, .30, 1.3);
			}
		});
		for (int note : HOME) {
			double pitch = Clip.HORN.pitch(note);
			later(scene, CATCH + move + TICK - LONG_NOTE / pitch, () -> scene.sound(hand, Clip.HORN, .50, pitch));
		}
		int links = links(move, IN_STEP, REEL_IN);
		for (int i = 0; i < links; i++) {
			// When so much of the way is done: ease, the other way round.
			double when = .5 - Math.sin(Math.asin(1 - 2.0 * i / links) / 3);
			int note = REEL_IN[REEL_IN.length - links + i];
			double pitch = lerp(.8, 1.6, (double) i / links);
			later(scene, CATCH + move * when, () -> {
				scene.sound(hand, Clip.GUITAR, .7, Clip.GUITAR.pitch(note));
				scene.sound(hand, Clip.LINK_STEP, .6, pitch);
			});
		}
	}

	/** Whatever was pulled is there with a blow, under the long note of the horns. If nothing was, the chain just comes off. */
	private void soundEnd(Scene scene) {
		Vec3 hand = scene.me().chest();
		if (!landed) {
			scene.sound(hand, Clip.CHAIN, .8, .7);
			scene.sound(hand, Clip.GUITAR, .4, Clip.GUITAR.pitch(43));
			return;
		}
		if (wind != null) {
			wind.fade();
		}
		Body body = mob < 0 ? null : scene.body(mob);
		if (body != null) {
			scene.sound(body.floor(), Clip.SMASH, .40, .93);
		} else {
			scene.sound(scene.me().floor(), Clip.HOOF, .40, .8);
			scene.sound(scene.me().floor(), Clip.CLANK, .6, 1);
		}
		scene.sound(hand, Clip.BASS, .65, Clip.BASS.pitch(43));
		scene.sound(hand, Clip.BANJO, .4, Clip.BANJO.pitch(67));
		scene.sound(hand, Clip.GUITAR, .7, Clip.GUITAR.pitch(55));
		scene.sound(hand, Clip.GUITAR, .7, Clip.GUITAR.pitch(62));
	}

	/** After so many seconds, if it is still going on then. */
	private void later(Scene scene, double seconds, Runnable what) {
		scene.cue(seconds, () -> {
			if (!silent && !stopped) {
				what.run();
			}
		});
	}

	/** How many of these notes fit into so many seconds. */
	private static int links(double seconds, double step, int[] notes) {
		return Math.clamp(Math.round(seconds / step), 2, notes.length);
	}

	@Override
	public void draw(Scene scene, Draw d, Post post) {
		Vec3 hand = d.view(-.62, -.52, -.9);
		if (!thrown) {
			if (aim != null) {
				drawAim(scene, d, hand, aim);
			}
			return;
		}
		Body body = caught && mob >= 0 ? scene.body(mob) : null;
		Vec3 tip = body != null ? body.chest() : mix(hand, target, clamp(age / flight));
		drawChain(scene, d, hand, tip);
		drawHook(d, unitTo(hand, tip), tip);
		if (caught && mob < 0) {
			post.speed(.9);
			post.chroma(.008);
			post.rush();
		}
	}

	private void drawAim(Scene scene, Draw d, Vec3 hand, Aim aim) {
		Body body = aim.mob() < 0 ? null : scene.body(aim.mob());
		Light c = body != null ? INK : STEEL;
		Vec3 at = body != null ? body.chest() : aim.at();
		List<Vec3> line = new ArrayList<>(25);
		for (int i = 0; i <= 24; i++) {
			double u = i / 24.0;
			line.add(mix(hand, at, u).add(0, -Math.sin(u * Math.PI) * .35, 0));
		}
		d.ribbon(line, u -> .025, u -> c.fade(.25 + .75 * Math.pow(.5 + .5 * Math.sin(u * 40 - scene.t * 22), 4)), Style.ENERGY, 2, 3, 0);
		d.glow(at, .5, c.fade(.5));
		if (body != null) {
			d.through().aura(aim.mob(), INK.fade(.55), .15, .6);
			d.flat(body.feet().add(0, .04, 0), 1.2, INK.fade(.9), Style.CIRCLE, 1, scene.t * 2, 1);
		} else {
			Vec3[] plane = Aim.plane(aim.normal());
			d.flat(add(at, aim.normal(), .05), .9 + Math.sin(scene.t * 8) * .05, STEEL.fade(.9), Style.CIRCLE, 1, scene.t * 2, 1, plane[0], plane[1]);
		}
		d.lamp(at, 4, c.times(.5));
	}

	/** Link by link, every other one turned on its side. It swings in flight and tightens once the hook holds. */
	private void drawChain(Scene scene, Draw d, Vec3 hand, Vec3 tip) {
		Vec3 f = unitTo(hand, tip);
		Vec3[] across = Maths.across(f);
		double swing = caught ? .05 * Math.max(0, 1 - held * 5) : .16;
		d.ribbon(List.of(hand, mix(hand, tip, .5), tip), .22, EMBER.fade(.30), Style.MIST, 0, 0, 0);
		int links = (int) (hand.distanceTo(tip) / LINK_LENGTH);
		for (int i = 0; i < links; i++) {
			double k = (i + .5) / links;
			double off = Math.sin(k * Math.PI) * swing;
			Vec3 p = mix(hand, tip, k);
			p = add(p, across[0], Math.sin(k * 22 + scene.t * 50) * off);
			p = add(p, across[1], Math.cos(k * 19 + scene.t * 44) * off);
			double hot = Math.pow(.5 + .5 * Math.sin(k * 26 - scene.t * 34), 8);
			Matrix4d m = axes(f, across[i % 2], across[1 - i % 2], p);
			d.solid(STEEL_PICTURE, LINK, m, Light.rgb(3, 2.6, 2.6), EMBER.fade(hot * .75), 0);
		}
	}

	private static void drawHook(Draw d, Vec3 f, Vec3 tip) {
		Vec3[] across = Maths.across(f);
		for (int claw = 0; claw < 4; claw++) {
			Vec3 out = add(across[0].scale(Math.cos(claw * Math.PI / 2)), across[1], Math.sin(claw * Math.PI / 2));
			List<Vec3> points = List.of(claw(tip, f, out, .02, .25), claw(tip, f, out, .24, .18), claw(tip, f, out, .34, -.06), claw(tip, f, out, .22, -.24));
			d.ribbon(points, u -> .05 * (1 - u * .8), u -> STEEL, Style.ENERGY, 2, 2, claw);
		}
		d.glow(tip, .6, EMBER.fade(.7));
		d.lamp(tip, 5, EMBER.times(.6));
	}

	private static Vec3 claw(Vec3 tip, Vec3 f, Vec3 out, double aside, double ahead) {
		return add(add(tip, out, aside), f, ahead);
	}

	private static Vec3 unitTo(Vec3 from, Vec3 to) {
		return Maths.unit(to.subtract(from));
	}

	private static Matrix4d axes(Vec3 x, Vec3 y, Vec3 z, Vec3 at) {
		return new Matrix4d(x.x, x.y, x.z, 0, y.x, y.y, y.z, 0, z.x, z.y, z.z, 0, at.x, at.y, at.z, 1);
	}

	/** One link: four bars round a hole, measured in blocks, all with the same patch of the picture. */
	private static Shape link() {
		double[][] bars = {{-.15, -.065, -.02, .30, .036, .04}, {-.15, .029, -.02, .30, .036, .04}, {-.15, -.03, -.02, .04, .06, .04},
				{.11, -.03, -.02, .04, .06, .04}};
		List<Shape.Face> faces = new ArrayList<>();
		for (double[] b : bars) {
			for (Shape.Face f : Shape.box(0, 0, b[0], b[1], b[2], b[3], b[4], b[5]).faces()) {
				faces.add(new Shape.Face(f.x(), f.y(), f.z(), f.ax(), f.ay(), f.az(), f.bx(), f.by(), f.bz(), f.nx(), f.ny(), f.nz(), 1, 1, 6, 3));
			}
		}
		return new Shape(faces);
	}

	@Override
	public void marks(Scene scene, View view, Pixels px) {
		if (thrown || aim == null) {
			return;
		}
		boolean pull = aim.mob() >= 0;
		Vec3 spot = Effects.spot(aim.at().add(0, pull ? 1.3 : .9, 0), view);
		if (spot != null) {
			Caption.write(px, PixelFont.NORMAL, pull ? "끌어오기" : "날아가기", spot.x, spot.y - 8, pull ? PULL_TEXT : FLY_TEXT);
		}
	}
}
