package io.github.mchdf.mcutil.client.relic;

import io.github.mchdf.mcutil.client.fx.Effect;
import io.github.mchdf.mcutil.client.fx.Effects;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import org.jspecify.annotations.Nullable;

/**
 * An effect that can take the mouse and the keys away from the player's own body, which stands still meanwhile unless it
 * {@link #walks}. Nothing is switched on or off for that: whoever wants to know asks {@link #held}, so the body has them
 * back the moment the effect is gone, however it ended.
 */
public interface Reins extends Effect {
	/** Whether it has them right now. */
	boolean holds();

	/** Whether the player can walk on meanwhile: then only the mouse and the hands are taken away. */
	default boolean walks() {
		return false;
	}

	/** The mouse would have turned the player by so many degrees, to the right and downwards. */
	void turn(double right, double down);

	/** The attack key was pressed. */
	default void attack() {
	}

	/** Whatever has the player's mouse and keys, or null while they are the body's own. */
	static @Nullable Reins held() {
		LocalPlayer player = Minecraft.getInstance().player;
		Reins reins = player == null ? null : Effects.find(Reins.class, player.getId());
		return reins != null && reins.holds() ? reins : null;
	}
}
