package io.github.mchdf.mcutil.client.mixin;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Lets a mob use what it holds in this player's game only: draw its bow, for one. */
@Mixin(LivingEntity.class)
public interface LivingEntityAccessor {
	@Invoker
	void callSetLivingEntityFlag(int flag, boolean on);

	@Accessor
	void setUseItem(ItemStack item);

	@Accessor
	void setUseItemRemaining(int ticks);
}
