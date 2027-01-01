package io.github.mchdf.mcutil.client.queen;

import java.util.Arrays;

/** What light draws on the floor, as the shaders read it: four numbers for each thing. */
final class Floor {
	/** Her gaze: where it looks, how wide, how strong it burns or warns. */
	final double[] gaze = new double[4];
	/** How much of the light under her there is. */
	double under = 1;
	/** Two rings (three have room): x, z, how far, how strong. */
	final double[] rings = new double[12];
	/** Where a crystal comes down: x, z, how soon, and once it sticks how much of the glow is left. */
	final double[] marks = new double[48];
	/** Once she has awakened: how much of the white floor there is, how far it has turned, how strongly it beats. */
	final double[] base = new double[4];
	/** The star between the crystals: which step, turned by, how far it is drawn, how it burns. */
	final double[] star = new double[4];
	/** Her flower: how many arms, turned by, how far out, which way and how strong. */
	final double[] rose = new double[4];
	/** Where the stars come down, 24 of them: x and z from the middle, how soon, how long ago. */
	final double[] fall = new double[96];
	/** Under the black hole: how much of it, how far the calm place reaches, how strongly it draws, how far the wall of the burst has come. */
	final double[] pit = new double[4];
	/** The three hands: where to, half as wide, how much of them, how long. */
	final double[] clock = new double[12];

	static void clear(double[] numbers) {
		Arrays.fill(numbers, 0);
	}

	static void set(double[] numbers, int at, double... four) {
		System.arraycopy(four, 0, numbers, at, four.length);
	}
}
