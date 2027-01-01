package io.github.mchdf.mcutil.client.queen;

import static io.github.mchdf.mcutil.client.fx.Maths.clamp;
import static io.github.mchdf.mcutil.client.fx.Maths.ease;
import static io.github.mchdf.mcutil.client.fx.Maths.ramp;
import static io.github.mchdf.mcutil.net.QueenActs.settle;

import io.github.mchdf.mcutil.client.fx.Burst;
import io.github.mchdf.mcutil.client.queen.Queen.Where;
import io.github.mchdf.mcutil.net.QueenActs;
import io.github.mchdf.mcutil.net.QueenActs.Act;
import java.util.EnumSet;
import java.util.Set;
import net.minecraft.world.phys.Vec3;

/** What she does until she awakens, as it follows from the seconds of an act; and how she rests, turns, blinks and floats meanwhile. */
final class Acts {
	/** These say in every moment themselves how far her lid is open. */
	private static final Set<Act> LID = EnumSet.of(Act.WAKE, Act.DRESS, Act.GREET, Act.RING, Act.HEART, Act.AWAKEN, Act.HORIZON, Act.SLEEP);
	/** In these she never blinks. */
	private static final Set<Act> STARES = EnumSet.of(Act.WAKE, Act.GAZE, Act.AWAKEN, Act.HORIZON, Act.SLEEP);
	/** So many seconds from one blink to the next, and how long one is. */
	private static final double BLINKS = 5.3;
	private static final double BLINK = .22;
	/** When the first plate of each row comes, and how soon the next one follows. */
	private static final double[] ROW_COMES = {2.5, 2.95, 3.5};
	private static final double[] ROW_FOLLOWS = {.07, .07, .105};
	/** When her dress breaks, after the first six plates; six more each time. */
	private static final double[] BREAKS = {.55, .8, 1.05, 1.3, 1.55};
	/** When her heart has gone back into her, and her dress comes together again. */
	private static final double MENDS = 7.3;

	private final Fight fight;
	private final Queen q;
	private final Space space;
	private final Floor floor;

	Acts(Fight fight) {
		this.fight = fight;
		q = fight.q;
		space = fight.space;
		floor = fight.floor;
	}

	// ---- in every act ----------------------------------------------------------------------------------------

	/** Everything finds its way back to rest by itself; the act then says what is different. */
	void rest(double dt) {
		Act act = fight.act;
		q.spread = settle(q.spread, 0, 4, dt);
		q.twist = settle(q.twist, 0, 4, dt);
		q.bow = settle(q.bow, 0, 4, dt);
		q.up = settle(q.up, 0, 2.5, dt);
		q.collar = settle(q.collar, 0, 3, dt);
		if (act != Act.GAZE && act != Act.HEART && !fight.awake()) {
			walk(dt);
		}
		fade(dt);
		for (Queen.Hand hand : q.hands) {
			hand.open = settle(hand.open, 0, 4, dt);
			settleAll(hand.reach, 0, 4, dt);
		}
		if (act != Act.SLEEP) {
			settleAll(q.head.off, 0, 4, dt);
		}
		if (!LID.contains(act)) {
			q.head.open = settle(q.head.open, 1, 6, dt);
		}
		fight.under = 1;
		Floor.clear(floor.marks);
		if (act != Act.RING && act != Act.GAZE) {
			// Never quite towards whoever watches.
			q.turn += between(q.turn, facing() * .7) * (1 - Math.exp(-dt * 1.6));
		}
	}

	/** What has flashed on her, or been hurt, fades. */
	void fade(double dt) {
		q.flash = Math.max(0, q.flash - dt * 1.8);
		q.head.hurt = Math.max(0, q.head.hurt - dt * 4);
		q.heart.hurt = Math.max(0, q.heart.hurt - dt * 3);
		fight.white = Math.max(0, fight.white - dt * 1.6);
	}

	private static void settleAll(double[] values, double goal, double rate, double dt) {
		for (int i = 0; i < values.length; i++) {
			values[i] = settle(values[i], goal, rate, dt);
		}
	}

	/** Goes on towards where she stands or hangs in this act. */
	void walk(double dt) {
		q.z = QueenActs.walk(fight.act, fight.a, q.z, dt);
	}

	/** Which way whoever watches is from her. */
	private double facing() {
		return Math.atan2(fight.me.x - q.x, fight.me.z - q.z);
	}

