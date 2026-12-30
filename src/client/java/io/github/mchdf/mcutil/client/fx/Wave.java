package io.github.mchdf.mcutil.client.fx;

import net.minecraft.world.phys.Vec3;

/** A ring of light racing outwards, along the ground unless it is turned; see {@link Scene#wave}. */
public final class Wave {
	private static final double CRACK_LIFE = 2.2;
	private final Vec3 at;
	private final double radius;
	private final Light color;
	private final double seed = Maths.rnd(0, 20);
	private double life = .7;
	private double thick = .10;
	private double bend;
	private double crack;
	private Vec3 x = Draw.EAST;
	private Vec3 y = Draw.NORTH;
	private double age;

	Wave(Vec3 at, double radius, Light color) {
		this.at = at;
		this.radius = radius;
		this.color = color;
	}

	public Wave life(double seconds) {
		this.life = seconds;
		return this;
	}

	public Wave thick(double thick) {
		this.thick = thick;
		return this;
	}

	/** Bends the picture at its edge: .02 slightly, .1 strongly. */
	public Wave bend(double bend) {
		this.bend = bend;
		return this;
	}

	/** Leaves glowing cracks this wide in the ground, or in whatever wall it has been turned to. */
	public Wave crack(double radius) {
		this.crack = radius;
		return this;
	}

	/** Turns it into the plane of these two directions. */
	public Wave plane(Vec3 x, Vec3 y) {
		this.x = x;
		this.y = y;
		return this;
	}

	/** Turns it to face along d. */
	public Wave facing(Vec3 d) {
		Vec3[] plane = Maths.across(d);
		return plane(plane[0], plane[1]);
	}

	/** Moves it on and says whether there is still something of it. */
	boolean step(double dt) {
		age += dt;
		return age < (crack > 0 ? Math.max(CRACK_LIFE, life) : life);
	}

	void draw(Draw d, Post post) {
		double u = Maths.clamp(age / life);
		double e = Maths.out3(u);
		if (u < 1) {
			d.flat(at, radius * 1.06, color.fade(1 - u), Style.WAVE, .94 * e, thick * (1.2 - e * .6), seed, x, y);
			post.shock(at, e * radius, bend * (1 - u));
			d.lamp(at.add(0, .6, 0), radius * 1.3, color.times((1 - u) * .9));
		}
		if (crack > 0) {
			d.flat(at.add(0, .012, 0), crack, color.fade(1), Style.CRACK, 1.15 * Maths.out3(age / .3), Maths.clamp(1 - age / CRACK_LIFE) * 1.5, seed, x, y);
		}
	}
}
