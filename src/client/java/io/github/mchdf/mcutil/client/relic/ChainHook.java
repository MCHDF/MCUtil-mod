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

	/** So many seconds after the bite the chain is taut. */
	private static final double TAUT = .05;
	/** Seconds from one swing of the chain to the next while they aim. After so many it swings only half as often. */
	private static final double SWING = .75;
	private static final int PATIENCE = 6;
	/** A mob the line meets clicks at most this often. */
	private static final double CLICK = .25;
	/** Seconds from link to link as the chain runs out and as the winch takes it in, and the most of them. */
	private static final double OUT_STEP = .028;
	private static final double IN_STEP = .05;
	private static final int MOST_LINKS = 16;
	/** At its own pitch the crank is loudest after so many seconds. */
	private static final double CRANKING = .47;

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
	/** Whether the chain has been taken in hand. */
	private boolean drawn;
	private int swings;
	/** When the chain swings next while they aim. */
	private double swing = SWING;
	/** What the line met last: a mob, or -1, and when it last clicked. */
	private int met = -1;
	private double clicked = -CLICK;
	/** What is heard only until the hook bites, or until what it pulls has arrived. */
	private final List<Voice> running = new ArrayList<>();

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
	 * Only for the one who aims: the chain slips from the belt and is drawn tight, then swings lightly to and fro before
	 * them, less often after a while. A link clicks for each mob the line meets.
	 */
	private void soundAim(Scene scene) {
		int mob = aim == null ? -1 : aim.mob();
		if (scene.own()) {
			if (!drawn) {
				drawn = true;
				scene.sound(hanging(scene, 0), Clip.CHAIN, .5, .75);
				running.add(scene.sound(hanging(scene, 0), Clip.CRANK, .7, .85));
			}
			if (mob >= 0 && mob != met && scene.t > clicked + CLICK) {
				clicked = scene.t;
				scene.sound(hanging(scene, 0), Clip.LANTERN, .5, Maths.rnd(1.15, 1.3));
			}
			if (scene.t >= swing) {
				swing = scene.t + (swings < PATIENCE ? 1 : 2) * SWING * Maths.rnd(.8, 1.2);
				soundSwing(scene, swings++ % 2 == 0 ? -.35 : .35, swings <= PATIENCE ? 1 : .6);
			}
		}
		met = mob;
	}

	/** Three links stir where the chain turns, and the rest of it drags after them. */
	private void soundSwing(Scene scene, double aside, double loud) {
		scene.sound(hanging(scene, aside), Clip.CHAINMAIL, .6 * loud, Maths.rnd(.7, .8));
		double second = 0;
		for (int i = 0; i < 3; i++) {
			double volume = (.45 - .1 * i) * loud;
			later(scene, second, () -> {
				if (!thrown) {
					scene.sound(hanging(scene, aside), Clip.LINK, volume, Maths.rnd(.8, .92));
				}
			});
			second += Maths.rnd(.05, .13);
		}
	}

	/** Below the hand that holds the chain, so far aside. */
	private static Vec3 hanging(Scene scene, double aside) {
		return scene.me().before(-.3 + aside, -.6, -.7);
	}

	/**
	 * On top of the plugin's trident: the coil jerks loose, and link after link rattles out of the hand, close upon each
	 * other and along the whole chain, for exactly as long as the hook flies.
	 */
	private void soundThrow(Scene scene) {
		rest();
		Vec3 hand = scene.me().chest();
		scene.sound(hand, Clip.CHAIN, .7, .75);
		scene.sound(hand, Clip.CAST, .45, .6);
		running.add(scene.sound(hand, Clip.CRANK, .9, clamp(CRANKING / flight, .9, 1.9)));
		int links = links(flight, OUT_STEP);
		for (int i = 0; i < links; i++) {
			double u = (i + Maths.rnd(0, .5)) / links;
			Vec3 from = i % 2 == 0 ? hand : mix(hand, target, u);
			later(scene, flight * u, () -> {
				if (!caught) {
					scene.sound(from, Clip.LINK, Maths.rnd(.6, .9), Maths.rnd(.97, 1.13));
				}
			});
		}
		later(scene, flight, () -> {
			if (!caught) {
				rest();
			}
		});
	}

	/**
	 * On top of the plugin's chain: the hook drives into stone, of which crumbs fall, or through armour into flesh. Then the
	 * chain is taut with a jerk at the hand.
	 */
	private void soundBite(Scene scene) {
		rest();
		if (landed) {
			return;
		}
		if (mob < 0) {
			scene.sound(target, Clip.IRON_HIT, .45, .7);
			scene.sound(target, Clip.TRIDENT_GROUND, 1, .75);
			later(scene, .06, () -> scene.sound(target, Clip.DRIPSTONE, .9, Maths.rnd(.7, .8)));
			later(scene, .17, () -> scene.sound(target, Clip.GRAVEL, .35, Maths.rnd(.85, .95)));
		} else {
			scene.sound(target, Clip.PIERCE, 1, .75);
			scene.sound(target, Clip.KNOCK, .7, .7);
			scene.sound(target, Clip.TRIDENT_GROUND, .4, .85);
		}
		later(scene, TAUT, () -> {
			scene.sound(scene.me().chest(), Clip.SPAWNER, .7, .6);
			scene.sound(scene.me().chest(), Clip.STRONG_HIT, .45, .6);
		});
		// A boss is not pulled.
		if (move > 0) {
			later(scene, CATCH, () -> soundPull(scene));
		}
	}

	/**
	 * A winch hauls for as long as the pull takes. Its pawl falls once for each part of the way, so it is as slow at both
	 * ends as what it pulls. A mob is dragged over the ground; the player flies, and air rushes past.
	 */
	private void soundPull(Scene scene) {
		Vec3 hand = scene.me().chest();
		Vec3 winch = mob < 0 ? mix(hand, target, .5) : hand;
		running.add(scene.sound(winch, Clip.CRANK, .9, clamp(CRANKING / move, .6, 1.5)));
		running.add(scene.sound(winch, Clip.GRIND, .3, .55));
		if (mob < 0) {
			running.add(scene.sound(target, Clip.RIPTIDE, .6, .7).glide(1.1, move));
		}
		int links = links(move, IN_STEP);
		for (int i = 0; i < links; i++) {
			// When so much of the way is done: ease, the other way round.
			double when = .5 - Math.sin(Math.asin(1 - 2.0 * i / links) / 3);
			boolean drag = i % 3 == 0;
			later(scene, move * when, () -> {
				scene.sound(scene.me().chest(), Clip.SPAWNER, Maths.rnd(.35, .45), Maths.rnd(.68, .76));
				Body body = drag && mob >= 0 ? scene.body(mob) : null;
				if (body != null) {
					scene.sound(body.floor(), Clip.GRAVEL, .5, Maths.rnd(.65, .75));
				}
			});
		}
	}

	/**
	 * On top of the plugin's chain: whatever was pulled slams down, or against the wall, in its iron, and the slack chain
	 * drops in a heap. If nothing was, only the chain falls.
	 */
	private void soundEnd(Scene scene) {
		rest();
		Vec3 hand = scene.me().chest();
		scene.sound(hand, Clip.CHAINMAIL, 1, .55);
		if (!landed) {
			scene.sound(hand, Clip.CHAIN, .7, .65);
			return;
		}
		scene.sound(hand, Clip.COINS, .8, .6);
		Body body = mob < 0 ? null : scene.body(mob);
		if (body != null) {
			scene.sound(body.floor(), Clip.RAVAGER_STEP, .7, .6);
			scene.sound(body.floor(), Clip.IRON_HIT, .3, .6);
			scene.sound(body.floor(), Clip.BASALT, .6, .7);
		} else {
			scene.sound(scene.me().floor(), Clip.RAVAGER_STEP, .6, .8);
			scene.sound(scene.me().chest(), Clip.IRON_HIT, .35, .75);
		}
	}

	/** Lets go of what is only heard while the chain runs. */
	private void rest() {
		running.forEach(Voice::fade);
		running.clear();
	}

	/** After so many seconds, if it is still going on then. */
	private void later(Scene scene, double seconds, Runnable what) {
		scene.cue(seconds, () -> {
			if (!silent && !stopped) {
				what.run();
			}
		});
	}

	/** How many links go by in so many seconds. */
	private static int links(double seconds, double step) {
		return Math.clamp(Math.round(seconds / step), 2, MOST_LINKS);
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
