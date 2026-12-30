package io.github.mchdf.mcutil.client.relic;

import static io.github.mchdf.mcutil.client.fx.Maths.TAU;
import static io.github.mchdf.mcutil.client.fx.Maths.clamp;
import static io.github.mchdf.mcutil.client.fx.Maths.ramp;
import static io.github.mchdf.mcutil.client.fx.Maths.rnd;

import io.github.mchdf.mcutil.client.fx.Body;
import io.github.mchdf.mcutil.client.fx.Draw;
import io.github.mchdf.mcutil.client.fx.Effects;
import io.github.mchdf.mcutil.client.fx.Ground;
import io.github.mchdf.mcutil.client.fx.Light;
import io.github.mchdf.mcutil.client.fx.Maths;
import io.github.mchdf.mcutil.client.fx.Post;
import io.github.mchdf.mcutil.client.fx.Scene;
import io.github.mchdf.mcutil.client.sound.Clip;
import io.github.mchdf.mcutil.client.sound.Sounds;
import io.github.mchdf.mcutil.net.Wire;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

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

	/** Where the wave is heard to meet the walls: ahead, and behind to both sides. */
	private static final double[] WAYS = {0, TAU / 3, -TAU / 3};
	/** A wall farther away than this is not heard. */
	private static final double WALL = 16;
	/** The echo comes back as if from a wall no nearer and no farther than this. */
	private static final double ECHO_FROM = 6;
	private static final double ECHO_TO = 10;
	/** At its own pitch, how long {@link Clip#CREAKING_TWITCH} creaks until it snaps, and the pitch it has here. */
	private static final double TWITCHING = 2.23;
	private static final double CREAK = 1.3;
	/** Mobs are heard from no farther away than this, or their small sounds would be lost. */
	private static final double NEAR = 10;
	/** So many mobs at most are heard at a time. */
	private static final int VOICES = 3;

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
		Sounds.instead(SoundEvents.AMETHYST_BLOCK_RESONATE);
		rings = count;
		ringing = true;
		heard.clear();
		heard.addAll(mobs);
	}

	@Override
	void begin(Scene scene) {
		scene.call("echo_shard", CYAN);
		scene.shake(.35);
		soundScan(scene);
	}

	/**
	 * The shard cracks and the plugin's sonic boom leaves it. It thuds dully against every wall as the wave gets there, and
	 * comes back once, duller still. Later the bodies it has found creak under the strain until each ring.
	 */
	private void soundScan(Scene scene) {
		scene.sound(from, Clip.CRACK, .5, .8);
		scene.sound(from, Clip.SCULK, 1, .6);
		for (double way : WAYS) {
			Vec3 out = Maths.look(scene.me().yaw() + way, 0);
			double away = Ground.free(from, out, WALL);
			Vec3 wall = Maths.add(from, out, away);
			if (away < WALL) {
				later(scene, away / speed, () -> scene.sound(wall, Clip.SMASH_AIR, .4, rnd(.5, .6)));
			}
			if (way == 0) {
				later(scene, 2 * clamp(away, ECHO_FROM, ECHO_TO) / speed, () -> scene.sound(wall, Clip.SONIC_BOOM, .18, .6));
			}
		}
		for (int i = 1; i <= times; i++) {
			later(scene, gap * i - TWITCHING / CREAK, () -> {
				Body mob = firstHeard(scene);
				if (mob != null) {
					scene.sound(near(scene, mob.chest()), Clip.CREAKING_TWITCH, .22, CREAK);
				}
			});
		}
	}

	/** Whatever the wave finds answers with one dry crackle, softer the more there are. The very first also clicks like a sculk sensor. */
	private void soundHeard(Scene scene, Body mob) {
		Vec3 at = near(scene, mob.chest());
		if (heard.size() == 1) {
			scene.sound(at, Clip.SCULK_CLICK, .45, .65);
		}
		scene.sound(at, Clip.EGG_BREAK, Math.max(.22, .5 - .04 * heard.size()), rnd(.83, .97));
		scene.sound(at, Clip.SCULK, 1, rnd(.97, 1.13));
	}

	/** Something cracks deep inside the bodies, with a dull thump, the same every time. After the last ring the sculk lets go of them. */
	private void soundRing(Scene scene) {
		int voices = 0;
		double wait = 0;
		for (int id : heard) {
			Body mob = scene.body(id);
			if (mob == null) {
				continue;
			}
			Vec3 at = near(scene, mob.chest());
			double loud = .45 - .11 * voices;
			later(scene, scene.t + wait, () -> scene.sound(at, Clip.KNOCK, loud, rnd(.52, .58)));
			if (voices == 0) {
				scene.sound(at, Clip.CRACK, .3, rnd(.61, .69));
				if (rings == times) {
					scene.sound(at, Clip.SCULK, 1, .5);
				}
			}
			if (++voices == VOICES) {
				return;
			}
			wait += rnd(.03, .09);
		}
	}

	/** One of the mobs the wave has found, if any of them is still there. */
	private @Nullable Body firstHeard(Scene scene) {
		for (int id : heard) {
			Body mob = scene.body(id);
			if (mob != null && mob.alive()) {
				return mob;
			}
		}
		return null;
	}

	/** This place, or if it is too far away for a small sound, the one on the way there that is {@link #NEAR} enough. */
	private static Vec3 near(Scene scene, Vec3 at) {
		Vec3 me = scene.me().chest();
		return Maths.mix(me, at, Math.min(1, NEAR / Math.max(NEAR, me.distanceTo(at))));
	}

	/** At this second of the scan, if it has not been cut short by then. */
	private void later(Scene scene, double second, Runnable what) {
		scene.cue(second - scene.t, () -> {
			if (there == 1) {
				what.run();
			}
		});
	}

	@Override
	boolean go(Scene scene, double dt) {
		Vec3 side = scene.me().side();
		int voices = 0;
		for (int id : touched) {
			Body mob = scene.body(id);
			if (mob != null) {
				if (heard.add(id) && voices++ < VOICES) {
					soundHeard(scene, mob);
				}
				Blows.strike(scene, mob, CYAN, null);
				scene.wave(mob.chest(), 1.6, CYAN).life(.5).plane(side, Maths.UP);
			}
		}
		touched.clear();
		rung += dt;
		if (ringing) {
			ringing = false;
			rung = 0;
			soundRing(scene);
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
