package io.github.mchdf.mcutil.client.gear;

import io.github.mchdf.mcutil.client.pixel.Colors;
import io.github.mchdf.mcutil.client.pixel.Icons;
import io.github.mchdf.mcutil.client.pixel.Image;
import io.github.mchdf.mcutil.client.pixel.Pixels;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/** The small pictures of the equipment window, 16 units to a side, each with a dark line around it. */
enum GearArt {
	POWERS("................ .......yy....... ......yooy...... .....yooooy..... ....yoo..ooy.... ...yoo....ooy... ....o......o.... "
			+ ".......yy....... ......yooy...... .....yooooy..... ....yoo..ooy.... ...yoo....ooy... ....o......o...."),
	BAG("................ ......uuuu...... .....uu..uu..... ...cccccccccc... ..cbbbbbbbbbbc.. ..cbaaaaaaaabc.. ..cbaaaaaaaabc.. "
			+ "..ccccyyyycccc.. ..cbbbbyybbbbc.. ..cbaaaaaaaabc.. ..cbaaaaaaaabc.. ..cbbbbbbbbbbc.. ...cccccccccc..."),
	FLAG("................ ...uwwwww....... ...uwwwwwwww.... ...uwwwwwwwwww.. ...uwwwwwwwwww.. ...uwwwwwwwwww.. ...uWWWwwwwwww.. "
			+ "...u...WWWwwww.. ...u......WWW... ...u............ ...u............ ...u............ ...u............ ..uuu..........."),
	// The boons, by the plugin's names for them, and a curse.
	HUNTER("................ ................ .....aaaaaaa.... ....abbbbbbbw... ...abb.....w.... ...ab.....w..... ...ab....w...... "
			+ "...ab...w....... ...ab..w........ ...ab.w......... ...abw.......... ....w..........."),
	STEEL("................ ................ ...1111111111... ...1222332224... ...1222332224... ...1222332224... ...1333333334... "
			+ "...1222332224... ...1222332224... ....12233224.... ....12233224.... .....422334..... ......4334...... .......44......."),
	HASTE("................ ................ ...........111.. .........11112.. ........11122... .......111222... ......111222.... "
			+ ".....111222..... .....11222...... ....112224...... ....12224....... ....1244........ ...44........... ..4............."),
	LUCK("................ ................ ....gg....gg.... ...gggg..gggg... ...gggGggGggg... ....ggGGGGgg.... ......GGGG...... "
			+ "....ggGGGGgg.... ...gggGggGggg... ...gggg..gggg... ....gg.G..gg.... .......G........ ........G......."),
	BLOOD("................ ................ .......r........ .......rr....... ......rrrr...... .....rrrrr...... .....rrrrrr..... "
			+ "....rrwrrrrr.... ....rwrrrrrR.... ....rwrrrrrR.... ....rrrrrrRR.... .....rrrrRR..... ......RRRR......"),
	CURSE("................ ................ ....wwwwwwww.... ...wwwwwwwwwW... ...wwwwwwwwwW... ...wkkwwwkkwW... ...wkkwwwkkwW... "
			+ "...wwwwkwwwwW... ....wwwwwwwW.... .....wkwkwW..... .....wkwkwW.....");

	private static final int LINE = 0xFF120A0D;
	private static final Map<Character, Integer> PALETTE = new HashMap<>(Map.of('a', 0xFFA86C42, 'b', 0xFF8E5834, 'c', 0xFF704428,
			'u', 0xFF543220, 'w', Colors.TEXT, 'W', Colors.SOFT, 'y', Colors.GOLD, 'o', 0xFFF29A2E, 'k', LINE));

	static {
		PALETTE.putAll(Map.of('1', 0xFFECEEF2, '2', 0xFFD0D4DB, '3', 0xFFACB1BC, '4', 0xFF808593, 'g', Colors.GREEN, 'G', 0xFF5E9E58,
				'r', 0xFFE03A44, 'R', 0xFF963844));
	}

	/** The dye vanilla gives to leather nobody has dyed. */
	private static final int LEATHER = 0xFFA06540;

	private final String rows;

	GearArt(String rows) {
		this.rows = rows;
	}

	/** The picture of a boon by its id, or of a curse. */
	static GearArt boon(String id) {
		try {
			return valueOf(id.toUpperCase(Locale.ROOT));
		} catch (IllegalArgumentException e) {
			return HUNTER;
		}
	}

	void draw(Pixels on, int x, int y) {
		Pixels drawn = new Pixels(18, 18);
		drawn.art(rows, PALETTE, 1, 1);
		outlined(on, drawn, x, y);
	}

	/** An item as it looks in a slot, from the game's own textures or a resource pack's, or a picture of the mod's own; see {@link Icons#item}. */
	static void item(Pixels on, String item, int x, int y) {
		Pixels drawn = new Pixels(18, 18);
		if (item.startsWith("leather_")) {
			lay(drawn, item, LEATHER);
			lay(drawn, item + "_overlay", 0xFFFFFFFF);
		} else {
			lay(drawn, item, 0xFFFFFFFF);
		}
		outlined(on, drawn, x, y);
	}

	private static void lay(Pixels on, String texture, int tint) {
		Image image = Icons.item(texture);
		// An animated texture has its frames below each other.
		on.image(image, 0, 0, image.width(), image.width(), 1, 1, 16, 16, tint);
	}

	private static void outlined(Pixels on, Pixels drawn, int x, int y) {
		drawn.outline(1, LINE);
		on.draw(drawn, x - 1, y - 1);
	}
}
