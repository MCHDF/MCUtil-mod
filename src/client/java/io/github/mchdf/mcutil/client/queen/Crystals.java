package io.github.mchdf.mcutil.client.queen;

import static io.github.mchdf.mcutil.client.fx.Maths.TAU;
import static io.github.mchdf.mcutil.client.fx.Maths.add;
import static io.github.mchdf.mcutil.client.fx.Maths.clamp;
import static io.github.mchdf.mcutil.client.fx.Maths.ease;
import static io.github.mchdf.mcutil.client.fx.Maths.hash;
import static io.github.mchdf.mcutil.client.fx.Maths.lerp;
import static io.github.mchdf.mcutil.client.fx.Maths.mix;
import static io.github.mchdf.mcutil.client.fx.Maths.ramp;
import static io.github.mchdf.mcutil.client.fx.Maths.unit;

import io.github.mchdf.mcutil.client.fx.Burst;
import io.github.mchdf.mcutil.client.fx.Maths;
import io.github.mchdf.mcutil.client.queen.Queen.Crystal;
import io.github.mchdf.mcutil.client.queen.Queen.Where;
import io.github.mchdf.mcutil.net.QueenActs;
import io.github.mchdf.mcutil.net.QueenActs.Act;
import net.minecraft.world.phys.Vec3;

/**
 * The crystals of her crown, one for each hour. The plugin says which one falls where and which one is struck back; they stick
 * in the floor, crumble and come back to her by themselves. Once she has awakened they are a ring round her eye, and may stand
 * upright on the rim of the floor.
 */
final class Crystals {
	private static final Vec3 DOWN = new Vec3(0, -1, 0);
	/** Something that is not quite along any crystal, to find a side of it with. */
	private static final Vec3 ASKEW = new Vec3(.3, .1, 1);
	/** High over its place a crystal waits, and falls so many seconds before it is down. */
	private static final double HANGS = 8.2;
	private static final double PLUNGES = .16;
	/** Its size as long as it is not in the crown: how tall, and half as wide. */
	private static final double TALL = 2.7;
	private static final double WIDE = .25;
	/** The same in the ring round her eye, and how far from the middle of the eye it sets out there. */
	private static final double TALL_IN_RING = 1.5;
	private static final double WIDE_IN_RING = .24;
	private static final double RING = 3.9;
	/** How high the upper end is of one that stands on the floor, and how many seconds it needs to get there. */
	private static final double STANDS = 2.35;
	static final double GETS_THERE = .75;
	/** Whoever is nearer than this to where one strikes feels it more. */
	private static final double NEAR = 4;

	private final Fight fight;
	private final Queen q;

	Crystals(Fight fight) {
		this.fight = fight;
		q = fight.q;
	}

	// ---- her crown ---------------------------------------------------------------------------------------------

	/** One sets out for the crown, from beside the black sun. */
	void flyIn(Crystal crystal) {
		crystal.at = Where.FLY;
		crystal.u = 0;
		crystal.hot = 0;
		crystal.gone = 0;
		crystal.calm = false;
		crystal.tall = TALL;
		crystal.wide = WIDE;
	}

	/** One comes to its place in the crown. */
	void arrive(Crystal crystal, double hot, double strength) {
		crystal.at = Where.CROWN;
		crystal.hot = hot;
		fight.around.cue(Cue.CROWN, fight.head().p(), strength);
	}

	/** Those that stand on the floor, or are on their way there, come back. */
	void leavePosts() {
		for (Crystal crystal : q.crown) {
			if (crystal.at == Where.POST || crystal.at == Where.MOVE) {
				flyIn(crystal);
			}
		}
	}

	/** Where one is in the crown. */
	private Vec3 inCrown(int i) {
		double angle = Shape.CROWN.get(i).angle();
		return fight.head().p().add(Math.sin(angle) * 2.4, Math.cos(angle) * 2.4, -.2);
	}

	/** Which way from the middle of her eye a crystal is in the ring. */
	private Vec3 inRing(int i) {
		double angle = (i + .5) / 12 * TAU - Math.PI + q.wheel;
		return new Vec3(Math.sin(angle), Math.cos(angle), 0);
	}

	// ---- what the plugin says ----------------------------------------------------------------------------------

