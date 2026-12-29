package io.github.mchdf.mcutil.client.fx;

import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Supplier;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** How the sparks of one burst are; see {@link Scene#burst}. Each spark varies a little from these numbers. */
public final class Burst {
	/** What a spark looks like. */
	public enum Kind {
		SPARK, SMOKE, GLOW
	}

	private final Light[] colors;
	private Kind kind = Kind.SPARK;
	private double speed = 3;
	private Vec3 drift = Vec3.ZERO;
	private @Nullable Vec3 direction;
	private double wide = .3;
	private double from;
	private double life = .7;
	private double size = .07;
	private double drag = 2;
	private double gravity = 6;
	private double dark;
	private @Nullable Supplier<Vec3> target;
	private double pull;

	private Burst(Light[] colors) {
		this.colors = colors;
	}

	/** Sparks in any of these colours. */
	public static Burst of(Light... colors) {
		return new Burst(colors);
	}

	public Burst kind(Kind kind) {
		this.kind = kind;
		return this;
	}

	/** Blocks a second they fly off with, into all directions. */
	public Burst speed(double speed) {
		this.speed = speed;
		return this;
	}

	/** Blocks a second upwards on top of that. */
	public Burst up(double up) {
		return drift(new Vec3(0, up, 0));
	}

	/** Blocks a second all of them have in common, on top of that. */
	public Burst drift(Vec3 drift) {
		this.drift = drift;
		return this;
	}

	/** Lets them fly into one direction, {@code wide} saying how much they spread. */
	public Burst towards(Vec3 direction, double wide) {
		this.direction = direction;
		this.wide = wide;
		return this;
	}

	/** How far from the middle they begin. */
	public Burst from(double from) {
		this.from = from;
		return this;
	}

	public Burst life(double seconds) {
		this.life = seconds;
		return this;
	}

	public Burst size(double size) {
		this.size = size;
		return this;
	}

	/** How quickly the air stops them. */
	public Burst drag(double drag) {
		this.drag = drag;
		return this;
	}

	/** Blocks a second, every second, downwards; less than 0 lets them rise. */
	public Burst gravity(double gravity) {
		this.gravity = gravity;
		return this;
	}

	/** Only for smoke: how much it hides what is behind it. */
	public Burst dark(double dark) {
		this.dark = dark;
		return this;
	}

	/** Draws them to a place that may move; they end when they reach it. */
	public Burst pull(double strength, Supplier<Vec3> target) {
		this.pull = strength;
		this.target = target;
		return this;
	}

	Spark spark(Vec3 at, double floor) {
		double h = Maths.rnd(0, Maths.TAU);
		double e = Math.asin(Maths.rnd(-1, 1));
		double s = speed * Maths.rnd(.35, 1);
		Vec3 out = new Vec3(Math.cos(e) * Math.cos(h), Math.sin(e), Math.cos(e) * Math.sin(h));
		Vec3 v = direction == null ? out.scale(s) : Maths.add(direction.scale(s), out, s * wide);
		return new Spark(kind, Maths.add(at, out, from), v.add(drift), life * Maths.rnd(.6, 1.2), size * Maths.rnd(.6, 1.3),
				colors[ThreadLocalRandom.current().nextInt(colors.length)], drag, gravity, dark, target, pull, floor);
	}

	boolean falls() {
		return gravity > 0;
	}
}
