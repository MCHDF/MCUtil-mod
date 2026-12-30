package io.github.mchdf.mcutil.dev;

import io.github.mchdf.mcutil.client.pixel.Colors;
import io.github.mchdf.mcutil.client.pixel.PixelFont;

/** The three pixel fonts, as an example of a scene. */
public final class FontScenes {
	private FontScenes() {
	}

	public static void add(Preview preview) {
		preview.scene("font", 160, 60, (on, t) -> {
			on.text(PixelFont.NORMAL, "3/4층 · 2회차 가호 ✕ −4", 6, 14, Colors.TEXT);
			on.text(PixelFont.BOLD, "D7 깊은 곳 1234567890", 6, 30, Colors.zone(7));
			on.text(PixelFont.SMALL, "쓰러짐 · 관전 중 (+4)", 6, 44, Colors.RED);
			on.outline(1, Colors.INK);
		});
	}
}