	/** One of the crown sets out for a place on the floor, or has done so {@code age} seconds ago. */
	void drop(int i, double x, double z, double falls, double stays, double age) {
		if (i < 0 || i >= q.crown.length) {
			return;
		}
		Crystal crystal = q.crown[i];
		crystal.at = Where.FALL;
		crystal.x = x;
		crystal.z = z;
		crystal.left = falls;
		crystal.all = falls;
		crystal.stay = stays;
		crystal.from = inCrown(i);
		crystal.p = new Vec3(x, 12, z);
		crystal.d = DOWN;
		crystal.s = side(i);
		crystal.hot = .3;
		crystal.gone = 0;
		crystal.age = 0;
		crystal.tall = TALL;
		crystal.wide = WIDE;
		fight.around.cue(Cue.DROP, crystal.from, 1);
		fight.catchUp(age, dt -> step(i, dt));
	}

	private static Vec3 side(int i) {
		return new Vec3(Math.cos(i * 1.9), 0, Math.sin(i * 1.9));
	}

	/** Somebody has struck one that stuck in the floor, or did so {@code age} seconds ago: it flies back to her. */
	void strikeBack(int i, double age) {
		if (i < 0 || i >= q.crown.length) {
			return;
		}
		Crystal crystal = q.crown[i];
		boolean seen = crystal.at == Where.STUCK || crystal.at == Where.FALL;
		crystal.at = Where.BACK;
		crystal.age = 0;
		crystal.hot = .9;
		// Whoever has not seen it on the floor does not know from where it comes. It hits her all the same.
		crystal.from = seen ? crystal.p.add(0, .2, 0) : goal();
		if (seen) {
			Vec3 at = new Vec3(crystal.x, 1, crystal.z);
			fight.around.burst(at, 20, Burst.of(Void.C9, Void.C8).speed(5).life(.5).size(.05).gravity(6));
			fight.around.cue(Cue.BACK, at, 1);
		}
		fight.catchUp(age, dt -> {
			fight.acts.fade(dt);
			step(i, dt);
		});
	}

	/** Where one that is struck back hits her: before her breast, or awake right in the eye. */
	private Vec3 goal() {
		return fight.awake() ? fight.head().p() : fight.world(0, 4.0, 1.2);
	}

	// ---- time --------------------------------------------------------------------------------------------------

	void step(double dt) {
		for (int i = 0; i < q.crown.length; i++) {
			step(i, dt);
		}
	}

	private void step(int i, double dt) {
		Crystal crystal = q.crown[i];
		if (crystal.at != Where.STUCK && crystal.at != Where.BACK && crystal.at != Where.FALL) {
			crystal.hot = Math.max(0, crystal.hot - dt * 1.4);
		}
		switch (crystal.at) {
			case FALL -> fall(i, crystal, dt);
			case STUCK -> stick(i, crystal, dt);
			case BACK -> flyBack(crystal, dt);
			case GONE -> stayAway(crystal, dt);
			case FLY -> {
				// There they come by the clock of the act.
				if (fight.act != Act.DRESS && fight.act != Act.AWAKEN) {
					comeHome(crystal, dt / QueenActs.HOMEWARD, .6);
				}
			}
			default -> {
			}
		}
	}

	/** One flies on towards the crown, {@code by} of the whole way. */
	void comeHome(Crystal crystal, double by, double hot) {
		crystal.u = Math.min(1, crystal.u + by);
		if (crystal.u >= 1) {
			arrive(crystal, hot, .5);
		}
	}

	private void fall(int i, Crystal crystal, double dt) {
		crystal.left -= dt;
		double u = 1 - crystal.left / crystal.all;
		if (crystal.left > PLUNGES) {
			double rise = ease(ramp(u, 0, .62));
			double angle = Shape.CROWN.get(i).angle();
			crystal.p = mix(crystal.from, new Vec3(crystal.x, HANGS, crystal.z), rise).add(0, Math.sin(rise * Math.PI) * 1.2, 0);
			crystal.d = unit(mix(new Vec3(Math.sin(angle), Math.cos(angle), 0), DOWN, rise * rise + .001));
			crystal.s = unit(crystal.d.cross(ASKEW));
		} else {
			double k = 1 - crystal.left / PLUNGES;
			crystal.p = new Vec3(crystal.x, lerp(HANGS, 2.15, k * k), crystal.z);
			crystal.d = DOWN;
			crystal.s = side(i);
		}
		mark(i, crystal, clamp(u), 0);
		if (crystal.left <= 0) {
			strike(i, crystal);
		}
	}

