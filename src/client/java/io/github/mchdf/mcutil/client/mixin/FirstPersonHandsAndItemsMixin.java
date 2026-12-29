package io.github.mchdf.mcutil.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import io.github.mchdf.mcutil.client.gear.Relics;
import net.minecraft.client.player.FirstPersonHandsAndItems;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Leaves the relic out of the player's own view. */
@Mixin(FirstPersonHandsAndItems.class)
abstract class FirstPersonHandsAndItemsMixin {
	@ModifyExpressionValue(method = "tick", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/player/LocalPlayer;getOffhandItem()Lnet/minecraft/world/item/ItemStack;"))
	private ItemStack mcutil$hideRelic(ItemStack item) {
		return Relics.inHand(item);
	}
}
