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
			return false;
		}
		if (!called) {
			called = true;
			scene.call("chain_hook", EMBER);
		}
		if (!thrown) {
			aim = Aim.of(scene.me(), REACH);
			scene.fov = lerp(scene.fov, 58, Math.min(1, dt * 8));
			return true;
		}
		if (age == 0) {
			scene.shake(.3);
		}
		age += dt;
		if (!caught) {
			return age < flight + SLACK * 4;
		}
		if (held == 0) {
			bite(scene);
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
		return !landed && held < CATCH + move + SLACK;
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
