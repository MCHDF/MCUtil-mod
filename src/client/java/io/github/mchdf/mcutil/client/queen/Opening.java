package io.github.mchdf.mcutil.client.queen;

import static io.github.mchdf.mcutil.client.fx.Maths.ease;
import static io.github.mchdf.mcutil.client.fx.Maths.lerp;
import static io.github.mchdf.mcutil.client.fx.Maths.ramp;

import io.github.mchdf.mcutil.client.fx.Burst;
import io.github.mchdf.mcutil.net.QueenActs;
import io.github.mchdf.mcutil.net.QueenActs.Act;
import net.minecraft.world.phys.Vec3;

/**
 * How the room opens into the void, and how it closes again when the fight is over. On the way back the same seconds run
 * backwards, only faster.
 */
final class Opening {
	/** Seconds after the beginning: the small cube locks into the floor, the seams of all pieces lock, and the pieces come loose. */
	private static final double LANDS = .95;
	private static final double LOCKS = 3.4;
	private static final double LOOSE = 3.7;
	/** How large the small cube is, how many seconds it takes to grow or shrink to that, and when it is gone. */
	private static final double KEY = .56;
	private static final double KEY_GROWS = .3;
	private static final double KEY_GOES = 4.1;
	/** Light that has run a little past the end of an engraving leaves none of its front there. */
	private static final double PAST = 1.06;

	/** Pieces are called back from so many seconds of their flight at most; that takes them so many seconds, and the light so many to run back over the stone. */
	private static final double FARTHEST = 10;
	private static final double FLY_HOME = 2.2;
	private static final double TURN_TO_STONE = 1.05;
	/** So many seconds they need to turn back from how they have floated about since. */
	private static final double GATHER = .7;

	private final Fight fight;
	private final Space space;
	private final Parting parting;
	/** How much of what lies beyond the room was still there when it began to close, in the order of {@link #beyond}. */
	private final double[] left = {1, 1, 1, 1, 1, 1};
	/** Seconds since the fight was over, and since the room has begun to close; less than 0 before that. */
	private double leaving = -1;
	private double closing = -1;
	/** From which second of the opening the way back begins, and how much longer the pieces had floated about. */
	private double from;
	private double floated;
	/** How brightly the black sun and all lines flashed at that moment. */
	private double sunFlash;
	private double flash;
	private boolean closed;

	Opening(Fight fight) {
		this.fight = fight;
		space = fight.space;
		parting = new Parting(fight);
	}

	// ---- the way out -------------------------------------------------------------------------------------------

	/** The small cube falls and locks into the floor, light runs over floor, pillars, walls and ceiling and turns them to glass, and they come apart. */
	void open() {
		double a = fight.a;
		glass(a);
		beyond(a);
		key(a);
		if (a > LANDS) {
			space.flash += .20 * Math.exp(-(a - LANDS) * 6);
		}
		if (fight.at(LANDS)) {
			Vec3 middle = new Vec3(QueenActs.MIDDLE, .15, QueenActs.MIDDLE);
			fight.around.burst(middle, 26, Burst.of(Void.C9, Void.C8, Void.C7).speed(4.2).up(1.6).life(.6).size(.045).gravity(5));
			fight.around.wave(new Vec3(QueenActs.MIDDLE, .03, QueenActs.MIDDLE), 7, Void.C8, .8, .05, .012);
		}
	}

	/** The room itself, {@code a} seconds after the beginning. */
	private void glass(double a) {
		space.grow[0] = ramp(a, LANDS, 2.15) * PAST;
		space.grow[1] = ramp(a, 1.85, 2.85) * PAST;
		space.grow[2] = ramp(a, 2.5, 3.25) * PAST;
		space.grow[3] = ramp(a, 1.5, 2.5) * PAST;
		space.hall = ramp(a, 1.5, 2.7) * 1.1;
		space.warm = 1 - .45 * ramp(a, LANDS, 2.4) - .55 * ramp(a, 2.4, 3.2);
		space.cold = ramp(a, 1.6, 3.2);
		space.seam = ramp(a, 3.0, LOCKS);
		space.flash = .09 * Math.exp(-Math.pow((a - LOCKS) * 6, 2));
		space.open = a - LOOSE;
	}

