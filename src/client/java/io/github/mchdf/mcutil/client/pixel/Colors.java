package io.github.mchdf.mcutil.client.pixel;

/** The colours all dungeon screens share, as ARGB, and small sums with colours. */
public final class Colors {
	public static final int INK = 0xFF150B0F;
	public static final int BONE = 0xFFE4D6C0;
	public static final int TEXT = 0xFFF1E6D3;
	public static final int SOFT = 0xFFC9B9AE;
	public static final int DIM = 0xFF8D7B75;
	public static final int DEEP = 0xFF4A3A40;
	public static final int RED = 0xFFFF8A86;
	public static final int GOLD = 0xFFFFD66B;
	public static final int VIOLET = 0xFFD3AEFF;
	public static final int BLUE = 0xFF93B8FF;
	public static final int GREEN = 0xFF9BE08F;

	/** The four depth zones, shallow to abyss, by the plugin's names and the colours of the design. */
	private static final int[] ZONES = {0xFF8FD07A, 0xFF8FB8FF, 0xFFD3AEFF, 0xFFFF8A86};
	private static final String[] ZONE_NAMES = {"얕은 곳", "중간", "깊은 곳", "심연"};

	private Colors() {
	}

	/** 0 to 3 for the depth, as the plugin's {@code Depth.zone} splits it. */
	public static int zoneIndex(int depth) {
		return depth <= 2 ? 0 : depth <= 4 ? 1 : depth <= 8 ? 2 : 3;
	}

	public static int zone(int depth) {
		return ZONES[zoneIndex(depth)];
	}

	public static String zoneName(int depth) {
		return ZONE_NAMES[zoneIndex(depth)];
	}

	/** {@code "#RRGGBB"} or {@code "#RRGGBBAA"} as the designs write it. */
	public static int hex(String css) {
		long value = Long.parseLong(css.substring(1), 16);
		return css.length() == 9 ? (int) ((value & 0xFF) << 24 | value >> 8) : (int) (0xFF000000L | value);
	}

	/** The colour with its own alpha times {@code alpha}, 0 to 1. */
	public static int alpha(int argb, double alpha) {
		return (int) Math.round((argb >>> 24) * Math.clamp(alpha, 0, 1)) << 24 | argb & 0xFFFFFF;
	}

	/** From {@code a} at 0 to {@code b} at 1, each channel by itself. */
	public static int mix(int a, int b, double t) {
		t = Math.clamp(t, 0, 1);
		int out = 0;
		for (int shift = 0; shift < 32; shift += 8) {
			int from = a >>> shift & 0xFF;
			int to = b >>> shift & 0xFF;
			out |= (int) Math.round(from + (to - from) * t) << shift;
		}
		return out;
	}
}
