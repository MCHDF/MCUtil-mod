package io.github.mchdf.mcutil.client.boss;

import io.github.mchdf.mcutil.client.pixel.Image;
import io.github.mchdf.mcutil.client.pixel.Images;
import io.github.mchdf.mcutil.client.pixel.Pixels;
import java.util.ArrayList;
import java.util.List;

/**
 * A mob's face seen from the front, put together from the front sides of its head in the mob's own textures, one
 * pixel for one pixel of the texture. A resource pack that repaints the mob changes the face as well.
 */
final class Face {
	private record Part(String texture, int size, int u, int v, int w, int h, int x, int y, boolean mirrored) {
	}

	private final int width;
	private final int height;
	private final int scale;
	private final List<Part> parts = new ArrayList<>();
	private String texture;
	private int size;

	/** {@code scale} is how many times the face is enlarged on the bar. */
	Face(int width, int height, int scale) {
		this.width = width;
		this.height = height;
		this.scale = scale;
	}

	/** The parts after this come from this texture, which is {@code size} pixels wide in the game itself. */
	Face from(String name, int size) {
		texture = "minecraft:textures/entity/" + name + ".png";
		this.size = size;
		return this;
	}

	/** Lays a piece of the texture on the face at {@code x y}, over the parts before it. */
	Face part(int u, int v, int w, int h, int x, int y) {
		parts.add(new Part(texture, size, u, v, w, h, x, y, false));
		return this;
	}

	/** The same, seen in a mirror. */
	Face mirrored(int u, int v, int w, int h, int x, int y) {
		parts.add(new Part(texture, size, u, v, w, h, x, y, true));
		return this;
	}

	/** How wide the face is on the bar. */
	int width() {
		return width * scale;
	}

	/** The face as large as on the bar; its pixels are either empty or solid. */
	Image image() {
		Pixels small = new Pixels(width, height);
		for (Part part : parts) {
			Image from = Images.get(part.texture);
			for (int j = 0; j < part.h; j++) {
				for (int i = 0; i < part.w; i++) {
					int u = part.u + (part.mirrored ? part.w - 1 - i : i);
					// A finer texture of a resource pack: its pixel in the middle of the one the game has there.
					small.dot(part.x + i, part.y + j, from.at((2 * u + 1) * from.width() / (2 * part.size),
							(2 * (part.v + j) + 1) * from.width() / (2 * part.size)));
				}
			}
		}
		int[] large = new int[width * scale * height * scale];
		for (int i = 0; i < large.length; i++) {
			int color = small.argb[i / (width * scale) / scale * width + i % (width * scale) / scale];
			large[i] = color >>> 24 == 0 ? 0 : color | 0xFF000000;
		}
		return new Image(width * scale, height * scale, large);
	}
}
