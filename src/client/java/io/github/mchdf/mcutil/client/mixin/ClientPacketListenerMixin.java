package io.github.mchdf.mcutil.client.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import io.github.mchdf.mcutil.client.Session;
import io.github.mchdf.mcutil.client.weapon.Swings;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket;
import net.minecraft.network.protocol.game.ClientboundSwingAnimationPacket;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** What the server says about attacks: other players' swings, and the game's own sweep, which the dungeon weapons' arcs replace. */
@Mixin(ClientPacketListener.class)
abstract class ClientPacketListenerMixin {
	@Inject(method = "handleSwingAnimation", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/LivingEntity;swing(Lnet/minecraft/world/InteractionHand;Lnet/minecraft/world/item/component/SwingAnimation;Z)Z"))
	private void mcutil$swing(ClientboundSwingAnimationPacket packet, CallbackInfo info, @Local LivingEntity who) {
		if (packet.hand() == InteractionHand.MAIN_HAND) {
			Swings.begin(who);
		}
	}

	/** The game itself sends a sweep with a direction, that is without a count; the plugin's own come with one. */
	@Inject(method = "handleParticleEvent", at = @At("HEAD"), cancellable = true)
	private void mcutil$noSweep(ClientboundLevelParticlesPacket packet, CallbackInfo info) {
		if (packet.count() == 0 && packet.particle().getType() == ParticleTypes.SWEEP_ATTACK && Session.playing()) {
			info.cancel();
		}
	}
}
