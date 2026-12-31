package io.github.mchdf.mcutil.client.queen;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * One engraving, lines of light in dark glass, and where it stands on its sheet: the room's, {@link #ROOM_WIDE} by
 * {@link #ROOM_HIGH} texels, or hers, {@link #HERS_WIDE} by {@link #HERS_HIGH}. The sheets are drawn anew many times a second, and
 * everything of glass takes its face from there.
 *
 * @param kind which engraving it is: 0 floor, 1 wall, 2 to 4 far cubes, 5 pillar, 6 ceiling on the room's sheet; on hers 0 gown,
 *     1 tier, 2 fin, 3 crystal, 4 heart, 5 hand, 6 veil, and from 10 on those of the room's sheet
 */
record Engraving(int x, int y, int wide, int high, int kind, double seed) {
	static final int ROOM_WIDE = 1024;
	static final int ROOM_HIGH = 512;
	/** So many texels round an engraving are painted too, for the smaller pictures of the sheet. */
	static final int ROOM_BORDER = 8;
	static final int HERS_WIDE = 512;
	static final int HERS_HIGH = 192;
	static final int HERS_BORDER = 4;
	/** By name: floor, ceil, wall, pillar, face0 to face8. */
	static final Map<String, Engraving> ROOM = new HashMap<>();
	/** gown0 to gown2, tier0 to tier2, fin0 and fin1, heart0, heart1, hand0, hand1, veil0, veil1, box0, box1, hour0 to hour11. */
	static final Map<String, Engraving> HERS = new HashMap<>();

	static {
		ROOM.put("floor", new Engraving(8, 8, 304, 304, 0, .5));
		ROOM.put("ceil", new Engraving(328, 8, 304, 304, 6, .5));
		ROOM.put("wall", new Engraving(8, 328, 304, 112, 1, .5));
		ROOM.put("pillar", new Engraving(328, 328, 16, 112, 5, .5));
		for (int i = 0; i < 9; i++) {
			ROOM.put("face" + i, new Engraving(648 + 112 * (i % 3), 8 + 112 * (i / 3), 96, 96, 2 + i % 3, List.of(.13, .47, .81).get(i / 3)));
		}
		double[] three = {.15, .5, .85};
		for (int i = 0; i < 3; i++) {
			HERS.put("gown" + i, new Engraving(8 + 32 * i, 8, 24, 88, 0, three[i]));
			HERS.put("tier" + i, new Engraving(104 + 32 * i, 8, 24, 48, 1, three[i]));
		}
		double[] two = {.3, .7};
		for (int i = 0; i < 2; i++) {
			HERS.put("fin" + i, new Engraving(200 + 24 * i, 8, 16, 48, 2, two[i]));
			HERS.put("heart" + i, new Engraving(104 + 24 * i, 64, 16, 16, 4, two[i]));
			HERS.put("hand" + i, new Engraving(152 + 32 * i, 64, 24, 24, 5, two[i]));
			HERS.put("veil" + i, new Engraving(216 + 40 * i, 64, 32, 96, 6, two[i]));
			HERS.put("box" + i, new Engraving(296 + 104 * i, 64, 96, 96, 12 + i, .5));
		}
		for (int i = 0; i < 12; i++) {
			HERS.put("hour" + i, new Engraving(248 + 16 * i, 8, 8, 48, 3, (i + .5) / 12));
		}
	}

	/** Where one of hers stands: x, y, how wide, how high. */
	static double[] rect(String name) {
		Engraving e = HERS.get(name);
		return new double[] {e.x, e.y, e.wide, e.high};
	}
}
