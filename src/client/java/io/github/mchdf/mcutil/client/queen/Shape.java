package io.github.mchdf.mcutil.client.queen;

import io.github.mchdf.mcutil.client.fx.Maths;
import io.github.mchdf.mcutil.net.QueenActs;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.phys.Vec3;

/** What she is put together from, counted in her own space: x to her side, y up, z to where she looks, all in blocks. */
final class Shape {
	/** Where her eye is as long as she wears her dress, and how large. */
	static final double HEAD_Y = QueenActs.EYE_Y;
	static final double EYE_R = 1.25;
	static final Vec3 HEART = new Vec3(0, 5.02, .10);
	/** Where the black sun stands in the sky, seen from anywhere. */
	static final Vec3 SKY = new Vec3(0, .26067, -.96543);

	/**
	 * A plate of her dress. There are three rows of them, the {@code tier}s, each with {@code of} plates.
	 *
	 * @param name its engraving
	 * @param angle where round her it hangs, 0 before her
	 * @param curve how late it spreads on its way down
	 * @param top half its width at the top
	 * @param rows into how many pieces it is cut to bend
	 * @param fill how much of its share of the round it fills
	 */
	record Plate(int tier, int i, int of, String name, double angle, double topR, double topY, double hemR, double hemY, double curve, double top, int rows, double fill) {
	}

	/** One rib of her bodice. */
	record Rib(int i, double angle) {
	}

	/** One fin of the collar behind her head; {@code side} is −1 or 1. */
	record Fin(int i, int side, double angle, double length) {
	}

	/** One crystal of her crown, for one hour of the clock; {@code angle} 0 is upright. */
	record Hour(double angle, double length) {
	}

	static final List<Plate> PLATES = new ArrayList<>();
	static final List<Rib> BODICE = new ArrayList<>();
	static final List<Fin> FAN = new ArrayList<>();
	static final List<Hour> CROWN = new ArrayList<>();

	static {
		tier(0, "tier", 8, .44, 4.66, 1.36, 2.86, 1.6, .15, .5, 5, 1.04);
		tier(1, "tier", 10, .46, 4.36, 2.02, 1.78, 1.6, .15, 0, 5, 1.03);
		tier(2, "gown", 12, .42, 4.42, 2.95, .32, 1.9, .13, .5, 8, 1.02);
		for (int i = 0; i < 7; i++) {
			BODICE.add(new Rib(i, (52 + i * 256 / 6.0) * Maths.RAD));
		}
		double[][] fins = {{34, 2.9}, {53, 3.15}, {72, 3.1}, {91, 2.75}, {110, 2.25}};
		for (int i = 0; i < fins.length; i++) {
			for (int side = -1; side < 2; side += 2) {
				FAN.add(new Fin(i, side, fins[i][0] * side * Maths.RAD, fins[i][1]));
			}
		}
		for (int i = 0; i < 12; i++) {
			double angle = (i - 5.5) * 14.2 * Maths.RAD;
			double c = Math.cos(angle);
			CROWN.add(new Hour(angle, (.85 + 1.35 * c * c) * (i % 2 == (i < 6 ? 1 : 0) ? 1 : .66)));
		}
	}

	private static void tier(int tier, String name, int n, double topR, double topY, double hemR, double hemY, double curve, double top, double off, int rows, double fill) {
		int[] four = {0, 1, 2, 1};
		for (int i = 0; i < n; i++) {
			PLATES.add(new Plate(tier, i, n, name + (tier == 2 ? four[i % 4] : (i * 2 + tier) % 3), (i + off) / n * Maths.TAU, topR, topY, hemR, hemY, curve, top, rows, fill));
		}
	}

	private Shape() {
	}
}