	private void mark(int i, Crystal crystal, double soon, double glows) {
		Floor.set(fight.floor.marks, i * 4, crystal.x, crystal.z, soon, glows);
	}

	private void strike(int i, Crystal crystal) {
		crystal.at = Where.STUCK;
		crystal.age = -crystal.left;
		crystal.hot = .5;
		crystal.d = unit(new Vec3((hash(i) - .5) * .25, -1, (hash(i + 4) - .5) * .25));
		crystal.s = unit(crystal.d.cross(ASKEW));
		crystal.p = add(new Vec3(crystal.x, -.55, crystal.z), crystal.d, -TALL);
		crystal.calm = fight.awake();
		Vec3 foot = new Vec3(crystal.x, .1, crystal.z);
		boolean near = Math.hypot(crystal.x - fight.me.x, crystal.z - fight.me.z) < NEAR;
		fight.around.burst(foot, 16, Burst.of(Void.C9, Void.C8, Void.C7).speed(4.5).up(2.5).life(.5).size(.05).gravity(9));
		fight.around.wave(new Vec3(crystal.x, .03, crystal.z), 2.4, Void.C8, .5, .08, 0);
		fight.around.shake(near ? .3 : .12);
		fight.around.cue(Cue.STRIKE, foot, 1);
	}

	private void stick(int i, Crystal crystal, double dt) {
		boolean whole = crystal.age <= crystal.stay;
		crystal.age += dt;
		crystal.hot = .12 + .30 * (.5 + .5 * Math.sin(fight.t * 5 + i));
		mark(i, crystal, 1, Math.max(.35, 1 - crystal.age * 1.5));
		if (crystal.age > crystal.stay) {
			if (whole) {
				fight.around.cue(Cue.CRUMBLE, new Vec3(crystal.x, 1, crystal.z), 1);
			}
			crystal.gone = Math.min(1, (crystal.age - crystal.stay) / QueenActs.CRUMBLES);
			if (crystal.gone >= 1) {
				flyIn(crystal);
			}
		}
	}

	private void flyBack(Crystal crystal, double dt) {
		crystal.age += dt;
		double u = clamp(crystal.age / QueenActs.BACK);
		Vec3 to = goal();
		Vec3 p = mix(crystal.from, to, u * u).add(0, Math.sin(u * Math.PI) * 1.6, 0);
		crystal.d = unit(to.subtract(crystal.from).add(0, (1 - 2 * u) * 4, 0));
		crystal.s = unit(crystal.d.cross(new Vec3(0, 1, .2)));
		crystal.p = add(p, crystal.d, -1.3);
		fight.around.burst(p, Maths.count(42, dt), Burst.of(Void.C8).speed(.6).life(.5).size(.06).gravity(0));
		if (u >= 1) {
			crystal.at = Where.GONE;
			crystal.wait = QueenActs.AWAY;
			hit(to);
		}
	}

	private void hit(Vec3 at) {
		fight.acts.hurt(at);
		fight.around.shake(.35);
		fight.around.cue(Cue.HURT, at, 1);
		if (fight.awake()) {
			q.halo.charge = 1;
		} else {
			fight.wreck.plates(4, true);
		}
	}

	private void stayAway(Crystal crystal, double dt) {
		if (crystal.wait > 0 && fight.act != Act.SLEEP) {
			crystal.wait -= dt;
			if (crystal.wait <= 0) {
				flyIn(crystal);
			}
		}
	}

	/** What is on its way goes back by so many seconds. */
	void goBack(double seconds) {
		for (Crystal crystal : q.crown) {
			switch (crystal.at) {
				case FALL -> crystal.left = Math.min(crystal.all, crystal.left + seconds);
				case STUCK, BACK -> crystal.age = Math.max(0, crystal.age - seconds);
				case MOVE -> crystal.age -= seconds;
				case GONE -> crystal.wait += crystal.wait > 0 ? seconds : 0;
				case FLY -> crystal.u = Math.max(0, crystal.u - seconds / QueenActs.HOMEWARD);
				default -> {
				}
			}
		}
	}

	// ---- on the rim of the floor -------------------------------------------------------------------------------

