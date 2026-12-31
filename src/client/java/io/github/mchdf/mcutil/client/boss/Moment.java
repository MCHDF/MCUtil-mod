package io.github.mchdf.mcutil.client.boss;

import java.util.ArrayList;
import java.util.List;

/**
 * Everything about a boss bar at one moment. Lengths of health are in pixels of the trough, shares go from 0 to
 * 1, and whatever happened is given as the milliseconds since then, {@link #LONG_AGO} if it never did.
 */
final class Moment {
	static final double LONG_AGO = 1e9;

	/** Health lost at one blow, {@code at} that time of {@link #now}: what lay between {@code from} and {@code to}. Each has a {@code seed} of its own. */
	record Hit(double at, double from, double to, int seed) {
		/** After so long nothing is to be seen of it any more. */
		static final double LASTS = 1700;
	}

	/** The clock in milliseconds. The skins get another one, which runs slow while the boss reels and fast in a rage. */
	double now;
	/** The health, and how far the part just lost still glows. */
	double hp;
	double ghost;
	/** The shares of health at which the next phases begin, and the phase, counted from 1. */
	double[] bounds = {};
	int phase = 1;
	double shield;
	/** How full the stagger gauge is, below 0 for no gauge, and how full it was when an awakened boss came to its last phase. */
	double stagger = -1;
	double before = -1;
	/** How far the bar has unfolded. */
	double open = 1;
	/** How far it has fallen apart after the boss's death. */
	double gone;
	boolean groggy;
	boolean enraged;
	/** An awakened boss is in its last phase. */
	boolean awake;
	/** Lost health may make the whole bar flash, but not again within .6 seconds. */
	boolean flash;
	/** Nothing may shake or tilt. */
	boolean calm;

	double entered = LONG_AGO;
	double hit = LONG_AGO;
	double broke = LONG_AGO;
	double raged = LONG_AGO;
	double stunned = LONG_AGO;
	double woke = LONG_AGO;
	/** Below 0 as long as the boss lives. */
	double dead = -1;
	/** The latest blows, the last one at the end. */
	final List<Hit> hits = new ArrayList<>();
	/** Another number for every hit, so its splinters fly another way. */
	int seed = 1;

	/** 1 right after a hit, gone within half a second. */
	double jolt() {
		return hit < 460 ? Math.pow(1 - hit / 460, 1.5) : 0;
	}

	/** How far the big effect of an entrance, a broken phase or a rage has got, 1 when none is running. */
	double surge() {
		return Math.min(1, Math.min(Math.min(broke, raged), entered) / 1300);
	}

	/** The same for the skins' own parts in it: 0 when none is running. */
	double wave() {
		double surge = surge();
		return surge < 1 ? surge : 0;
	}
}
