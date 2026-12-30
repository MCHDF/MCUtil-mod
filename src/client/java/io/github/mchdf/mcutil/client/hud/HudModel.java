package io.github.mchdf.mcutil.client.hud;

import io.github.mchdf.mcutil.net.Wire;
import java.util.Arrays;
import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * What the HUD knows, and what that means right now: it counts the waits down between the server's messages and
 * remembers for a moment what was lost, gained and pressed. Times are the HUD clock's seconds.
 */
public final class HudModel {
	public static final int SLOTS = 4;

	/** Lost HP stays visible as a pale band this long after the last hit. */
	private static final double GHOST = .7;
	private static final double GAIN = .9;
	private static final double PRESS = .22;
	private static final double FLASH = .35;
	/** At this share of the HP the heartbeat starts. */
	private static final double LOW = .3;
	/** The rows of the relic's slot. */
	private static final int SHADE = 20;

	private Wire.@Nullable Hud said;
	private double saidAt;
	private double health;
	private double maxHealth = 1;
	private double absorption;
	private double ghost;
	private double ghostUntil;
	private int gain;
	private double gainUntil;
	private int pressed;
	private double pressedUntil;
	private double readyAt = Double.NEGATIVE_INFINITY;

	/** Takes in the server's word on slots, relic and silver. */
	public void take(Wire.Hud hud, double now) {
		if (said != null && hud.silver() > said.silver()) {
			gain = (now < gainUntil ? gain : 0) + hud.silver() - said.silver();
			gainUntil = now + GAIN;
		}
		if (hud.relic() != null && hud.relic().cooldown() > 0) {
			readyAt = now + hud.relic().cooldown();
		} else if (said != null && full(hud.relic()) && !full(said.relic())) {
			readyAt = now;
		}
		said = hud;
		saidAt = now;
	}

	/** Takes in the player's own HP. */
	public void health(double health, double maxHealth, double absorption, double now) {
		if (health < this.health) {
			ghost = Math.max(ghost(now), this.health);
			ghostUntil = now + GHOST;
		}
		this.health = health;
		this.maxHealth = Math.max(1, maxHealth);
		this.absorption = absorption;
	}

	private double ghost(double now) {
		return now < ghostUntil ? Math.max(ghost, health) : health;
	}

	/** Whether the slot holds something that can be used now. */
	public boolean usable(int slot, double now) {
		return slot(slot) != null && !waiting(now);
	}

	/** Lights the slot up, because its key was pressed. */
	public void press(int slot, double now) {
		pressed = slot;
		pressedUntil = now + PRESS;
	}

	/** Forgets everything, for the next time in the dungeon. */
	public void clear() {
		said = null;
		health = ghostUntil = gainUntil = pressedUntil = 0;
		readyAt = Double.NEGATIVE_INFINITY;
	}

	Wire.@Nullable Slot slot(int slot) {
		return said == null || said.slots() == null || slot >= said.slots().size() ? null : said.slots().get(slot);
	}

	private boolean waiting(double now) {
		return said != null && now - saidAt < said.shared();
	}

	/** Whether the HP is so low that the heartbeat shows. */
	public boolean low() {
		return health > 0 && health < maxHealth && health / maxHealth <= LOW;
	}

	/** How bad it is while the HP is {@link #low}: 0 at first, towards 1 with the last drop. */
	double danger() {
		return 1 - Math.clamp(health / maxHealth / LOW, 0, 1);
	}

	/** The share of the vessel that is full. */
	double share() {
		return Math.clamp(health / maxHealth, 0, 1);
	}

	/** The share that was full before the last hit, for a moment after it. */
	double ghostShare(double now) {
		return Math.clamp(ghost(now) / maxHealth, 0, 1);
	}

	double absorptionShare() {
		return Math.min(1 - share(), absorption / maxHealth);
	}

	/** Whether it has cells and all of them are full. */
	private static boolean full(Wire.@Nullable Relic relic) {
		return relic != null && relic.chargeOf() > 0 && relic.charge() >= relic.chargeOf();
	}

	/** How many rows of the relic's slot are dark: its wait, or the cells that are still empty. */
	private static int shade(Wire.Relic relic, double left) {
		double dark = relic.spent() ? 1 : left > 0 ? left / relic.cooldownOf() : relic.chargeOf() > 0 ? 1 - (double) relic.charge() / relic.chargeOf() : 0;
		return (int) Math.round(SHADE * Math.min(1, dark));
	}

	public Look look(List<String> keys, double now) {
		Wire.Relic relic = said == null ? null : said.relic();
		double left = relic == null ? 0 : Math.max(0, relic.cooldown() - (now - saidAt));
		boolean ready = relic != null && left <= 0 && !relic.spent() && relic.charge() >= relic.chargeOf();
		return new Look(keys, Arrays.asList(slot(0), slot(1), slot(2), slot(3)), now < pressedUntil ? pressed : -1, waiting(now),
				relic == null ? null : relic.id(), ready, ready && now >= readyAt && now < readyAt + FLASH,
				relic == null ? 0 : shade(relic, left), (int) Math.ceil(left),
				said == null ? 0 : said.silver(), now < gainUntil ? gain : 0, (int) Math.ceil(health), (int) Math.ceil(maxHealth),
				(int) Math.ceil(absorption));
	}
}