	/** Those that are in the ring round her eye go one after the other to stand on the rim; the first set out {@code since} seconds ago. */
	void plant(double since) {
		Vec3 eye = fight.head().p();
		for (int i = 0; i < q.crown.length; i++) {
			Crystal crystal = q.crown[i];
			if (crystal.at == Where.CROWN) {
				crystal.at = Where.MOVE;
				crystal.age = since - (QueenActs.plantedAt(i) - QueenActs.plantedAt(0));
				crystal.gone = 0;
				crystal.hot = .4;
				crystal.wide = WIDE_IN_RING;
				crystal.calm = false;
				leaveRing(i, crystal, eye);
			}
		}
	}

	/** It is still in the ring, but no longer goes round with it once it is on its way. */
	private void leaveRing(int i, Crystal crystal, Vec3 eye) {
		Vec3 out = inRing(i);
		crystal.p = add(eye, out, RING);
		crystal.d = out;
		crystal.s = new Vec3(out.y, -out.x, 0);
		crystal.from = crystal.p;
		crystal.d0 = out;
		crystal.tall = TALL_IN_RING;
	}

	/** Moves those that stand on the rim round with the star between them, and those as well that are on their way there. */
	void turn(double angle) {
		for (int i = 0; i < q.crown.length; i++) {
			Crystal crystal = q.crown[i];
			if (crystal.at == Where.POST || crystal.at == Where.MOVE) {
				crystal.x = QueenActs.rimX(i, angle);
				crystal.z = QueenActs.rimZ(i, angle);
				crystal.to = new Vec3(crystal.x, STANDS, crystal.z);
			}
		}
	}

	/** Those that stand on the rim can be struck back from now on, or have been so for {@code since} seconds. */
	void leaveStanding(double since) {
		for (int i = 0; i < q.crown.length; i++) {
			Crystal crystal = q.crown[i];
			if (crystal.at == Where.POST) {
				crystal.at = Where.STUCK;
				crystal.age = since;
				crystal.stay = QueenActs.plantStays(i);
				crystal.calm = true;
			}
		}
	}

	/** What goes to the rim flies on, and what stands there goes round with it. */
	void stand(double dt) {
		Vec3 eye = fight.head().p();
		for (int i = 0; i < q.crown.length; i++) {
			Crystal crystal = q.crown[i];
			if (crystal.at == Where.POST) {
				crystal.p = new Vec3(crystal.x, STANDS, crystal.z);
				crystal.hot = Math.max(.1, crystal.hot - dt * 1.2);
			} else if (crystal.at == Where.MOVE) {
				move(i, crystal, eye, dt);
			}
		}
	}

	private void move(int i, Crystal crystal, Vec3 eye, double dt) {
		crystal.age += dt;
		double u = clamp(crystal.age / GETS_THERE);
		if (u <= 0) {
			leaveRing(i, crystal, eye);
			return;
		}
		double e = ease(u);
		crystal.tall = lerp(TALL_IN_RING, TALL, e);
		crystal.p = mix(crystal.from, crystal.to, e).add(0, Math.sin(e * Math.PI) * 3.5, 0);
		crystal.d = unit(mix(crystal.d0, DOWN, ease(ramp(u, .1, .8)) + .001));
		crystal.s = unit(crystal.d.cross(ASKEW));
		if (u >= 1) {
			crystal.at = Where.POST;
			crystal.hot = 1;
			Vec3 foot = new Vec3(crystal.x, .1, crystal.z);
			fight.around.burst(foot, 8, Burst.of(Void.C9, Void.C8, Void.C7).speed(3.5).up(2).life(.5).size(.05).gravity(9));
			fight.around.cue(Cue.POST, foot, 1);
		}
	}

	// ---- the end -----------------------------------------------------------------------------------------------

	/** One bursts where it is and does not come back. */
	void burst(int i) {
		Crystal crystal = q.crown[i];
		if (crystal.at == Where.GONE || crystal.at == Where.SKY) {
			return;
		}
		boolean worn = crystal.at == Where.CROWN || crystal.at == Where.FLY;
		Vec3 at = !worn ? crystal.p : fight.awake() ? add(fight.head().p(), inRing(i), 3.8) : inCrown(i);
		fight.around.burst(at, 14, Burst.of(Void.C9, Void.C8, Void.C7).speed(2.4).life(1.3).size(.06).gravity(1).drag(1));
		fight.around.cue(Cue.CRUMBLE, at, .5);
		crystal.at = Where.GONE;
		crystal.wait = 0;
	}
}
