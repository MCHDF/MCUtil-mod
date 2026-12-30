package io.github.mchdf.mcutil.client.mixin;

import net.minecraft.client.gui.Hud;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Reads the action bar's text and how many ticks it still shows. */
@Mixin(Hud.class)
public interface OverlayMessageAccessor {
	@Accessor("overlayMessageString")
	@Nullable Component mcutil$message();

	@Accessor("overlayMessageTime")
	int mcutil$ticksLeft();
}
