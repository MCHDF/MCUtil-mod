package io.github.mchdf.mcutil.client.hud;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.mchdf.mcutil.client.Link;
import io.github.mchdf.mcutil.client.Session;
import io.github.mchdf.mcutil.client.gui.Hud;
import io.github.mchdf.mcutil.client.pixel.PixelFont;
import io.github.mchdf.mcutil.net.Wire;
import java.util.List;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;

/**
 * The keys of the HUD while playing in the dungeon, whatever the player has bound them to: the first four hotbar keys
 * use a consumable at once, or throw it away while the drop key is held. The weapon stays in the hand, so the other
 * hotbar keys, the wheel and the drop key alone do nothing. The relic's key is the vanilla one for swapping hands.
 * Where the hotbar is left to the game ({@link Session#dungeonHotbar}), so are all of these but the relic's.
 */
final class SlotKeys {
	/** The slot of the weapon. */
	private static final int WEAPON = 0;
	/** The widest name a key's plate has room for, in the letters' pixels. */
	private static final int WIDEST = 28;

	private final HudModel model;
	private List<String> names = List.of("1", "2", "3", "4", "F");

	SlotKeys(HudModel model) {
		this.model = model;
		ClientTickEvents.START_CLIENT_TICK.register(this::tick);
	}

	/** What to write on the plates: consumables 1-4, then the relic. */
	List<String> names() {
		return names;
	}

	private void tick(Minecraft client) {
		if (!Session.dungeonHotbar() || client.player == null || client.player.isSpectator()) {
			return;
		}
		Options options = client.options;
		for (int i = 0; i < options.keyHotbarSlots.length; i++) {
			while (options.keyHotbarSlots[i].consumeClick()) {
				if (i < HudModel.SLOTS) {
					press(i, options.keyDrop.isDown());
				}
			}
		}
		while (options.keyDrop.consumeClick()) {
			// Nothing: only consumables can be thrown away, and those by their own keys.
		}
		if (client.player.getInventory().getSelectedSlot() != WEAPON) {
			client.player.getInventory().setSelectedSlot(WEAPON);
		}
		names = List.of(name(options.keyHotbarSlots[0]), name(options.keyHotbarSlots[1]), name(options.keyHotbarSlots[2]),
				name(options.keyHotbarSlots[3]), name(options.keySwapOffhand));
	}

	private void press(int slot, boolean discard) {
		if (discard && model.slot(slot) != null) {
			Link.send(new Wire.Discard(slot));
		} else if (!discard && model.usable(slot, Hud.now())) {
			model.press(slot, Hud.now());
			Link.send(new Wire.Use(slot));
		}
	}

	/** The key's name, short enough for its plate: "M4" for a mouse button, "Shift" for the left one. */
	private static String name(KeyMapping mapping) {
		InputConstants.Key key = KeyMappingHelper.getBoundKeyOf(mapping);
		if (key.getType() == InputConstants.Type.MOUSE) {
			return "M" + key.getValue();
		}
		if (mapping.isUnbound()) {
			return "-";
		}
		String name = key.getDisplayName().getString();
		name = name.substring(name.lastIndexOf(' ', name.length() - 2) + 1);
		while (PixelFont.NORMAL.width(name) > WIDEST) {
			name = name.substring(0, name.length() - 1);
		}
		return name;
	}
}
