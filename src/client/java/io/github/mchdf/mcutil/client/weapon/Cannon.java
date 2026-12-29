package io.github.mchdf.mcutil.client.weapon;

import static io.github.mchdf.mcutil.client.fx.Maths.add;
import static io.github.mchdf.mcutil.client.fx.Maths.out3;

import io.github.mchdf.mcutil.client.fx.Body;
import io.github.mchdf.mcutil.client.fx.Draw;
import io.github.mchdf.mcutil.client.fx.Light;
import io.github.mchdf.mcutil.client.fx.Maths;
import io.github.mchdf.mcutil.client.fx.Post;
import io.github.mchdf.mcutil.client.fx.Scene;
import io.github.mchdf.mcutil.client.fx.Style;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;

/** 공명포: a wave of sound along a line, and half a second later its smaller, violet echo. */
final class Cannon {
	/** Blocks a second. */
	private static final double SPEED = 60;
	private static final double LIFE = .6;

	private Cannon() {
	}

	/** {@code over} is how far into 과충전 the shot was held, from 0 to 1. */
	static void fire(Strike strike, Weapon weapon, Vec3 end, boolean echo, double over) {
		Scene scene = strike.scene();
		Vec3 from = Aim.muzzle(scene.me());
		Light c = echo ? Hues.ECHO : Hues.WAVE;
		strike.show(LIFE, new Beam(from, end, weapon.force(), c, echo, over, seenByOwner(scene), Maths.rnd(0, 9)));
		scene.burst(end, echo ? 8 : 16, Pieces.drops(c).life(.5).gravity(2));
		if (!echo) {
			scene.shake(.2);
		}
	}

	/** Whether the picture is what the one who fires sees with their own eyes. Only then does the wave bend all of it. */
	private static boolean seenByOwner(Scene scene) {
		return scene.own() && Minecraft.getInstance().options.getCameraType().isFirstPerson();
	}

	/** The wave needs a moment to reach the mob. */
	static void hit(Strike strike, Weapon weapon, Body mob, Vec3 direction, boolean echo) {
		Scene scene = strike.scene();
		Light c = echo ? Hues.ECHO : Hues.WAVE;
		scene.later(mob.chest().distanceTo(scene.me().eye()) / SPEED, () -> {
			Hits.land(strike, weapon, mob, direction, c);
			Pieces.ring(scene, mob.chest(), direction, echo ? .7 : 1, c);
		});
	}

	/** A bright line, and rings that open one after another along it. */
	private record Beam(Vec3 from, Vec3 to, double k, Light c, boolean echo, double over, boolean own, double seed) implements Strike.Look {
		private static final int STEPS = 16;
		private static final int MOST_RINGS = 10;
		private static final double FIRST_RING = .9;
		private static final double SPACING = 1.12;

		@Override
		public void draw(Draw d, Post post, double u) {
			double age = u * LIFE;
			double left = 1 - u;
			double length = from.distanceTo(to);
			double far = Math.min(length, age * SPEED);
			double s = echo ? .62 : 1 + .25 * over;
			Vec3 way = Maths.unit(to.subtract(from));
			List<Vec3> points = new ArrayList<>(STEPS + 1);
			for (int i = 0; i <= STEPS; i++) {
				points.add(add(from, way, far * i / STEPS));
			}
			d.ribbon(points, (.20 + .10 * k) * s * (.35 + .65 * left), c.fade(left * .75), Style.LIGHTNING, 5, .30, seed);
			d.ribbon(points, .055 * s * left, Hues.WHITE.fade(left * (echo ? .7 : 1.2)), Style.ENERGY, 3, 9, 4);
			drawRings(d, way, age, length, far, s);
			d.lamp(add(from, way, 2), 5, c.times(left * .6));
			d.lamp(add(from, way, far), 4, c.times(left * .6));
			if (own && !echo && age < .25) {
				post.shock(d.view(0, 0, -1), age * 3.08, .05 * (1 - age * 4));
			}
		}

		private void drawRings(Draw d, Vec3 way, double age, double length, double far, double s) {
			Vec3[] plane = Maths.across(way);
			double spacing = Math.max(SPACING, (length - FIRST_RING) / (MOST_RINGS - 1));
			for (int i = 0; i < MOST_RINGS; i++) {
				double l = FIRST_RING + i * spacing;
				double a = (age - l / SPEED - i * .012) / .42;
				if (l <= far && a > 0 && a < 1) {
					double radius = (.34 + .05 * i + .14 * k) * s * (.45 + .75 * out3(a));
					Light ring = i < 3 ? c.mix(Hues.WHITE, .4 * over) : c;
					d.flat(add(from, way, l), radius, ring.fade((1 - a) * 1.1), Style.WAVE, .82, .10, i, plane[0], plane[1]);
				}
			}
		}
	}
}
