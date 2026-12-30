package io.github.mchdf.mcutil.client.sound;

import io.github.mchdf.mcutil.MCUtil;
import java.util.Locale;
import net.minecraft.resources.Identifier;

/**
 * The recordings the mod's sounds are put together from. All of them are the game's own: {@code sounds.json} only names
 * them, one recording for each, so that its length and its note are known. The mod brings no sound of its own.
 *
 * <p>Those with a note can be played on another one ({@link #pitch}), up to an octave higher or lower. Notes are counted in
 * half tones, 60 being the C in the middle of a piano.
 */
public enum Clip {
	// Of the heart.
	LUB, DUB, THUD,
	// Bells, crystals and strings.
	/** Struck; it hums on this note. */
	BELL(54.8),
	/** Swells out of nothing for {@link #SWELLING} seconds and is gone at once. */
	BELL_SWELL(82),
	/** Amethyst breaks: C sharp, E, G sharp and B. */
	CRYSTAL_CS(85), CRYSTAL_E(88), CRYSTAL_GS(92), CRYSTAL_B(95),
	/** Amethyst is touched. */
	CRYSTAL_TAP(90), SHIMMER, HARP(66), VIBRAPHONE(66), XYLOPHONE(90), GLOCKENSPIEL(90), BASS(42),
	SCULK_CLICK,
	// The goat's horns: one holds a single note, the other a deep one with its fifth far above.
	HORN(60), HORN_DEEP(36),
	// Of the star.
	/** Air drawn in for {@link #INHALING} seconds, then cut off. */
	INHALE,
	/** Grows for {@link #CHARGING} seconds, then is cut off. */
	CHARGE,
	POWER_DOWN, DRAIN, SMASH, FLAP, TELEPORT, EXPLOSION, TOTEM, BLAST, THUNDER,
	// Of the shop.
	CLOTH, SAIL, SHUTTER, WOOD, IGNITE, LANTERN, FLAME, VOICE_YES, CHAIN, COINS, POP, PUT, DICE, TICK, STAMP;

	/** At its own pitch, how long this one takes to its loudest moment, at which it ends. */
	public static final double SWELLING = 1.94;
	public static final double INHALING = .79;
	public static final double CHARGING = 1.59;

	final Identifier id = MCUtil.id(name().toLowerCase(Locale.ROOT));
	private final double note;

	Clip() {
		this(Double.NaN);
	}

	Clip(double note) {
		this.note = note;
	}

	/** The pitch at which it sounds on this note. */
	public double pitch(double note) {
		return Math.pow(2, (note - this.note) / 12);
	}
}
