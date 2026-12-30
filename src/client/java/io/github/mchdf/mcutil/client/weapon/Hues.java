package io.github.mchdf.mcutil.client.weapon;

import io.github.mchdf.mcutil.client.fx.Light;

/** The lights of the weapons and their traits that do not depend on the tier. */
final class Hues {
	static final Light WHITE = Light.of(0xFFF6E6, 2);
	/** 삼지창. */
	static final Light SEA = Light.of(0x4FE6D8, 1.5);
	static final Light FOAM = Light.of(0xD8FFFB, 1.4);
	/** 공명포, and its echo. */
	static final Light WAVE = Light.of(0x29DFEB, 1.7);
	static final Light ECHO = Light.of(0xB57BFF, 1.7);
	static final Light FIRE = Light.rgb(2.2, .62, .10);
	static final Light FLAME = Light.rgb(2.4, 1.2, .3);
	static final Light BLOOD = Light.rgb(1.7, .05, .07);
	static final Light ICE = Light.rgb(.55, 1.15, 1.9);
	static final Light SPARK = Light.rgb(.75, 1.35, 2.3);
	static final Light WIND = Light.of(0xE8F0FF, 1);
	static final Light STONE = Light.rgb(.20, .19, .21);

	private Hues() {
	}
}
