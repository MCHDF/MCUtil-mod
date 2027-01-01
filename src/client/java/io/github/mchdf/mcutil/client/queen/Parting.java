package io.github.mchdf.mcutil.client.queen;

import static io.github.mchdf.mcutil.client.fx.Maths.clamp;
import static io.github.mchdf.mcutil.client.fx.Maths.ease;
import static io.github.mchdf.mcutil.client.fx.Maths.lerp;

import io.github.mchdf.mcutil.client.queen.Queen.Where;
import java.util.Arrays;

/** How she goes when the fight is over before she has fallen asleep: within half a second all that is hers breaks, bursts and goes out. */
final class Parting {
	static final double SECONDS = .45;
	/** One crystal after the other bursts, so many seconds apart. */
	private static final double NEXT = .03;

	private final Fight fight;
	private final Queen q;
	private final Awake aw;
	private final Floor floor;
	/** How far up in the sky she still was, or already. */
	private double sky;

	Parting(Fight fight) {
		this.fight = fight;
		q = fight.q;
		aw = fight.aw;
		floor = fight.floor;
	}

	void begin() {
		sky = q.head.sky;
		fight.open = false;
		fight.wreck.all();
		fight.wreck.open(1, 0);
	}

	/** {@code c} seconds later. What goes on by itself goes on, only that there is less and less of it. */
	void step(double c, double dt) {
		double under = fight.under;
		fight.acts.rest(dt);
		double left = 1 - ease(c / SECONDS);
		double share = AwakeActs.share(left, 1 - ease((c - dt) / SECONDS));
		fight.under = under * share;
		fight.there = left;
		fight.goOn(dt);
		for (Queen.Plate plate : q.gown) {
			plate.off = plate.off > 0 ? Math.min(1, plate.off + dt * 1.6) : 0;
		}
		for (int i = 0; i < q.crown.length; i++) {
			if (c > i * NEXT && q.crown[i].at != Where.SKY) {
				fight.crystals.burst(i);
			}
		}
		body(c, share, dt);
		light(c, share);
	}

	private void body(double c, double share, double dt) {
		Queen.Head head = q.head;
		if (sky > 0) {
			// On her way down she turns round and becomes the black sun again.
			head.sky = lerp(sky, 1, ease(c / SECONDS));
		} else {
			head.r = Math.max(.001, head.r * share);
		}
		head.beam *= share;
		head.charge *= share;
		q.fins *= share;
		q.veil *= share;
		for (Queen.Hand hand : q.hands) {
			hand.u *= share;
		}
		q.heart.gone = Math.min(1, q.heart.gone + dt / SECONDS);
		q.light *= share;
		q.hole *= share;
		q.halo.open *= share;
	}

	/** The white void goes back into her eye. */
	private void light(double c, double share) {
		AwakeActs.fade(floor, share);
		aw.r = Math.min(aw.r, Math.pow(1 - clamp(c / SECONDS), 1.7) * 100);
		aw.front = aw.r > 0 && aw.r < 99 ? .9 : 0;
		aw.flip = false;
		aw.dark *= share;
		aw.bead *= share;
		aw.deco *= share;
		aw.flower *= share;
		aw.rain *= share;
		aw.sky[2] *= share;
		aw.sky[3] *= share;
	}

	/** Nothing of her is left, and no light of anything she did. */
	void end() {
		if (!fight.headless && q.head.sky <= 0) {
			AwakeActs.burst(fight);
		}
		fight.headless = true;
		fight.open = false;
		Arrays.stream(q.gown).forEach(plate -> plate.u = 0);
		for (int i = 0; i < q.crown.length; i++) {
			q.crown[i].at = Where.GONE;
			q.crown[i].wait = 0;
		}
		for (Queen.Hand hand : q.hands) {
			hand.u = 0;
		}
		q.fins = 0;
		q.veil = 0;
		q.light = 0;
		q.awake = 0;
		q.hole = 0;
		q.halo.open = 0;
		q.heart.u = 0;
		q.heartP = null;
		q.box = null;
		q.head.beam = 0;
		aw.on = false;
		aw.r = -1;
		aw.dark = 0;
		aw.front = 0;
		aw.bead = 0;
		aw.deco = 0;
		aw.flower = 0;
		aw.rain = 0;
		aw.flip = false;
		aw.blast = -1;
		aw.petals.clear();
		aw.stars.clear();
		aw.burns.clear();
		Floor.clear(aw.sky);
		for (double[] light : new double[][] {floor.gaze, floor.rings, floor.marks, floor.base, floor.star, floor.rose, floor.fall, floor.pit, floor.clock}) {
			Floor.clear(light);
		}
	}
}
