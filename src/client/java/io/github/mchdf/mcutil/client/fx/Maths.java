package io.github.mchdf.mcutil.client.fx;

import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.world.phys.Vec3;

/** The small sums the effects are made of, by the names they have in the design. */
public final class Maths {
	public static final double TAU = Math.PI * 2;
	public static final double RAD = Math.PI / 180;
	public static final Vec3 UP = new Vec3(0, 1, 0);

	private Maths() {
	}

	public static double clamp(double x) {
		return clamp(x, 0, 1);
	}

	public static double clamp(double x, double min, double max) {
		return x < min ? min : Math.min(x, max);
	}

	public static double lerp(double a, double b, double t) {
		return a + (b - a) * t;
	}

	/** 0 before a, 1 after b, and straight in between. */
	public static double ramp(double x, double a, double b) {
		return clamp((x - a) / (b - a));
	}

	/** Slow at both ends. */
	public static double ease(double t) {
		double x = clamp(t);
		return x * x * (3 - 2 * x);
	}

	/** Fast at first, then slowing down. */
	public static double out3(double t) {
		return 1 - Math.pow(1 - clamp(t), 3);
	}

	/** A number from 0 to 1 that is always the same for the same n. */
	public static double hash(double n) {
		double x = Math.sin(n * 127.1 + 11.7) * 43758.5453;
		return x - Math.floor(x);
	}

	/** {@link #hash} with soft steps between whole numbers. */
	public static double noise(double x) {
		double i = Math.floor(x);
		double f = x - i;
		return lerp(hash(i), hash(i + 1), f * f * (3 - 2 * f));
	}

	/** Any number from a to b. */
	public static double rnd(double a, double b) {
		return a + ThreadLocalRandom.current().nextDouble() * (b - a);
	}

	/** Whether something that happens this many times a second happens in these {@code dt} seconds. */
	public static boolean chance(double perSecond, double dt) {
		return ThreadLocalRandom.current().nextDouble() < perSecond * dt;
	}

	/** How many of something that happens this many times a second there are in these {@code dt} seconds. */
	public static int count(double perSecond, double dt) {
		double n = perSecond * dt;
		return (int) n + (ThreadLocalRandom.current().nextDouble() < n - Math.floor(n) ? 1 : 0);
	}

	/** a + b·k. */
	public static Vec3 add(Vec3 a, Vec3 b, double k) {
		return new Vec3(a.x + b.x * k, a.y + b.y * k, a.z + b.z * k);
	}

	public static Vec3 mix(Vec3 a, Vec3 b, double t) {
		return new Vec3(lerp(a.x, b.x, t), lerp(a.y, b.y, t), lerp(a.z, b.z, t));
	}

	/** Length 1, or nothing if there was nothing. */
	public static Vec3 unit(Vec3 v) {
		double length = v.length();
		return length < 1e-9 ? Vec3.ZERO : v.scale(1 / length);
	}

	/** Two directions across d and across each other, for rings and arcs that face along d. */
	public static Vec3[] across(Vec3 d) {
		Vec3 x = unit(d.cross(Math.abs(d.y) > .95 ? new Vec3(1, 0, 0) : UP));
		return new Vec3[] {x, unit(x.cross(d))};
	}

	/** Where an eye looks: yaw 0 is north (−z) and grows to the right, pitch grows upwards, both in radians. */
	public static Vec3 look(double yaw, double pitch) {
		return new Vec3(Math.sin(yaw) * Math.cos(pitch), Math.sin(pitch), -Math.cos(yaw) * Math.cos(pitch));
	}
}
