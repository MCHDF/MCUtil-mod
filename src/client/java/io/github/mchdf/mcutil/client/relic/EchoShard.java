package io.github.mchdf.mcutil.client.relic;

import static io.github.mchdf.mcutil.client.fx.Maths.clamp;
import static io.github.mchdf.mcutil.client.fx.Maths.ramp;

import io.github.mchdf.mcutil.client.fx.Body;
import io.github.mchdf.mcutil.client.fx.Draw;
import io.github.mchdf.mcutil.client.fx.Effects;
import io.github.mchdf.mcutil.client.fx.Light;
import io.github.mchdf.mcutil.client.fx.Maths;
import io.github.mchdf.mcutil.client.fx.Post;
import io.github.mchdf.mcutil.client.fx.Scene;
import io.github.mchdf.mcutil.net.Wire;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.world.phys.Vec3;

/**
 * 메아리 조각: sound drawn on the world. Waves run over floor and walls, and every mob they have touched shows as light,
 * behind pillars too, and rings on with all the others.
 *
 * <p>{@code use} says from where and how fast the wave runs and how often the mobs ring; {@code heard} whom it has just
 * touched; {@code ring} who rings now.
 */
final class EchoShard extends Fading {
	private static final Light CYAN = Light.of(0x37E6F5, 2.6);
	/** Two more waves follow the first after these seconds. */
	private static final double[] WAVES = {0, .32, .64};
	private static final double FARTHEST = 34;
	/** How long a ring glows. */
	private static final double RING = .75;
	/** How long the light takes to leave the mobs after the last ring. */
	private static final double LEAVING = .8;
	/** A ring this late will not come: nobody is left who could. */
	private static final double LATE = .5;

	private final Vec3 from;
	private final double speed;
	private final double gap;
	private final int times;
	private final Set<Integer> heard = new LinkedHashSet<>();
	private final List<Integer> touched = new ArrayList<>();
	private boolean ringing;
	private int rings;
	/** Seconds since the last ring. */
	private double rung = RING;

	private EchoShard(List<Double> n) {
		from = new Vec3(n.get(0), n.get(1), n.get(2));
		speed = n.get(3);
		gap = n.get(5);
		times = n.get(6).intValue();
	}

	static void hear(Wire.RelicFx message) {
		switch (message.act()) {
			case "use" -> Effects.start(new EchoShard(message.n()), message.who());
			case "heard" -> {
				EchoShard echo = Effects.find(EchoShard.class, message.who());
				if (echo != null) {
					echo.touched.addAll(message.mobs());
				}
			}
			case "ring" -> {
				EchoShard echo = Effects.find(EchoShard.class, message.who());
				if (echo != null) {
					echo.ring(message.n().getFirst().intValue(), message.mobs());
				}
			}
			case "end" -> cut(EchoShard.class, message.who());
			default -> {
			}
		}
	}

	private void ring(int count, List<Integer> mobs) {
		rings = count;
		ringing = true;
		heard.clear();
		heard.addAll(mobs);
	}

	@Override
	void begin(Scene scene) {
		scene.call("echo_shard", CYAN);
		scene.shake(.35);
	}

	@Override
	boolean go(Scene scene, double dt) {
		Vec3 side = scene.me().side();
		for (int id : touched) {
			Body mob = scene.body(id);
			if (mob != null) {
				heard.add(id);
				Blows.strike(scene, mob, CYAN, null);
				scene.wave(mob.chest(), 1.6, CYAN).life(.5).plane(side, Maths.UP);
			}
		}
		touched.clear();
		rung += dt;
		if (ringing) {
			ringing = false;
			rung = 0;
			for (int id : heard) {
				Body mob = scene.body(id);
				if (mob != null) {
					Blows.strike(scene, mob, CYAN, null);
					scene.wave(mob.chest(), 1.3, CYAN.times(.6)).life(.6).thick(.06).plane(side, Maths.UP);
					scene.wave(mob.floor(), 1.4, CYAN.times(.6)).life(.7);
				}
			}
		}
		if (rings < times && scene.t > gap * (rings + 1) + LATE) {
			rings++;
			heard.clear();
		}
		return scene.t < gap * times + LEAVING;
	}

	@Override
	public void draw(Scene scene, Draw d, Post post) {
		double t = scene.t;
		double k = (1 - ramp(t, 0, 2.4)) * there;
		for (double after : WAVES) {
			double r = (t - after) * speed;
			if (r < FARTHEST) {
				post.scan(from, r, CYAN.times(.55 * there));
			}
		}
		if (t < .5) {
			post.ripple(t * 2, .05 * (1 - t * 2));
		}
		post.tint(.55, .92, 1.15, .75 * k + .25 * (1 - ramp(t, 4, 5)) * there);
		post.chroma(.010 * k);
		d.lamp(from, 9, CYAN.times(.8 * k));
		drawHeard(scene, d);
	}

	private void drawHeard(Scene scene, Draw d) {
		double last = gap * times;
		double left = (1 - ramp(scene.t, last, last + LEAVING)) * there;
		double u = clamp(rung / RING);
		// The glow swells before it rings.
		double next = rings < times ? Math.pow(clamp(scene.t / gap - rings), 4) : 0;
		Light c = CYAN.fade((.30 + .22 * next + .20 * (1 - u) * (1 - u)) * left);
		for (int id : heard) {
			Body mob = scene.body(id);
			if (mob != null && mob.alive()) {
				d.through().aura(id, c, .1 + .10 * (1 - u) * u * 4, .9);
				if (u < 1) {
					d.lamp(mob.chest(), 3.5, CYAN.times(.22 * (1 - u) * left));
				}
			}
		}
	}
}
