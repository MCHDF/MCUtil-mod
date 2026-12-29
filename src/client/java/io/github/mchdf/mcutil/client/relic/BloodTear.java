package io.github.mchdf.mcutil.client.relic;

import static io.github.mchdf.mcutil.client.fx.Maths.add;
import static io.github.mchdf.mcutil.client.fx.Maths.ease;
import static io.github.mchdf.mcutil.client.fx.Maths.lerp;
import static io.github.mchdf.mcutil.client.fx.Maths.rnd;

import io.github.mchdf.mcutil.client.fx.Burst;
import io.github.mchdf.mcutil.client.fx.Draw;
import io.github.mchdf.mcutil.client.fx.Effects;
import io.github.mchdf.mcutil.client.fx.Light;
import io.github.mchdf.mcutil.client.fx.Post;
import io.github.mchdf.mcutil.client.fx.Scene;
import io.github.mchdf.mcutil.client.fx.Style;
import io.github.mchdf.mcutil.net.Wire;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import net.minecraft.world.phys.Vec3;

/**
 * 핏빛 눈물: what is cut out of a mob flows back to the player as streams of blood.
 *
 * <p>{@code use} says for how long; {@code flow} from which place blood comes just now.
 */
final class BloodTear extends Fading {
	private static final Light RED = Light.of(0xFF1626, 3.6);
	private static final Light BLOOD = Light.of(0xC4001C, 3);
	private static final Light HAND = Light.rgb(1.6, .05, .10);
	/** A weapon that hits many at once does not need more streams than these. */
	private static final int MOST = 36;

	private final double lasting;
	private final List<Vec3> wounds = new ArrayList<>();
	private final Deque<Stream> streams = new ArrayDeque<>();

	private static final class Stream {
		private final Vec3 wound;
		private final double seed = rnd(0, 30);
		/** How far it swings out to the side and upwards on its way. */
		private final double aside = rnd(-.9, .9);
		private final double up = rnd(.2, 1.2);
		private double age;

		private Stream(Vec3 wound, double delay) {
			this.wound = wound;
			age = -delay;
		}

		private void draw(double t, double there, Draw d) {
			if (age < 0) {
				return;
			}
			Vec3 to = d.view(.05, -.62, -.95);
			Vec3 middle = add(add(wound, to, 1).scale(.5), d.right(), aside).add(0, up, 0);
			double head = ease(age / .55);
			double tail = ease((age - .4) / .6);
			List<Vec3> points = new ArrayList<>(21);
			for (int i = 0; i <= 20; i++) {
				double u = lerp(tail, head, i / 20.0);
				double q = 1 - u;
				Vec3 p = add(add(wound.scale(q * q), middle, 2 * q * u), to, u * u);
				double wave = u * 14 + seed + t * 9;
				points.add(p.add(Math.sin(wave) * .04, Math.sin(wave + 1) * .04, Math.sin(wave + 2) * .04));
			}
			d.ribbon(points, u -> .055 * Math.sin(u * Math.PI * .9 + .2), u -> RED.fade(.95 * there), Style.ENERGY, 6, 6, seed);
			d.glow(points.getLast(), .16, RED.fade(.7 * (1 - age) * there));
		}
	}

	private BloodTear(double seconds) {
		lasting = seconds;
	}

	static void hear(Wire.RelicFx message) {
		switch (message.act()) {
			case "use" -> Effects.start(new BloodTear(message.n().getFirst()), message.who());
			case "flow" -> {
				BloodTear tear = Effects.find(BloodTear.class, message.who());
				if (tear != null) {
					List<Double> n = message.n();
					tear.wounds.add(new Vec3(n.get(1), n.get(2), n.get(3)));
				}
			}
			case "end" -> cut(BloodTear.class, message.who());
			default -> {
			}
		}
	}

	@Override
	void begin(Scene scene) {
		scene.call("blood_tear", RED);
		scene.shake(.4);
		scene.wave(scene.me().floor(), 5, RED).bend(.05);
		scene.burst(add(scene.me().eye(), scene.me().look(), 1), 40, Burst.of(RED).speed(3).life(.8).size(.05));
	}

	@Override
	boolean go(Scene scene, double dt) {
		if (scene.struck() && scene.t < lasting) {
			scene.swing(RED, 1.35);
		}
		for (Vec3 wound : wounds) {
			Blows.strike(scene, wound, RED, scene.me().look());
			scene.burst(wound, 22, Burst.of(RED, BLOOD).speed(4).life(.7).gravity(12).size(.06));
			scene.shake(.3);
			for (int i = 0; i < 3; i++) {
				streams.add(new Stream(wound, i * .06));
			}
		}
		wounds.clear();
		while (streams.size() > MOST) {
			streams.removeFirst();
		}
		streams.forEach(stream -> stream.age += dt);
		streams.removeIf(stream -> stream.age >= 1);
		return scene.t < lasting || !streams.isEmpty();
	}

	@Override
	public void draw(Scene scene, Draw d, Post post) {
		double k = Math.clamp((lasting - scene.t) * 1.5, 0, 1) * there;
		if (k > 0) {
			double beat = .5 + .5 * Math.pow(Math.max(0, Math.sin(scene.t * 6.5)), 6);
			post.veins(k * (.65 + .35 * beat));
			post.tint(1.18, .82, .82, .5 * k);
			post.hand(HAND, .55 * k);
			d.lamp(d.view(.4, -.2, -1), 4, RED.times(.28 * k));
		}
		for (Stream stream : streams) {
			stream.draw(scene.t, there, d);
		}
	}
}
