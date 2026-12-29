package io.github.mchdf.mcutil.client.shop;

/** Where the goods lie: seven of them from left to right, and the die at the end. */
final class Places {
	static final int REROLL = 7;
	static final int COUNT = 8;
	/** The line the goods stand on. */
	static final int BASE = 149;

	private static final int[] X = {61, 107, 153, 211, 257, 315, 361, 419};

	private Places() {
	}

	/** The middle of a place. */
	static int x(int place) {
		return X[place];
	}
}