	/** The shorter way round from one angle to another. */
	private static double between(double from, double to) {
		return Math.atan2(Math.sin(to - from), Math.cos(to - from));
	}

	/** She blinks, floats up and down a little, and a band of light runs down her. */
	void breathe(double dt) {
		double blink = fight.t % BLINKS;
		if (blink < BLINK && !STARES.contains(fight.act)) {
			double left = 1 - Math.sin(blink / BLINK * Math.PI) * .9;
			// Where the lid settles by itself it is pressed down again in every step, and that must not depend on how many steps there are.
			q.head.open *= LID.contains(fight.act) ? left : Math.pow(left, dt * 60);
		}
		q.up += .07 * Math.sin(fight.t * .95) * dt * 3;
		q.band = q.bandAt < 0 ? 5.4 - fight.t % 4.5 * 2.4 : 5.4 - (fight.t - q.bandAt) * 5.5;
	}

	/** How it looks when something hurts her there. */
	void hurt(Vec3 at) {
		q.head.hurt = 1;
		q.flash = Math.max(q.flash, .25);
		fight.around.burst(at, 26, Burst.of(Void.C9, Void.C9, Void.C8).speed(6).life(.6).size(.06).gravity(5));
	}

	/** A blow has struck her open heart there. */
	void strikeHeart(Vec3 at) {
		q.heart.hurt = 1;
		hurt(at);
		fight.around.shake(.2);
		fight.around.cue(Cue.HEART, at, 1);
	}

	// ---- one after the other ---------------------------------------------------------------------------------

	void play(double dt) {
		switch (fight.act) {
			case WAKE -> wake();
			case DRESS -> dress();
			case GREET -> greet();
			case BELLS -> bells();
			case RING -> ring(dt);
			case FOLD -> fold(dt);
			case GAZE -> gaze(dt);
			case HEART -> heart(dt);
			default -> {
			}
		}
	}

	/** The black sun opens its eye, blinks once, and looks to both sides before it finds whoever stands there. */
	private void wake() {
		double a = fight.a;
		Queen.Head head = q.head;
		boolean sun = a < 1;
		head.sky = 1;
		fight.headless = sun;
		fight.opening.beyond(Act.OPEN.seconds + a);
		double flash = .9 * Math.exp(-Math.pow((a - 1) * 5, 2));
		// It is still opening when it begins to look, and both of its flashes run into each other.
		space.hole[1] = sun ? Math.max(space.hole[1], flash) : flash;
		if (!sun) {
			space.hole[0] = 0;
		}
		head.charge = a >= 1 && a < 1.25 ? 1 - (a - 1) * 4 : 0;
		head.open = .30 * ease(ramp(a, 1.15, 1.55)) + .70 * ease(ramp(a, 2.05, 2.6));
		head.gaze[0] = -.62 * ease(ramp(a, 2.55, 2.75)) + 1.2 * ease(ramp(a, 2.95, 3.15)) - .58 * ease(ramp(a, 3.4, 3.6));
		head.narrow = .5 * Math.exp(-Math.pow((a - 3.7) * 4, 2));
		double run = Math.max(0, (a - 2.15) * 26);
		Floor.set(space.pulse, 0, QueenActs.MIDDLE, run > 0 ? -16 : QueenActs.MIDDLE, run, run > 0 ? .5 : 0);
	}

	/** It comes down, and piece by piece of glass flies to it out of the dark. */
	private void dress() {
		double a = fight.a;
		Fight.Around around = fight.around;
		q.head.sky = 1 - ramp(a, .1, 2.1);
		q.head.open = 1 - .35 * ramp(a, .2, 1.4) + .35 * ramp(a, 4.6, 5.6);
		space.hole[2] = 1 - .68 * ramp(a, .6, 3.4);
		if (fight.at(.6)) {
			around.burst(q.heart.from.add(0, .1, 0), 30, Burst.of(Void.C9, Void.C8, Void.C7).speed(4).up(3).life(.8).size(.05).gravity(4));
			around.wave(new Vec3(QueenActs.MIDDLE, .03, QueenActs.MIDDLE), 6, Void.C8, .8, .05, .012);
		}
		q.heart.u = ramp(a, .6, 2.3);
		q.light = ramp(a, 1.9, 3.2);
		q.fins = ramp(a, 1.8, 3.3);
		crown();
		gown();
		for (int i = 0; i < q.hands.length; i++) {
			q.hands[i].u = ramp(a, 4.3 + i * .15, 5.4 + i * .15);
			q.hands[i].open = .8 * Math.exp(-Math.pow((a - 5.7) * 2.4, 2));
		}
		q.veil = ramp(a, 4.7, 6.4);
		if (fight.at(5.75)) {
			q.flash = .35;
			around.wave(new Vec3(q.x, .03, q.z), 9, Void.C8, 1, .05, .02);
			around.shake(.35);
			q.bandAt = fight.t;
		}
	}

