package io.github.mchdf.mcutil.client.mixin;

import io.github.mchdf.mcutil.client.weapon.DaggerHand;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Draws the mod's own dagger wherever the game draws the weapon 비도: in every hand, on the floor and on every screen. */
@Mixin(ItemModelResolver.class)
abstract class ItemModelResolverMixin {
	@ModifyVariable(method = "appendItemLayers", at = @At("HEAD"), argsOnly = true)
	private ItemStack mcutil$dagger(ItemStack item) {
		return DaggerHand.dressed(item);
	}
}
