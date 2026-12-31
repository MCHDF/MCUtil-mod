package io.github.mchdf.mcutil.client.boss;

import io.github.mchdf.mcutil.net.Wire;

/**
 * What makes one boss's bar its own: the thing it is made of, how the health in it flows, what flies off it and
 * how it ends. {@link Painter} puts the parts together and adds what all bars have in common.
 *
 * <p>{@code t} is the bar's own time in milliseconds, see {@link Moment#now}.
 */
abstract class Skin implements Look {
	/** Of the boss's name. */
	int color;
	/** Three shades of the piece between the face and the trough, light to dark, or null where there is none. */
	int[] collar;
	/** The empty trough. */
	int pit;
	/** Health that was just lost. */
	int ghost;
	Face face;
	/** The middle of the face. */
	int headX;
	int headY;
	/** What flies off the bar, and how fast it falls; below 0 it rises. */
	Stamp[] bits;
	double gravity = 60;
	Ending ending;

	Face face(boolean awakened) {
		return face;
	}

	@Override
	public Brush brush(Sheet on, boolean awakened) {
		return new Painter(on, this, face(awakened).image());
	}

	@Override
	public Words words(Wire.Boss boss, Moment s) {
		return Words.of(boss, color);
	}

	@Override
	public int faceLeft(boolean awakened) {
		return headX - face(awakened).width() / 2 - 3;
	}

	/** The thing the bar is made of, around the trough. */
	abstract void body(Sheet on, double t, Moment s);

	/** The colour of the health at a pixel of the trough. */
	abstract int fill(int x, int y, double t, Moment s);

	/** How far the front of the health reaches past its exact place in this row. */
	abstract double edge(int y, double t, Moment s);

	/** Drawn on top of the health. */
	void over(Sheet on, double t, Moment s) {
	}

	/** Loose bits, drawn last and without an outline. */
	void air(Sheet on, double t, Moment s) {
	}

	/**
	 * The big effect of an entrance, a new phase or a rage; {@code a} runs from 0 to 1, {@code mark} is the place
	 * of the phase that just broke.
	 *
	 * @return how far the whole bar is pushed to the side
	 */
	abstract int surge(Sheet on, double a, Moment s, double mark);
}
