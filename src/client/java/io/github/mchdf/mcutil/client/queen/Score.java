package io.github.mchdf.mcutil.client.queen;

import static io.github.mchdf.mcutil.client.fx.Maths.TAU;
import static io.github.mchdf.mcutil.client.fx.Maths.add;
import static io.github.mchdf.mcutil.client.fx.Maths.ramp;
import static io.github.mchdf.mcutil.client.fx.Maths.rnd;

import io.github.mchdf.mcutil.client.sound.Clip;
import io.github.mchdf.mcutil.client.sound.Sounds;
import io.github.mchdf.mcutil.net.QueenActs;
import net.minecraft.world.phys.Vec3;

/** What all parts of the fight's sounds have in common: when something is to be heard, where, and how near that is. */
abstract class Score {
	static final double MIDDLE = QueenActs.MIDDLE;
	static final Vec3 FLOOR = new Vec3(MIDDLE, 0, MIDDLE);
	/** Far below the room. */
	static final Vec3 DEEP = new Vec3(MIDDLE, -12, MIDDLE);

	final Fight fight;
	final Hall hall;

	Score(Fight fight, Hall hall) {
		this.fight = fight;
		this.hall = hall;
	}

	/** True in the one step in which this moment of the act comes, unless it was too long ago already. */
	final boolean at(double moment) {
		return fight.at(moment) && fight.a - moment < Sounds.LATE;
	}

	final boolean during(double from, double to) {
		return fight.a >= from && fight.a < to;
	}

	/**
	 * Begins a clip so much earlier that it breaks off, or its blow comes, at this moment of the act.
	 *
	 * @param takes how many seconds that is after its beginning at its own pitch
	 */
	final void towards(double moment, double takes, Vec3 at, Clip clip, double volume, double pitch) {
		if (at(moment - takes / pitch)) {
			hall.hold(at, clip, volume, pitch);
		}
	}

	/** Where her eye is. */
	final Vec3 her() {
		return fight.head().p();
	}

	/** A place on her, so far from her eye. */
	final Vec3 her(double x, double y, double z) {
		return her().add(x, y, z);
	}

	/** In the direction of a place, but not further away than so many blocks: for blows that fill the room, wherever they come from. */
	final Vec3 nearer(Vec3 at, double far) {
		Vec3 way = at.subtract(fight.eye);
		return add(fight.eye, way, far / Math.max(far, way.length()));
	}

	/** How near a place is to whoever listens: 1 right there, 0 from twelve blocks on. */
	final double near(Vec3 at) {
		return 1 - ramp(at.distanceTo(fight.eye), 2, 12);
	}

	/** Somewhere about that place. */
	static Vec3 about(Vec3 at, double far) {
		return at.add(rnd(-far, far), rnd(-far, far) * .5, rnd(-far, far));
	}

	/** Somewhere round the middle of the room, so far from it and so high. */
	static Vec3 round(double far, double y) {
		double angle = rnd(0, TAU);
		return new Vec3(MIDDLE + Math.sin(angle) * far, y, MIDDLE + Math.cos(angle) * far);
	}
}
