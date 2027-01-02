package io.github.mchdf.mcutil.client.weapon;

import static io.github.mchdf.mcutil.client.fx.Maths.add;
import static io.github.mchdf.mcutil.client.fx.Maths.clamp;
import static io.github.mchdf.mcutil.client.fx.Maths.mix;
import static io.github.mchdf.mcutil.client.fx.Maths.rnd;
import static io.github.mchdf.mcutil.client.fx.Maths.unit;

import io.github.mchdf.mcutil.client.fx.Body;
import io.github.mchdf.mcutil.client.fx.Ground;
import io.github.mchdf.mcutil.client.fx.Scene;
import java.util.ArrayDeque;
import java.util.List;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * One of the {@link Daggers}: where it is, and how it moves between two messages. The plugin reckons with the same
 * speeds (docs/weapons.md), so that each is seen where it strikes.
 */
final class Blade {
	/** Blocks a second on the way out, and how far that goes. */
	private static final double SPEED = 36;
	private static final double REACH = 12;
	/** Blocks a second on the way back when it sets out, and how many more every second. */
	private static final double BACK = 7;
	private static final double FASTER = 34;
	/** This near to its place it is there. */
	private static final double THERE = .5;
	private static final double RISE = 4;
	private static final double GRAVITY = 20;
	/** How long it waits at the end of its way for word of where it falls, before it falls by itself. */
	private static final double PATIENCE = .6;
	/** How deep its tip goes into a wall or the floor. */
	private static final double DEEP = .14;
	/** How far from the middle of a mob its tip ends up at most, in widths of the mob. */
	private static final double INSIDE = .4;
	private static final int OUT = 16;
	private static final double SPACING = .42;
	/** Points of its trail that catch up with it every second once it sticks. */
	private static final double CATCH_UP = 70;

	private enum State {
		HOME, FLYING, FALLING, STUCK, COMING
	}

	/** Something that is to be seen once it has flown so far. */
	private record Due(double far, Runnable what) {
	}

	final int id;
	private final ArrayDeque<Due> due = new ArrayDeque<>();
	private State state = State.HOME;
	/** Seconds since this state began; less than 0 while a dagger called back has yet to come loose. */
	private double age;
	/** How far it has risen into its place, from 0 to 1. */
	private double risen;
	private Vec3 at = Vec3.ZERO;
	private Vec3 way = new Vec3(0, 1, 0);
	private @Nullable Trail trail;
	// Where its flight or fall began.
	private Vec3 from = Vec3.ZERO;
	private Vec3 fromWay = way;
	private double reach;
	// Where its fall ends.
	private Vec3 to = Vec3.ZERO;
	private Vec3 toWay = way;
	private double falling;
	/** The mob it sticks in or -1, and where and how, as that mob was turned then. */
	private int mob = -1;
	private Vec3 inside = Vec3.ZERO;
	private Vec3 insideWay = way;
	private double turned;

	Blade(int id) {
		this.id = id;
	}

	// ---- what the plugin says ----

	/** It is thrown from a place in a direction, and led over there from the hand. */
	void fly(Vec3 hand, Vec3 from, Vec3 way) {
		begin(State.FLYING);
		this.from = from;
		this.way = way;
		at = hand;
		reach = Ground.wall(from, way, REACH);
		trail = new Trail(hand, from, OUT, SPACING);
	}

	/** Does something when it gets to this place on its way; at once if it is not on its way. */
	void reaching(Vec3 place, Runnable what) {
		if (state == State.FLYING) {
			due.add(new Due(place.subtract(from).dot(way), what));
		} else {
			what.run();
		}
	}

	/** Does something when it has gone as far as it goes. */
	void spent(Runnable what) {
		if (state == State.FLYING) {
			due.add(new Due(REACH, what));
		} else {
			what.run();
		}
	}

	/** It sticks in the floor or a wall from now on. */
	void stick(Vec3 place, Vec3 way) {
		begin(State.STUCK);
		at = add(place, way, DEEP);
		this.way = way;
	}

	/** It falls, and sticks there in so many seconds. */
	void fall(Vec3 place, Vec3 way, double seconds) {
		begin(State.FALLING);
		from = at;
		fromWay = this.way;
		to = add(place, way, DEEP);
		toWay = way;
		falling = seconds;
	}

	/** It sticks in a mob and goes along with it, a little askew; if the mob is no more it falls. */
	void stick(Scene scene, int id, Vec3 place, Vec3 way) {
		at = place;
		this.way = way;
		Body body = scene.body(id);
		if (body == null || !body.alive()) {
			drop();
			return;
		}
		begin(State.STUCK);
		mob = id;
		double most = INSIDE * body.width();
		Vec3 in = add(place, way, .1).subtract(body.feet());
		inside = new Vec3(clamp(in.x, -most, most), clamp(in.y, 0, body.height()), clamp(in.z, -most, most));
		insideWay = unit(way.add(rnd(-.45, .45), rnd(-.5, .1), rnd(-.3, .3)));
		turned = scene.turn(body);
		follow(scene);
	}

