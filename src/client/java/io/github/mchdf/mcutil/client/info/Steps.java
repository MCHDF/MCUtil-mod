package io.github.mchdf.mcutil.client.info;

import io.github.mchdf.mcutil.client.pixel.Colors;

/** The colours of the stair that stands for the floors of a run, small under the map and large on the card. */
final class Steps {
	/** Floors already behind the party. */
	static final int DONE = Colors.DIM;
	static final int DONE_EDGE = 0xFFB5A49B;
	/** Floors still to come, under the map. */
	static final int AHEAD = Colors.DEEP;
	static final int AHEAD_EDGE = 0xFF6B5659;

	/** Under the map: how wide a step is, how far down the next one lies and how high the last one stands. */
	static final int WIDTH = 6;
	static final int DROP = 2;
	static final int BASE = 3;

	private Steps() {
	}
}
