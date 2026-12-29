package io.github.mchdf.mcutil.client.gear;

import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Util;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

/** The plugin keeps a player's relic in the off hand, where the game would show it. Nobody holds it, so it stays out of sight. */
public final class Relics {
	/** What the plugin writes on every relic (its {@code DungeonItems.TAG}). */
	private static final CompoundTag MARK = Util.make(new CompoundTag(), mark -> {
		CompoundTag values = new CompoundTag();
		values.putString("mcutil:dungeon_item", "relic");
		mark.put("PublicBukkitValues", values);
	});

	private Relics() {
	}

	/** What a hand shows that has this item in it: nothing if it is a relic. */
	public static ItemStack inHand(ItemStack item) {
		CustomData data = item.get(DataComponents.CUSTOM_DATA);
		return data != null && data.matchedBy(MARK) ? ItemStack.EMPTY : item;
	}
}
