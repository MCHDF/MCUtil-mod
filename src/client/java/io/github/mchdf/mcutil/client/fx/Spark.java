package io.github.mchdf.mcutil.client.fx;

import java.util.function.Supplier;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** One spark on its way. */
final class Spark {
	private final Burst.Kind kind;
	private final double life;
	private final double size;
	private final Light color;
	private final double drag;
	private final double gravity;
	private final double dark;
	private final @Nullable Supplier<Vec3> target;
	private final double pull;
	private final double floor;
	private final double seed = Maths.rnd(0, 9);
	private double x;
	private double y;
	private double z;
	private double vx;
	private double vy;
	private double vz;
	private double age;

	Spark(Burst.Kind kind, Vec3 at, Vec3 v, double life, double size, Light color, double drag, double gravity, double dark,
			@Nullable Supplier<Vec3> target, double pull, double floor) {
		this.kind = kind;
		this.life = life;
		this.size = size;
		this.color = color;
		this.drag = drag;
		this.gravity = gravity;
		this.dark = dark;
		this.target = target;
		this.pull = pull;
		this.floor = floor + .03;
		x = at.x;
		y = at.y;
		z = at.z;
		vx = v.x;
		vy = v.y;
		vz = v.z;
	}

	/** Moves it on and says whether it still burns. */
	boolean step(double dt) {
		age += dt;
		double keep = Math.exp(-dt * drag);
		if (target != null) {
			Vec3 to = target.get();
			double dx = to.x - x;
			double dy = to.y - y;
			double dz = to.z - z;
			double far = Math.sqrt(dx * dx + dy * dy + dz * dz);
			if (far < .35) {
				return false;
			}
			double k = dt * pull / far;
			vx += dx * k;
			vy += dy * k;
			vz += dz * k;
		}
		vx *= keep;
		vy = (vy - gravity * dt) * keep;
		vz *= keep;
		x += vx * dt;
		y += vy * dt;
		z += vz * dt;
		if (y < floor && gravity > 0) {
			y = floor;
			vy *= -.35;
		}
		return age < life;
	}

	void draw(Draw d, boolean still) {
		double u = age / life;
		double k = (1 - u) * Math.min(1, u * 12 + .3);
		switch (kind) {
			case SMOKE -> d.smoke(x, y, z, size * (1 + u * 1.8), color.fade(1), u, dark, seed);
			case GLOW -> d.glow(x, y, z, size * 2.4 * (.4 + .6 * k), color.fade(k), 1);
			case SPARK -> {
				Light c = color.fade(k);
				double v = Math.sqrt(vx * vx + vy * vy + vz * vz);
				if (v > .8 && !still) {
					d.streak(x, y, z, vx / v, vy / v, vz / v, size * .8 + v * .035, size * .55, c);
				}
				d.glow(x, y, z, size * 1.5, c, 1);
			}
		}
	}
}
