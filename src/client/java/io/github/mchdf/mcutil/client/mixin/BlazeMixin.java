package io.github.mchdf.mcutil.client.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import io.github.mchdf.mcutil.client.fx.Poses;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.world.entity.monster.Blaze;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Lets a blaze smoke only while no effect has taken it apart: its smoke would rise where nothing of it is yet to be seen. */
@Mixin(Blaze.class)
abstract class BlazeMixin {
	@WrapWithCondition(method = "aiStep", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;addParticle(Lnet/minecraft/core/particles/ParticleOptions;DDDDDD)V"))
	private boolean mcutil$smoke(Level level, ParticleOptions particle, double x, double y, double z, double vx, double vy, double vz) {
		return !Poses.wanted(((Blaze) (Object) this).getId());
	}
}
