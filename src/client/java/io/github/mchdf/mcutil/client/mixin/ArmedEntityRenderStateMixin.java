package io.github.mchdf.mcutil.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.mchdf.mcutil.client.gear.Relics;
import io.github.mchdf.mcutil.client.weapon.DaggerHand;
import net.minecraft.client.renderer.entity.state.ArmedEntityRenderState;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Leaves the relic out of the hands of everyone seen from outside, and a dagger that is not in the hand. */
@Mixin(ArmedEntityRenderState.class)
abstract class ArmedEntityRenderStateMixin {
	@WrapOperation(method = "extractArmedEntityRenderState", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/LivingEntity;getItemHeldByArm(Lnet/minecraft/world/entity/HumanoidArm;)Lnet/minecraft/world/item/ItemStack;"))
	private static ItemStack mcutil$hide(LivingEntity who, HumanoidArm arm, Operation<ItemStack> original) {
		return DaggerHand.held(who, Relics.inHand(original.call(who, arm)));
	}
}
