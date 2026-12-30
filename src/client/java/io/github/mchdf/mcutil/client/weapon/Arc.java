package io.github.mchdf.mcutil.client.weapon;

import static io.github.mchdf.mcutil.client.fx.Maths.clamp;
import static io.github.mchdf.mcutil.client.fx.Maths.ease;
import static io.github.mchdf.mcutil.client.fx.Maths.lerp;
import static io.github.mchdf.mcutil.client.fx.Maths.out3;
import static io.github.mchdf.mcutil.client.fx.Maths.ramp;

import io.github.mchdf.mcutil.client.fx.Draw;
import io.github.mchdf.mcutil.client.fx.Light;
import io.github.mchdf.mcutil.client.fx.Maths;
import io.github.mchdf.mcutil.client.fx.Post;
import io.github.mchdf.mcutil.client.fx.Style;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.phys.Vec3;

/**
 * An arc of light that follows the edge of a blade before the eyes.
 *
 * @param side 1 if it comes from the right, -1 from the left
 * @param tilt how far it is turned, in radians
 * @param reach how far out it passes
 * @param core how bright its white middle is
 */
record Arc(Light c, int side, double tilt, double reach, double wide, double core, double seed) implements Strike.Look {
	private static final int STEPS = 26;

	Arc(Light c, int side, double tilt, double reach, double wide, double core) {
		this(c, side, tilt, reach, wide, core, Maths.rnd(0, 20));
	}

	@Override
	public void draw(Draw d, Post post, double u) {
		double head = out3(u * 1.7) * 1.15;
		double left = 1 - u;
		double cos = Math.cos(tilt);
		double sin = Math.sin(tilt);
		List<Vec3> points = new ArrayList<>(STEPS + 1);
		for (int i = 0; i <= STEPS; i++) {
			double v = (double) i / STEPS;
			double h = lerp(-.45, 1.05, v) * 1.9;
			double x = side * Math.cos(h + .3) * .95 * reach;
			double y = Math.sin(h - .45) * .56 * reach - .05;
			points.add(d.view(x * cos - y * sin, x * sin + y * cos, -1.55 - .35 * Math.sin(v * Math.PI)));
		}
		Light middle = c.mix(Hues.WHITE, .6).fade(left * core);
		d.over().ribbon(points, v -> .17 * wide * Math.sin(clamp(v * .94 + .03) * Math.PI) * body(v, head, u),
				v -> c.fade(left * 1.15 * clamp(v * 2)), Style.SWEEP, 7, u * .7, seed);
		d.over().ribbon(points, v -> .018 * wide * body(v, head, u), v -> middle, Style.STREAK, 0, 0, 0);
		d.lamp(d.view(0, 0, -1.8), 4.5, c.times(.35 * left * wide));
	}

	/** How much of the arc is there at v while its head has come this far. */
	private static double body(double v, double head, double u) {
		return clamp((head - v) * 9) * ease(ramp(v, head - .75, head)) * (1 - u * .4);
	}
}
