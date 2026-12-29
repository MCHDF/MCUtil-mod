package io.github.mchdf.mcutil.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import io.github.mchdf.mcutil.client.gear.Relics;
import net.minecraft.client.renderer.entity.state.ArmedEntityRenderState;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Leaves the relic out of the hands of everyone seen from outside. */
@Mixin(ArmedEntityRenderState.class)
abstract class ArmedEntityRenderStateMixin {
	@ModifyExpressionValue(method = "extractArmedEntityRenderState", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/LivingEntity;getItemHeldByArm(Lnet/minecraft/world/entity/HumanoidArm;)Lnet/minecraft/world/item/ItemStack;"))
	private static ItemStack mcutil$hideRelic(ItemStack item) {
		return Relics.inHand(item);
	}
}
