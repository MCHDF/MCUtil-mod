package io.github.mchdf.mcutil.client.weapon;

import static io.github.mchdf.mcutil.client.fx.Maths.TAU;
import static io.github.mchdf.mcutil.client.fx.Maths.clamp;
import static io.github.mchdf.mcutil.client.fx.Maths.lerp;
import static io.github.mchdf.mcutil.client.fx.Maths.out3;

import io.github.mchdf.mcutil.client.fx.Draw;
import io.github.mchdf.mcutil.client.fx.Light;
import io.github.mchdf.mcutil.client.fx.Marked;
import io.github.mchdf.mcutil.client.fx.Post;
import io.github.mchdf.mcutil.client.fx.Scene;
import io.github.mchdf.mcutil.client.fx.Style;
import io.github.mchdf.mcutil.client.gui.View;
import io.github.mchdf.mcutil.client.pixel.Pixels;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4d;

/** A resonance cannon being charged: five shards circle before the eyes and draw together until it is ready. */
final class CannonCharge implements Marked {
	/** How long somebody's cannon takes, and after that until 과충전 has given all it can; 0 without that power-up. */
	private record Need(double seconds, double over) {
	}

	private static final Map<Integer, Need> NEEDS = new HashMap<>();
	private static final String SHARD = "minecraft:textures/item/echo_shard.png";
	private static final int SHARDS = 5;
	private static final int GAUGE = 0x7FF2FF;
	private static final int TAIL = 8;
	private static final double AWAY = 1.35;
	private static final double FLASH = .4;
	private static final double FIZZLE = .2;
	private final Weapon weapon;
	private double held;
	private double spin;
	/** How long ago it was let go too early, or less than 0. */
	private double gone = -1;

	CannonCharge(Weapon weapon) {
		this.weapon = weapon;
	}

	/** The server says how long this player's cannon takes; cards and blessings make it quicker than its tier alone. */
	static void need(int who, double seconds, double over) {
		NEEDS.put(who, new Need(seconds, over));
	}

	static void clear() {
		NEEDS.clear();
	}

	private Need need(int who) {
		Need need = NEEDS.get(who);
		return need != null ? need : new Need(1.25 - .05 * (weapon.tier() - 1), 0);
	}

	@Override
	public boolean step(Scene scene, double dt) {
		if (gone >= 0) {
			gone += dt;
			return gone < FIZZLE;
		}
		double now = Using.seconds(scene.me().id(), weapon);
		Need need = need(scene.me().id());
		if (now < 0) {
			gone = 0;
			return held < need.seconds;
		}
		held = now;
		spin += dt * (3.6 + 9 * clamp(held / need.seconds) + 6 * over(need));
		return true;
	}

	/** How far into 과충전 it is held, from 0 to 1. */
	private double over(Need need) {
		return need.over > 0 ? clamp((held - need.seconds) / need.over) : 0;
	}

	@Override
	public void draw(Scene scene, Draw d, Post post) {
		Need need = need(scene.me().id());
		double p = clamp(held / need.seconds);
		double over = over(need);
		double out = Math.max(0, gone / FIZZLE);
		boolean ready = p >= 1;
		double radius = lerp(.62, .25, p) * (1 + out * .7);
		double size = (.10 + .07 * p + (ready ? .04 : 0) + .04 * over) * (1 - out);
		Light wash = Hues.WAVE.mix(Hues.WHITE, .35 * over).fade(.18 + (ready ? .3 : 0) + .1 * over);
		for (int i = 0; i < SHARDS; i++) {
			double h = spin + i * TAU / SHARDS;
			Matrix4d m = d.viewSpace().translate(Math.cos(h) * radius, Math.sin(h) * radius - .05, -AWAY)
					.rotateZ(h * 1.4).rotateY(spin * 1.7 + i).scale(size);
			d.sprite(SHARD, m, 1.2 + p, wash, 0);
			drawTail(d, h, radius, p, out);
		}
		Vec3 middle = d.view(0, -.05, -1.4);
		d.over().glow(middle, .05 + .16 * p * p + .05 * over, Hues.WAVE.fade(.5 * p * (1 - out)), p);
		flash(d, middle, (held - need.seconds) / FLASH, Hues.WAVE);
		if (need.over > 0) {
			flash(d, middle, (held - need.seconds - need.over) / FLASH, Hues.WHITE);
		}
		d.lamp(middle, 3, Hues.WAVE.times(.35 * p));
	}

	private static void drawTail(Draw d, double h, double radius, double p, double out) {
		List<Vec3> points = new ArrayList<>(TAIL + 1);
		for (int i = 0; i <= TAIL; i++) {
			double a = h - i * .10 * (.5 + p);
			points.add(d.view(Math.cos(a) * radius, Math.sin(a) * radius - .05, -AWAY));
		}
		d.over().ribbon(points, v -> .022 * (1 - v) * (1 - out), v -> Hues.WAVE.fade((1 - v) * .55 * p), Style.STREAK, 0, 0, 0);
	}

	/** A ring that opens once, when there is enough of something. */
	private static void flash(Draw d, Vec3 at, double u, Light c) {
		if (u > 0 && u < 1) {
			d.over().flat(at, .25 + .5 * out3(u), c.fade(1 - u), Style.WAVE, .86, .08, 2, d.right(), d.up());
		}
	}

	@Override
	public void marks(Scene scene, View view, Pixels px) {
		if (gone < 0) {
			Using.gauge(view, px, clamp(held / need(scene.me().id()).seconds), GAUGE);
		}
	}
}
