package io.github.mchdf.mcutil.client.boss;

import static io.github.mchdf.mcutil.client.boss.Noise.floor;
import static io.github.mchdf.mcutil.client.boss.Noise.round;

/** Sums with the colours of the bars, which are plain RGB: whatever is on a bar covers what is behind it. */
final class Tint {
	private Tint() {
	}

	/** From {@code a} at 0 to {@code b} at 1. */
	static int mix(int a, int b, double k) {
		int red = a >> 16 & 0xFF;
		int green = a >> 8 & 0xFF;
		int blue = a & 0xFF;
		return round(red + ((b >> 16 & 0xFF) - red) * k) << 16 | round(green + ((b >> 8 & 0xFF) - green) * k) << 8
				| round(blue + ((b & 0xFF) - blue) * k);
	}

	/** Darker below 1, down to black at 0; lighter above it, up to white at 2. */
	static int lit(int color, double k) {
		return k > 1 ? mix(color, 0xFFFFFF, Math.min(1, k - 1)) : mix(0, color, k);
	}

	/** The colour at the share {@code k} of the way through the list. */
	static int pick(int[] list, double k) {
		return list[Math.clamp(floor(k * list.length), 0, list.length - 1)];
	}
}
