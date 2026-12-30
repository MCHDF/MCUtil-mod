package io.github.mchdf.mcutil.client.hud;

import io.github.mchdf.mcutil.client.sound.Clip;
import io.github.mchdf.mcutil.client.sound.Sounds;

/** Lets the heart be heard that the outline of the {@link Vessel} shows: the less HP is left, the louder. */
final class Heartbeat {
	/** A recorded beat is felt this long after its start, so it has to begin before the outline lights up. */
	private static final double LEAD = .10;
	private static final double LUB = 1.15;
	private static final double DUB = 1.3;
	/** The first beats are there to be noticed, those after them only to stay. */
	private static final int WARNING = 3;

	private double before = Double.NaN;
	private int beats;

	void step(HudModel model, double now) {
		if (!model.low()) {
			beats = 0;
		} else if (!Double.isNaN(before)) {
			boolean lub = due(now, -LEAD / LUB);
			if (lub) {
				beats++;
			}
			double volume = .45 + .35 * model.danger() + (beats <= WARNING ? .2 : 0);
			if (lub) {
				Sounds.inside(Clip.LUB, volume, LUB);
				Sounds.inside(Clip.THUD, volume * .5, .5);
			}
			if (due(now, Vessel.SECOND - LEAD / DUB) && beats > 0) {
				Sounds.inside(Clip.DUB, volume * .7, DUB);
				Sounds.inside(Clip.THUD, volume * .3, .6);
			}
		}
		before = now;
	}

	/** Whether this moment of every second has just gone by. */
	private boolean due(double now, double moment) {
		return Math.floor(now - moment) > Math.floor(before - moment);
	}
}
