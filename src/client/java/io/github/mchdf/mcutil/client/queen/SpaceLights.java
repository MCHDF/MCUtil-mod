package io.github.mchdf.mcutil.client.queen;

import static io.github.mchdf.mcutil.client.fx.Maths.TAU;
import static io.github.mchdf.mcutil.client.fx.Maths.add;
import static io.github.mchdf.mcutil.client.fx.Maths.hash;
import static io.github.mchdf.mcutil.client.fx.Maths.look;
import static io.github.mchdf.mcutil.client.fx.Maths.ramp;
import static io.github.mchdf.mcutil.client.fx.Maths.unit;

import io.github.mchdf.mcutil.net.QueenActs;
import java.util.List;
import net.minecraft.world.phys.Vec3;

/**
 * The light of the place itself: of the small cube that opens the room, of the stars that shine in through the gaps of its
 * ceiling, and the dust between the cubes. It hangs on {@link Space} alone and on no act, so all of it goes the way it has
 * come when the room closes again, and is there for whoever comes in later.
 */
final class SpaceLights {
	/** The small cube glows until it has sunk into the floor: down to this height of its middle. */
	private static final double SUNK = -.245;
	/** How far to the side each curtain of light hangs, from the back of the room to its front. */
	private static final int[] GAPS = {0, 2, -1, 3, -2, 1, -3, 2, 0, -2, 3, -1, 1};
	/** So many motes there are always, and so many in the void as long as it is empty. */
	private static final int MOTES = 120;
	private static final int MOTES_EMPTY = 150;
	/** The dust fills a round space so high, which begins so far below the floor. */
	private static final double DUST_HIGH = 30;
	private static final double DUST_DEEP = 10;
	/** One star falls in so many seconds, and takes so long for it. */
	private static final double STAR_EVERY = 3.1;
	private static final double STAR_TAKES = .8;

	private final Space space;
	private final double t;
	private final Pen pen;
	private final Eyes eyes;
	/** How much of the void is there. */
	private final double there;
	/** How much there is of what it has only as long as it is empty; that is gone soon after the queen has opened her eye. */
	private final double empty;

	private SpaceLights(Fight fight, Pen pen) {
		space = fight.space;
		t = fight.t;
		this.pen = pen;
		eyes = pen.eyes();
		there = ramp(space.open, .2, 1.9);
		empty = 1 - ramp(space.open, 3.5, 6);
	}

	static void draw(Fight fight, Pen pen) {
		SpaceLights lights = new SpaceLights(fight, pen);
		lights.key();
		lights.gaps();
		lights.dust();
		lights.fallingStar();
	}

	private void key() {
		if (space.key[3] > 0 && space.key[1] > SUNK) {
			pen.glow(new Vec3(space.key[0], space.key[1] + .02, space.key[2]), .85, Void.C7.fade(.55), .1);
		}
	}

	/** The light of the stars falls through the gaps of the ceiling as they widen, in the middle of the room first. Once the ceiling is gone nothing gives it a shape any more. */
	private void gaps() {
		double gap = ramp(space.open, .05, .5) * (1 - ramp(space.open, 1, 2.4));
		if (gap <= 0) {
			return;
		}
		for (int i = 0; i < GAPS.length; i++) {
			double x = 9 + GAPS[i] + (hash(i) - .5) * 2;
			double z = .8 + i * 1.45;
			double late = Math.abs(z - QueenActs.MIDDLE) * .055;
			double k = gap * ramp(space.open, .05 + late, .35 + late);
			Vec3 top = new Vec3(x, 7.4, z);
			Vec3 foot = new Vec3(x + (hash(i + 9) - .5) * 2.5, -.5, z + (hash(i + 30) - .5) * 2);
			pen.ribbon(List.of(top, foot), .5 + hash(i * 1.9) * .9, Void.C7.fade(k * .8), Pen.CURTAIN, 1, 0, i * 1.37, null);
		}
	}

	/** Dust between the cubes, near and far. It goes round the room and rises for ever, but none of it is in the floor. */
	private void dust() {
		for (int i = 0; i < MOTES_EMPTY; i++) {
			double k = i < MOTES ? there : there * empty;
			if (k <= 0) {
				return;
			}
			double angle = hash(i * 1.7) * TAU + t * .012;
			double out = 2 + Math.sqrt(hash(i * 3.9 + 5)) * 27;
			double x = QueenActs.MIDDLE + Math.cos(angle) * out;
			double y = (hash(i * 7.3) * DUST_HIGH + t * (.05 + hash(i + 11) * .16)) % DUST_HIGH - DUST_DEEP;
			double z = QueenActs.MIDDLE + Math.sin(angle) * out;
			Vec3 p = new Vec3(x, y, z);
			double far = p.distanceTo(eyes.at());
			boolean under = y < .2 && x > -1 && x < QueenActs.SIZE + 1 && z > -1 && z < QueenActs.SIZE + 1;
			if (under || far < 1) {
				continue;
			}
			boolean large = hash(i * 13.1) > .8;
			double twinkle = .55 + .45 * Math.sin(t * (.7 + hash(i) * 1.8) + i);
			double bright = k * twinkle * (large ? 1.1 : .9) * Math.exp(-far * .022);
			pen.facing(p, (large ? .075 : .05) * (1 + far * .012), (large ? Void.C8 : Void.C7).fade(bright), Pen.MOTE, 1, large ? .8 : .2, 0);
		}
	}

	/** Now and then a star falls somewhere in the sky, as long as there is nobody else to look at. */
	private void fallingStar() {
		double u = t % STAR_EVERY / STAR_TAKES;
		double k = ramp(space.open, 1.8, 2) * empty * Math.sin(u * Math.PI);
		if (u >= 1 || k <= 0) {
			return;
		}
		double n = Math.floor(t / STAR_EVERY);
		double angle = hash(n * 3.7) * TAU;
		Vec3 way = unit(new Vec3(Math.cos(angle + 1.6), -.45, Math.sin(angle + 1.6)));
		Vec3 from = add(eyes.at(), look(angle, .35 + hash(n * 5.1) * .6), 70);
		Vec3 head = add(from, way, u * 34);
		Vec3 tail = add(head, way, -13 * Math.sin(u * Math.PI));
		pen.ribbon(List.of(tail, head), v -> .02 + .16 * v, v -> Void.C7.mix(Void.C9, v).fade(v * v * k), Pen.MIST, .01, 0, 3, null);
		pen.facing(head, .5, Void.C9.fade(k), Pen.MOTE, 1, .8, 0);
	}
}
