package io.github.mchdf.mcutil.client.mixin;

import io.github.mchdf.mcutil.client.Session;
import io.github.mchdf.mcutil.client.gear.GearScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Opens the equipment window wherever the game would open the inventory of someone in the dungeon. */
@Mixin(Gui.class)
abstract class GuiMixin {
	@Shadow
	@Final
	private Minecraft minecraft;

	@ModifyVariable(method = "setScreen", at = @At("HEAD"), argsOnly = true)
	private @Nullable Screen mcutil$gear(@Nullable Screen screen) {
		boolean inventory = screen instanceof InventoryScreen && Session.playing();
		// In creative mode this becomes the list of all items, which whoever is testing there still needs.
		return inventory && !minecraft.player.hasInfiniteMaterials() ? new GearScreen() : screen;
	}
}
