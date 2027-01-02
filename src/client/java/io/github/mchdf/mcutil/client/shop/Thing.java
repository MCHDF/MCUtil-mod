package io.github.mchdf.mcutil.client.shop;

import io.github.mchdf.mcutil.client.pixel.Colors;
import io.github.mchdf.mcutil.client.pixel.Icons;
import io.github.mchdf.mcutil.client.pixel.Image;
import io.github.mchdf.mcutil.client.pixel.Images;
import java.util.List;

/** Something to put on the counter: its picture, one pixel thick, or the die for new goods. */
record Thing(Image picture, List<Face> faces, int width, int height, Kind kind) {
	enum Kind {
		ITEM, CARD, DIE
	}

	/** Swords and axes by tier; the last two tiers are told apart by their colour only. */
	private static final String[] MATERIALS = {"stone", "iron", "diamond", "netherite", "netherite", "netherite"};
	private static final String[] ARMOR = {"leather", "chainmail", "iron", "diamond"};
	private static final int ITEM = 16;
	private static final int CARD_WIDTH = 16;
	private static final int CARD_HEIGHT = 20;

	private static Thing item(Image picture) {
		return new Thing(picture, Face.slab(picture), ITEM, ITEM, Kind.ITEM);
	}

	/** The picture of an item as {@link Icons#item} names it, 16 pixels to a side even if a resource pack has a finer one. */
	private static Image picture(String name) {
		Image picture = Icons.item(name);
		if (picture.width() == ITEM && picture.height() == ITEM) {
			return picture;
		}
		int[] argb = new int[ITEM * ITEM];
		for (int i = 0; i < argb.length; i++) {
			argb[i] = picture.at(i % ITEM * picture.width() / ITEM, i / ITEM * picture.width() / ITEM);
		}
		return new Image(ITEM, ITEM, argb);
	}

	static Thing weapon(String family, int tier) {
		return item(picture(switch (family) {
			case "sword", "axe" -> MATERIALS[Math.clamp(tier, 1, MATERIALS.length) - 1] + "_" + family;
			case "dagger" -> "mcutil:item/dagger";
			case "resonance" -> "echo_shard";
			default -> family;
		}));
	}

	static Thing armor(int tier) {
		return item(picture(ARMOR[Math.clamp(tier, 0, ARMOR.length - 1)] + "_chestplate"));
	}

	static Thing consumable(String id) {
		return item(Icons.consumable(id));
	}

	/** A power-up as a card: a dark face, its edge in the colour of its rarity and the picture of its kind in the middle. */
	static Thing power(String icon, int edge) {
		int[] argb = new int[CARD_WIDTH * CARD_HEIGHT];
		Image picture = picture(icon);
		for (int y = 0; y < CARD_HEIGHT; y++) {
			for (int x = 0; x < CARD_WIDTH; x++) {
				int in = Math.min(Math.min(x, CARD_WIDTH - 1 - x), Math.min(y, CARD_HEIGHT - 1 - y));
				boolean corner = (x == 0 || x == CARD_WIDTH - 1) && (y == 0 || y == CARD_HEIGHT - 1);
				int color = corner ? 0 : in == 0 ? edge : in == 1 ? Colors.mix(0xFF000000, edge, .45)
						: (x + y) % 4 == 0 && (y < 4 || y > 15) ? 0xFF3A2546 : 0xFF24162C;
				if (x >= 2 && x < 14 && y >= 4 && y < 16) {
					int over = picture.at(x, y - 2);
					color = over >>> 24 >= Surface.SOLID ? over | 0xFF000000 : color;
				}
				argb[y * CARD_WIDTH + x] = color;
			}
		}
		Image card = new Image(CARD_WIDTH, CARD_HEIGHT, argb);
		return new Thing(card, Face.slab(card), CARD_WIDTH, CARD_HEIGHT, Kind.CARD);
	}

	static Thing die() {
		return new Thing(Images.get("mcutil:textures/shop/die.png"), Face.box(0, 0, -4, -4, -4, 8, 8, 8), 32, 16, Kind.DIE);
	}
}
