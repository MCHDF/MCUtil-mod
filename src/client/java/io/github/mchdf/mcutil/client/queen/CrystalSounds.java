package io.github.mchdf.mcutil.client.queen;

import static io.github.mchdf.mcutil.client.fx.Maths.chance;
import static io.github.mchdf.mcutil.client.fx.Maths.lerp;
import static io.github.mchdf.mcutil.client.fx.Maths.ramp;
import static io.github.mchdf.mcutil.client.fx.Maths.rnd;

import io.github.mchdf.mcutil.client.sound.Clip;
import io.github.mchdf.mcutil.client.sound.Sounds;
import io.github.mchdf.mcutil.net.QueenActs;
import net.minecraft.world.phys.Vec3;

/** The plates of her dress and the crystals of her crown: they come to their places, break, fall, crumble, and fly back. */
final class CrystalSounds extends Score {
	/** So many seconds before it strikes, a crystal rushes down on somebody. */
	private static final double RUSHES = .3;

	private final Crowd plates = new Crowd(.08, .17, this::playPlate);
	private final Crowd arrivals = new Crowd(.11, .2, this::playArrival);
	private final Crowd crumbs = new Crowd(.13, .32, this::playCrumbs);
	/** How long each crystal still had to fall a step ago. */
	private final double[] left = new double[QueenActs.HOURS];
	/** Seconds since plates of her dress broke the last time. */
	private double whole = 9;

	CrystalSounds(Fight fight, Hall hall) {
		super(fight, hall);
	}

	void step(double dt) {
		whole += dt;
		plates.step(dt);
		arrivals.step(dt);
		crumbs.step(dt);
		for (int i = 0; i < left.length; i++) {
			Queen.Crystal crystal = fight.q.crown[i];
			double now = crystal.at == Queen.Where.FALL ? crystal.left : 0;
			if (now <= RUSHES && now > RUSHES - Sounds.LATE && left[i] > RUSHES) {
				rush(new Vec3(crystal.x, 4, crystal.z));
			}
			left[i] = now;
		}
	}

	void clear() {
		plates.clear();
		arrivals.clear();
		crumbs.clear();
	}

	/** A plate comes to its place. */
	void plate(Vec3 at, double strength) {
		plates.add(at, strength * rnd(.7, 1));
	}

	private void playPlate(Vec3 at, double strength) {
		hall.play(at, Clip.SPIKE, strength, rnd(.7, 1.1));
		switch ((int) rnd(0, 4)) {
			case 0 -> hall.play(at, Clip.PANE, strength * .6, rnd(.7, 1));
			case 1 -> hall.play(at, Clip.CRUNCH, strength * .35, rnd(.8, 1.1));
			case 2 -> hall.play(at, Clip.FREEZE, strength * .6, rnd(.8, 1.2));
			default -> {
			}
		}
	}

	/** A crystal comes to its place: into her crown, or upright onto the floor. */
	void arrive(Vec3 at, double strength) {
		arrivals.add(at, strength);
	}

	private void playArrival(Vec3 at, double strength) {
		hall.play(at, Clip.SPIKE, lerp(.4, 1, strength), rnd(.58, .8));
		hall.play(at, Clip.PANE, strength * rnd(.35, .6), rnd(.75, 1));
	}

	/** Plates break off, at the strength 1 a dozen or more. If they break in rows, the first row is the loudest. */
	void shatter(Vec3 at, double strength) {
		double first = ramp(whole, .3, 1.5);
		double loud = lerp(rnd(.6, .85), 1, first) * lerp(.65, 1, strength);
		whole = 0;
		hall.play(at, Clip.CRUNCH, loud * .8, rnd(.55, .75));
		hall.play(at, Clip.PANE, loud * .9, rnd(.6, .85));
		if (first > .5) {
			hall.play(at, Clip.SHATTER, loud * .7, rnd(.8, .95));
			hall.play(at, Clip.SPLINTERS, loud * .5, rnd(.95, 1.1));
		} else if (chance(.5, 1)) {
			hall.play(at, Clip.SPLIT, loud * .8, rnd(.7, .85));
		} else {
			hall.play(at, Clip.CRACK, loud * .7, rnd(.7, .85));
		}
	}

	/** A crystal of her crown sets out for the floor. */
	void drop(Vec3 at) {
		hall.play(at, Clip.STRIP, .8, rnd(.55, .7));
		hall.play(at, Clip.FREEZE, .6, rnd(.6, .8));
		hall.play(at, Clip.BREEZE, 1, rnd(.7, .9));
	}

	/** In the last moment they fall like stones, and whoever stands below hears it. */
	private void rush(Vec3 at) {
		double near = near(at);
		hall.play(at, Clip.SHOT, lerp(.04, 1, near * near), rnd(.6, .72)).fade(.5);
		if (near > .6) {
			hall.play(at, Clip.SHOT, near, rnd(.75, .9)).fade(.4);
		}
	}

	/** It bores into the floor. The nearest ones are heard with everything there is, of the others one more the glass and another more the blow. */
	void strike(Vec3 at) {
		double near = near(at);
		boolean all = near > .75;
		boolean glass = chance(.6, 1);
		hall.play(at, Clip.SPIKE, 1, rnd(.5, .65));
		if (all || glass) {
			hall.play(at, Clip.CRUNCH, lerp(.4, .65, near), rnd(.55, .75));
			hall.play(at, Clip.PANE, lerp(.45, .65, near), rnd(.6, .9));
		}
		if (all || !glass) {
			hall.play(at, Clip.SPLIT, lerp(.35, .55, near), rnd(.6, .75));
			hall.play(at, Clip.EXPLOSION, lerp(.15, .4, near), rnd(.75, 1)).fade(.8);
		}
	}

	void crumble(Vec3 at, double strength) {
		crumbs.add(at, strength * lerp(.5, 1, near(at)));
	}

	private void playCrumbs(Vec3 at, double strength) {
		hall.play(at, Clip.RUBBLE, strength * .35, rnd(.75, 1.05));
		hall.play(at, Clip.FREEZE, strength * .5, rnd(.7, 1.1));
	}

	/** Somebody has struck one, and it flies back to her. */
	void back(Vec3 at) {
		hall.play(at, Clip.SPEAR_HIT, .65, rnd(.85, 1));
		hall.play(at, Clip.PANE, .6, rnd(.8, 1));
		hall.play(at, Clip.GUST, .5, rnd(.9, 1.1));
	}

	/** Something that was struck back hits her. */
	void hurt(Vec3 at, double strength) {
		hall.play(at, Clip.CRUNCH, strength * .8, rnd(.6, .7));
		hall.play(at, Clip.EXPLOSION, strength * .5, rnd(.65, .75)).fade(1.2);
		hall.play(at, Clip.LUB, strength * .8, .6);
	}
}