	/** It comes loose in so many seconds and flies back. */
	void call(double wait) {
		while (!due.isEmpty()) {
			due.removeFirst().what.run();
		}
		int held = mob;
		begin(State.COMING);
		mob = held;
		age = -wait;
	}

	/** It is in its place again. */
	void rest() {
		if (state != State.HOME) {
			begin(State.HOME);
			risen = 0;
			trail = null;
		}
	}

	private void begin(State state) {
		this.state = state;
		age = 0;
		mob = -1;
		due.clear();
	}

	// ---- how it moves ----

	/** Moves on, towards {@code home} if it is on its way there. Returns whether it has just arrived. */
	boolean step(Scene scene, double dt, Vec3 home) {
		age += dt;
		switch (state) {
			case HOME -> risen = Math.min(1, risen + dt * RISE);
			case FLYING -> goOn();
			case FALLING -> {
				double u = clamp(age / Math.max(.05, falling));
				Vec3 p = mix(from, to, u);
				at = new Vec3(p.x, from.y + (to.y - from.y) * u * u, p.z);
				way = unit(mix(fromWay, toWay, u));
				if (u >= 1) {
					begin(State.STUCK);
				}
				shorten(dt);
			}
			case STUCK -> {
				if (mob >= 0) {
					follow(scene);
				}
				shorten(dt);
			}
			case COMING -> {
				if (age >= 0) {
					return come(dt, home);
				}
				if (mob >= 0) {
					follow(scene);
				}
				shorten(dt);
			}
		}
		return false;
	}

	private void goOn() {
		double far = Math.min(reach, age * SPEED);
		trail.to(add(from, way, far));
		at = trail.points().getLast();
		while (!due.isEmpty() && far >= Math.min(reach, due.getFirst().far)) {
			due.removeFirst().what.run();
		}
		if (state == State.FLYING && age > reach / SPEED + PATIENCE) {
			drop();
		}
	}

	private boolean come(double dt, Vec3 home) {
		if (mob >= 0 || trail == null || age <= dt) {
			mob = -1;
			trail = new Trail(at, at, OUT, SPACING);
		}
		Vec3 left = home.subtract(at);
		double far = (BACK + FASTER * age) * dt;
		if (left.length() < Math.max(THERE, far)) {
			rest();
			return true;
		}
		way = unit(left);
		at = add(at, way, far);
		trail.to(at);
		return false;
	}

	/** Goes along with the mob it sticks in. Once that is dead it falls, unless it is about to come loose anyway. */
	private void follow(Scene scene) {
		Body body = scene.body(mob);
		if (body == null || !body.alive()) {
			if (state == State.STUCK) {
				drop();
			}
			mob = -1;
			return;
		}
		double by = scene.turn(body) - turned;
		at = body.feet().add(turn(inside, by));
		way = turn(insideWay, by);
	}

	/** Falls to the floor below it and stays there. */
	private void drop() {
		double floor = Ground.below(at);
		fall(new Vec3(at.x, floor, at.z), unit(new Vec3(way.x * .35, -1, way.z * .35)), Math.sqrt(2 * Math.max(0, at.y - floor) / GRAVITY));
	}

	/** To the right about the upright axis, as a yaw counts. */
	private static Vec3 turn(Vec3 v, double by) {
		double c = Math.cos(by);
		double s = Math.sin(by);
		return new Vec3(v.x * c - v.z * s, v.y, v.x * s + v.z * c);
	}

	private void shorten(double dt) {
		if (trail != null) {
			trail.shorten(dt * CATCH_UP);
			if (trail.points().size() <= 2) {
				trail = null;
			}
		}
	}

	// ---- where it is ----

	boolean home() {
		return state == State.HOME;
	}

	/** Whether it is out and has not been called back. */
	boolean out() {
		return state != State.HOME && state != State.COMING;
	}

	/** Whether it is on its way out or back, its tip ahead. */
	boolean flying() {
		return state == State.FLYING || coming();
	}

	boolean coming() {
		return state == State.COMING && age >= 0;
	}

	boolean stuck() {
		return state == State.STUCK || state == State.COMING && age < 0;
	}

	/** The mob it sticks in, or -1. */
	int mob() {
		return mob;
	}

	double risen() {
		return risen;
	}

	/** How far it has turned about itself on its way. */
	double roll() {
		return id * 1.1 + (flying() ? age * 22 : 0);
	}

	/** Its tip. */
	Vec3 at() {
		return at;
	}

	/** Where that points. */
	Vec3 way() {
		return way;
	}

	/** The way it has come, from its beginning to its end; empty once it has faded. */
	List<Vec3> trail() {
		return trail == null ? List.of() : trail.points();
	}
}
