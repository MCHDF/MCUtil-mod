package io.github.mchdf.mcutil.client.map;

import org.jspecify.annotations.Nullable;

/** The minimap's pictures: nine by nine pixels, one letter X for each that is drawn. */
public final class MapIcons {
	static final String FIGHT = "X.......X XX.....XX .XX...XX. ..XX.XX.. ...XXX... X..XXX..X .XXX.XXX. .XX...XX. X.X...X.X";
	private static final String TREASURE = "......... .XXXXXXX. XXXXXXXXX XXXXXXXXX ......... XXX...XXX XXXX.XXXX XXXXXXXXX XXXXXXXXX";
	private static final String SHOP = "..XX.XX.. ...XXX... ......... ..XXXXX.. .XXXXXXX. XXX.XXXXX XX.XXXXXX XXXXXXXXX .XXXXXXX.";
	private static final String SECRET = "......... ......... ..XXXXX.. .XXX.XXX. XXXX.XXXX .XXX.XXX. ..XXXXX.. ......... .........";
	private static final String BOSS = "X.......X XX.XXX.XX .XXXXXXX. .XXXXXXX. .X..X..X. .X..X..X. .XXXXXXX. ..XXXXX.. ..X.X.X..";
	private static final String START = "......... .......XX .......XX .....XXXX .....XXXX ...XXXXXX ...XXXXXX .XXXXXXXX .XXXXXXXX";

	/** The secret room's eye before it is fully open. */
	static final String EYE_SHUT = "......... ......... ......... ......... XXXXXXXXX .X..X..X. ......... ......... .........";
	static final String EYE_HALF = "......... ......... ......... ..XXXXX.. XXXX.XXXX ..XXXXX.. ......... ......... .........";
	/** The eye sockets of the boss's skull. */
	static final String SOCKETS = "......... ......... ......... ......... ..XX.XX.. ..XX.XX.. ......... ......... .........";

	private MapIcons() {
	}

	/** The picture of a room type, or null for a combat room, which has one only while there is a fight left. */
	public static @Nullable String of(String type) {
		return switch (type) {
			case "START" -> START;
			case "SHOP" -> SHOP;
			case "TREASURE" -> TREASURE;
			case "SECRET" -> SECRET;
			case "BOSS" -> BOSS;
			default -> null;
		};
	}
}
