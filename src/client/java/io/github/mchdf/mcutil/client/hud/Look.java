package io.github.mchdf.mcutil.client.hud;

import io.github.mchdf.mcutil.net.Wire;
import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * Everything the still parts of the HUD show at one moment. As long as two of them are equal nothing needs to be
 * painted again.
 *
 * @param keys         the names of the keys: consumables 1-4, then the relic
 * @param slots        four consumables, null where a slot is empty
 * @param pressed      the slot that was just used, or -1
 * @param waiting      no consumable can be used yet
 * @param relic        the relic's id, or null
 * @param ready        the relic can be used
 * @param flash        it has just become ready
 * @param relicShade   how many of the relic slot's 20 rows are still dark
 * @param relicSeconds the seconds until it is ready, 0 for no number
 * @param gain         silver just picked up, 0 for none
 */
public record Look(List<String> keys, List<Wire.@Nullable Slot> slots, int pressed, boolean waiting, @Nullable String relic, boolean ready,
		boolean flash, int relicShade, int relicSeconds, int silver, int gain, int health, int maxHealth, int absorption) {
}
