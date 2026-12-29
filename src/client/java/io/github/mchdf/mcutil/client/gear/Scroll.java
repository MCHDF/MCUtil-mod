package io.github.mchdf.mcutil.client.gear;

/** How far something too long for its place has been moved up. */
final class Scroll {
	private int at;
	private int max;

	int at() {
		return at;
	}

	int max() {
		return max;
	}

	/** Says how long the content is and how much of it shows. */
	void fit(int length, int shown) {
		max = Math.max(0, length - shown);
		by(0);
	}

	/** Moves it on, as far as it goes. Returns whether it moved. */
	boolean by(int distance) {
		int before = at;
		at = Math.clamp(at + distance, 0, max);
		return at != before;
	}

	void reset() {
		at = 0;
	}
}