	/** What is to be seen beyond the room, {@code a} seconds after the beginning. The black sun still opens when {@link Act#WAKE} has begun. */
	void beyond(double a) {
		double sun = ramp(a, 4.9, 7.0);
		space.far[0] = ease(ramp(a, 4.1, 6.4)) * left[0];
		space.far[1] = ramp(a, 5.2, 6.4) * left[1];
		space.far[2] = ramp(a, 5.4, 7.1) * left[2];
		space.hole[0] = (ease(sun) * .35 + .65 * sun) * left[3];
		space.hole[1] = .8 * Math.exp(-Math.pow((a - 7.0) * 2.2, 2));
		space.hole[2] = ease(ramp(a, 3.7, 6.6)) * left[4];
		space.hole[3] = ramp(a, 2.2, 4.4) * left[5];
	}

	/** The small cube grows out of nothing, rises a little, falls, and becomes a part of the floor. */
	private void key(double a) {
		double falls = ramp(a, .42, LANDS);
		space.key[1] = a < LANDS ? 2.1 + .5 * ease(a / .42) - 2.32 * falls * falls : .01 - .27 * ease((a - LANDS) / .35);
		space.key[3] = a > KEY_GOES ? 0 : KEY * ease(a / KEY_GROWS);
		// It lands on one of its sides and lies still from then on.
		double turns = Math.min(a, LANDS);
		double turn = turns * .8 + turns * turns * 5.5 * (1 - ramp(turns, .85, LANDS));
		space.keyTurn[0] = a > .85 ? Math.round(turn / (Math.PI / 2)) * Math.PI / 2 : turn;
		space.keyTurn[1] = .5 * (1 - ease(a / .8));
	}

	/** The void as it is for the whole of the fight: the pieces float farther away, and light runs over all engravings again and again. */
	void stay() {
		space.open = fight.t - LOOSE;
		Floor.set(space.pulse, 0, QueenActs.MIDDLE, QueenActs.MIDDLE, fight.t % 5.2 * 6.5, .22);
		space.hole[1] = 0;
	}

	// ---- the way back ------------------------------------------------------------------------------------------

	/** The fight is over. If she is still there, she has to go first. */
	void leave() {
		leaving = 0;
		if (fight.headless || fight.q.head.sky >= 1) {
			turnBack(0);
		} else {
			parting.begin();
		}
	}

	double leaving() {
		return leaving;
	}

	boolean closed() {
		return closed;
	}

	/** Moves the way back on. */
	void close(double dt) {
		leaving += dt;
		if (closing < 0) {
			stay();
			parting.step(leaving, dt);
			if (leaving < Parting.SECONDS) {
				return;
			}
			turnBack(leaving - Parting.SECONDS);
		} else {
			closing += dt;
			fight.acts.rest(dt);
			fight.wreck.step(dt);
		}
		double a = now();
		glass(a);
		beyond(a);
		space.open += floated * (1 - ease(closing / GATHER));
		space.hole[1] = sunFlash * Math.exp(-Math.pow(closing * 5, 2));
		space.flash = Math.max(space.flash, flash * Math.exp(-closing * 6));
		space.pulse[2] += dt * 6.5;
		space.pulse[3] = Math.max(0, space.pulse[3] - dt);
		space.key[3] = Math.max(0, space.key[3] - dt * KEY / KEY_GROWS);
		closed = a <= LANDS && space.key[3] <= 0;
		fight.a = Math.max(0, a);
	}

	/** Which second of the opening it is on the way back. */
	private double now() {
		double home = FLY_HOME * Math.sqrt(Math.max(0, from - LOCKS) / (FARTHEST + LOOSE - LOCKS));
		if (closing < home) {
			return lerp(from, LOCKS, ease(closing / home));
		}
		return Math.min(from, LOCKS) - (closing - home) * (LOCKS - LANDS) / TURN_TO_STONE;
	}

	/** From here on it goes back; that was {@code since} seconds ago. If she was still the black sun, it is one again. */
	private void turnBack(double since) {
		closing = since;
		if (!fight.headless && fight.q.head.sky > 0) {
			space.hole[0] = 1;
			space.hole[1] = .9;
		}
		from = Math.min(space.open, FARTHEST) + LOOSE;
		floated = Math.max(0, space.open - FARTHEST);
		sunFlash = space.hole[1];
		flash = space.flash;
		double[] there = {space.far[0], space.far[1], space.far[2], space.hole[0], space.hole[2], space.hole[3]};
		beyond(from);
		double[] all = {space.far[0], space.far[1], space.far[2], space.hole[0], space.hole[2], space.hole[3]};
		for (int i = 0; i < left.length; i++) {
			left[i] = all[i] > 0 ? there[i] / all[i] : 1;
		}
		beyond(from);
		parting.end();
		fight.act = Act.OPEN;
		fight.a = from;
	}
}