	/** The hours round the black sun become her crown, those in the middle first. */
	private void crown() {
		if (fight.at(1.5)) {
			space.far[2] = 0;
			for (Queen.Crystal crystal : q.crown) {
				fight.crystals.flyIn(crystal);
			}
		}
		for (int i = 0; i < q.crown.length; i++) {
			Queen.Crystal crystal = q.crown[i];
			if (crystal.at == Where.FLY) {
				double from = 1.5 + (i < 6 ? 5 - i : i - 6) * .14;
				crystal.u = ramp(fight.a, from, from + 1.4);
				if (crystal.u >= 1) {
					fight.crystals.arrive(crystal, .9, 1);
				}
			}
		}
	}

	private void gown() {
		for (int i = 0; i < q.gown.length; i++) {
			Shape.Plate plate = Shape.PLATES.get(i);
			Queen.Plate now = q.gown[i];
			double from = ROW_COMES[plate.tier()] + i * 5 % plate.of() * ROW_FOLLOWS[plate.tier()];
			double u = ramp(fight.a, from, from + 1);
			if (u >= 1 && now.u < 1) {
				now.hot = .7;
				Vec3 hem = fight.wreck.on(plate, plate.hemR(), plate.hemY() + .5);
				fight.around.burst(hem, 5, Burst.of(Void.C9, Void.C8, Void.C7).speed(2.2).life(.5).size(.045).gravity(4));
				fight.wreck.arrive(plate, hem);
			}
			now.u = u;
		}
	}

	private void greet() {
		double u = Math.sin(clamp(fight.a / 2.2) * Math.PI);
		q.bow = .34 * u;
		q.spread = .10 * u;
		look(0, -.35 * u, .5 * u);
		q.head.open = 1 - .42 * u;
		hold(.5 * u, .1 * u, -.2 * u, .55 * u);
	}

	/** Where her head is against its place. */
	private void look(double side, double up, double ahead) {
		q.head.off[0] = side;
		q.head.off[1] = up;
		q.head.off[2] = ahead;
	}

	/** How she holds both of her hands: how far outwards, up and ahead, and how far open. */
	private void hold(double out, double up, double ahead, double open) {
		for (Queen.Hand hand : q.hands) {
			hand.reach[0] = out;
			hand.reach[1] = up;
			hand.reach[2] = ahead;
			hand.open = open;
		}
	}

	/** She lets the crystals of her crown fall, hour after hour, as if she rang bells with both hands; which ones, the plugin says. */
	private void bells() {
		double a = fight.a;
		hold(.35, 1.1, .1, .25);
		for (int i = 0; i < q.hands.length; i++) {
			q.hands[i].reach[1] += .25 * Math.sin(a * 7.5 + i * Math.PI);
		}
		q.head.charge = .5 * ramp(a, 0, .8) * (1 - ramp(a, 6, 6.6));
		q.collar = ramp(a, 0, .8) * (1 - ramp(a, 6.4, 7.2));
		// The last one is no longer one of the row.
		for (int i = 0; i < QueenActs.HOURS - 1; i++) {
			if (fight.at(QueenActs.bellAt(i))) {
				q.bandAt = fight.t;
			}
		}
		rings();
	}

	/** She turns on the spot with her dress spread, and rings of light run out from under it. */
	private void ring(double dt) {
		double up = ramp(fight.a, 0, .9) * (1 - ramp(fight.a, 2.9, 3.8));
		q.spread = .42 * ease(up);
		q.twist = .55 * ease(up);
		q.spin += dt * 7 * ease(up);
		q.up = .55 * ease(up);
		hold(.9 * up, .9 * up, 0, .4 * up);
		q.head.open = 1 - .35 * up;
		q.head.charge = up * .7;
		rings();
	}

