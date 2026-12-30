package io.github.mchdf.mcutil.client.relic;

import static io.github.mchdf.mcutil.client.fx.Maths.add;
import static io.github.mchdf.mcutil.client.fx.Maths.ease;
import static io.github.mchdf.mcutil.client.fx.Maths.lerp;
import static io.github.mchdf.mcutil.client.fx.Maths.mix;
import static io.github.mchdf.mcutil.client.fx.Maths.out3;

import io.github.mchdf.mcutil.client.fx.Body;
import io.github.mchdf.mcutil.client.fx.Ground;
import io.github.mchdf.mcutil.client.fx.Maths;
import io.github.mchdf.mcutil.client.fx.Scene;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/**
 * A mob that falls another way for a while. The server moves it step by step; here it is drawn on the same way as smoothly as
 * it would really fall, turning over until its soles are where it hits, and at last back on its feet where the server has it.
 * All of it is counted from the middle of its body.
 */
final class Fallen {
	/** What has just become of it. */
	enum News {
		NOTHING, HIT, LANDED, OVER
	}

	private enum Stage {
		FALLING, HELD, BACK, LYING
	}

	/** Once the server says that it has hit it is there after so many seconds; if the server says nothing, it hits so late. */
	private static final double HURRY = .06;
	private static final double LATE = .4;
	/** How much of its height is left on the floor. */
	private static final double PRESSED = .52;
	/** Lying down, its middle is so much of its height over the floor. */
	private static final double FLAT = .16;
	private static final double RESTING = .5;
	private static final double RISING = .5;
	/** On a wall it ends up between so many blocks over the floor, each mob somewhere else. */
	private static final double LOWEST = .6;
	private static final double SPREAD = 2.9;
	private static final double GOLDEN = .618034;
	private static final double FARTHEST = 24;

	final int id;
	/** Where its soles end up, on whatever it falls onto. */
	final Vec3 place;
	/** The way it falls, along an axis. */
	private final Vec3 pull;
	private final double flight;
	private Stage stage = Stage.FALLING;
	/** Seconds since this stage began, and how much of the fall's time is over. */
	private double age;
	private double done;
	private boolean hit;
	private double falling;
	/** Half its height, or 0 as long as it has not been seen. */
	private double half;
	private Vec3 from = Vec3.ZERO;
	private double angleFrom;
	/** It turns about this axis. */
	private Vec3 axis = Maths.UP;
	private Vec3 middle = Vec3.ZERO;
	private Vec3 by = Vec3.ZERO;
	private double angle;
	private double tall = 1;

	Fallen(int id, Vec3 pull, Vec3 place, double flight) {
		this.id = id;
		this.pull = pull;
		this.place = place;
		this.flight = Math.max(HURRY, flight);
	}

	/**
	 * Where the soles of a mob end up that falls this way: straight above or below it, or on the first wall or pillar beside it,
	 * at a height that depends on nothing but its id. The plugin settles the same place.
	 */
	static Vec3 landing(Body mob, Vec3 pull) {
		Vec3 middle = mob.feet().add(0, mob.height() / 2, 0);
		Vec3 met = add(middle, pull, Ground.wall(middle, pull, FARTHEST));
		double part = mob.id() * GOLDEN;
		return pull.y != 0 ? met : new Vec3(met.x, Ground.below(mob.feet()) + LOWEST + SPREAD * (part - Math.floor(part)), met.z);
	}

	/** The server says that it has hit. */
	void hit() {
		hit = true;
	}

	/** It falls back to the floor, which takes so many seconds; one that was pressed down stands up again. */
	void back(double seconds) {
		if (stage == Stage.FALLING || stage == Stage.HELD) {
			enter(Stage.BACK);
			falling = Math.max(HURRY, seconds);
		}
	}

	/** Nothing holds it any longer: it comes back on its feet from wherever it is. */
	void free() {
		if (stage != Stage.LYING) {
			enter(Stage.LYING);
			age = RESTING;
		}
	}

	/** The middle of its body as it is drawn. */
	Vec3 middle() {
		return middle;
	}

	private void enter(Stage next) {
		stage = next;
		age = 0;
		from = middle;
		angleFrom = angle;
	}

	/** Moves it on and draws it there. */
	News step(Scene scene, double dt) {
		Body mob = scene.body(id);
		if (mob == null) {
			return News.OVER;
		}
		if (half == 0) {
			begin(mob);
		}
		Vec3 stands = mob.feet().add(0, half, 0);
		News news = News.NOTHING;
		if (mob.alive()) {
			age += dt;
			news = switch (stage) {
				case FALLING -> fall(dt);
				case HELD -> hold();
				case BACK -> pull.y < 0 ? stretch(dt, stands) : fallBack();
				case LYING -> rise(stands);
			};
			by = middle.subtract(stands);
		}
		if (news != News.OVER) {
			scene.tumble(mob, by, new Quaternionf().rotationAxis((float) angle, (float) axis.x, 0, (float) axis.z), tall);
		}
		return news;
	}

	private void begin(Body mob) {
		half = mob.height() / 2;
		from = middle = mob.feet().add(0, half, 0);
		// Up against the ceiling it turns head over heels, onto a wall with its head away from it.
		Vec3 head = pull.y == 0 ? pull.scale(-1) : mob.ahead();
		axis = Maths.UP.cross(head);
	}

	/** Where its middle is with its soles at {@link #place}. */
	private Vec3 rest() {
		return add(place, pull, -half * tall);
	}

	private double most() {
		return pull.y < 0 ? 0 : pull.y > 0 ? Math.PI : Math.PI / 2;
	}

	private News fall(double dt) {
		done = Math.min(1, done + dt / (hit ? Math.min(HURRY, flight) : flight));
		double u = done * done;
		if (pull.y < 0) {
			tall = lerp(1, PRESSED, u);
		}
		Vec3 way = rest().subtract(from);
		double along = way.dot(pull);
		middle = add(add(from, pull, along * u), add(way, pull, -along), out3(u * 1.6));
		angle = most() * (pull.y == 0 ? out3(u * 1.2) : ease(u));
		if (done < 1 || !hit && age < flight + LATE) {
			return News.NOTHING;
		}
		enter(Stage.HELD);
		return News.HIT;
	}

	private News hold() {
		tall = pull.y < 0 ? PRESSED + .10 * Math.exp(-age * 9) : 1 - .42 * Math.exp(-age * 8);
		middle = rest();
		return News.NOTHING;
	}

	private News fallBack() {
		tall = 1;
		double u = Math.min(1, age / falling);
		double floor = Ground.below(from) + half * 2 * FLAT;
		middle = new Vec3(from.x, lerp(from.y, Math.min(from.y, floor), u * u), from.z);
		if (pull.y > 0) {
			angle = angleFrom + Math.PI / 2 * u;
		}
		if (u < 1) {
			return News.NOTHING;
		}
		enter(Stage.LYING);
		return News.LANDED;
	}

	private News stretch(double dt, Vec3 stands) {
		tall = Math.min(1, tall + dt * 3);
		middle = stands.add(0, -half * (1 - tall), 0);
		return tall < 1 ? News.NOTHING : News.OVER;
	}

	private News rise(Vec3 stands) {
		double u = ease((age - RESTING) / RISING);
		tall = lerp(tall, 1, u);
		middle = mix(from, stands, u);
		angle = lerp(angleFrom, angleFrom > 3 ? Maths.TAU : 0, u);
		return u < 1 ? News.NOTHING : News.OVER;
	}
}