	private void rings() {
		double[] moments = QueenActs.rings(fight.act, fight.rings);
		for (int i = 0; i < moments.length; i++) {
			if (fight.at(moments[i])) {
				q.flash = .3;
				fight.around.shake(.25);
			}
			double far = QueenActs.ring(fight.a, moments[i]);
			if (far < 0) {
				Floor.set(floor.rings, i * 4, 0, 0, 0, 0);
			} else {
				Floor.set(floor.rings, i * 4, q.x, q.z, far, QueenActs.ringLeft(fight.a, moments[i]));
			}
		}
	}

	/** Her hands fold a box; round whom, the plugin says. */
	private void fold(double dt) {
		double u = ramp(fight.a, 0, .7) * (1 - ramp(fight.a, 3.2, 4));
		hold(-1.1 * u, .7 * u, 1.5 * u, u);
		for (Queen.Hand hand : q.hands) {
			hand.roll += dt * 2.4 * u;
		}
	}

	/** The box folds up round somebody whom the plugin has chosen. */
	void enclose(double x, double z) {
		q.box = new Queen.Box();
		q.box.x = x;
		q.box.z = z;
	}

	/** How far the box has folded up. It belongs to this one act, whenever somebody hears of it. */
	void box() {
		double a = fight.a;
		if (fight.act != Act.FOLD) {
			q.box = null;
		}
		Queen.Box box = q.box;
		if (box == null) {
			return;
		}
		for (int i = 0; i < box.up.length; i++) {
			box.up[i] = QueenActs.boxWall(i, a);
		}
		box.lid = QueenActs.boxLid(a);
		box.crack = QueenActs.boxCrack(a);
		box.hot = .5 * Math.exp(-Math.pow((a - 2.5) * 4, 2));
		box.size = QueenActs.boxSize(a);
	}

	/** She floats to the middle, and the light of her eye goes round once like that of a lighthouse. */
	private void gaze(double dt) {
		double a = fight.a;
		double on = QueenActs.gazeOn(a);
		double warns = ramp(a, .3, .6) * (1 - ramp(a, 1.45, 1.6));
		double angle = on > 0 ? QueenActs.gaze(a) : QueenActs.GAZE_FROM;
		walk(dt);
		Queen.Head head = q.head;
		head.charge = ramp(a, 0, 1.2) * (1 - ramp(a, 6.0, 6.5));
		head.narrow = ramp(a, .1, .8) * (1 - ramp(a, 6.1, 6.7));
		head.beam = on;
		q.face = facing();
		head.gaze[0] = clamp(between(q.face, angle) * 1.1, -1, 1) * Math.max(on, warns);
		head.gaze[1] = -.12 * on;
		q.collar = head.charge;
		for (Queen.Hand hand : q.hands) {
			hand.reach[0] = .6 * head.charge;
			hand.reach[1] = -.5 * head.charge;
			hand.reach[2] = -.3;
		}
		if (on > 0) {
			Floor.set(floor.gaze, 0, angle, QueenActs.gazeWide(a), on, 0);
			q.turn = angle;
		} else {
			Floor.set(floor.gaze, 0, angle, .012, warns * .9, 0);
		}
		if (fight.at(1.5)) {
			q.flash = .4;
			fight.around.shake(.4);
		}
	}

	/** Her dress breaks from the top down, she sinks to the floor, and her heart lies bare until she has gathered her strength. */
	private void heart(double dt) {
		double a = fight.a;
		if (fight.at(.25)) {
			fight.wreck.plates(6, true);
			q.flash = .5;
			q.head.hurt = 1;
			fight.around.shake(.4);
		}
		for (double moment : BREAKS) {
			if (fight.at(moment)) {
				fight.wreck.plates(6, false);
			}
		}
		double down = QueenActs.heartBare(a);
		q.up = -2.6 * down;
		q.bow = -.10 * down;
		q.head.open = 1 - .62 * down;
		look(.18 * down * Math.sin(fight.t * .8), .34 * down, -.35 * down);
		q.collar = -.9 * down;
		walk(dt);
		q.heart.bare = down;
		q.veil = 1 - .5 * down;
		hold(.4 * down, -1.6 * down, -.4 * down, .3 * down);
		fight.open = down > QueenActs.HEART_OPEN;
		// With so little left of her she will not dress again.
		if (fight.hp > .2) {
			for (int i = 0; i < q.gown.length; i++) {
				if (a > MENDS + i % 10 * .06) {
					fight.wreck.mend(q.gown[i]);
				}
			}
		}
	}
}
