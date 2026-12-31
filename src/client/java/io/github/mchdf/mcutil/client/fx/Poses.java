package io.github.mchdf.mcutil.client.fx;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;

/** Mobs that move as an effect wants and not as the game does: their steps, and every limb of their model. */
public final class Poses {
	private static final RenderStateDataKey<Consumer<Limbs>> POSE = RenderStateDataKey.create(() -> "mcutil pose");
	private static final Map<Integer, Wish> WANTED = new HashMap<>();

	private record Wish(Consumer<LivingEntityRenderState> state, Consumer<Limbs> limbs) {
	}

	private Poses() {
	}

	/** Forgets all of them, before the effects ask again. */
	static void begin() {
		WANTED.clear();
	}

	static void want(int entity, Consumer<LivingEntityRenderState> state, Consumer<Limbs> limbs) {
		WANTED.put(entity, new Wish(state, limbs));
	}

	/** Whether an effect moves this mob as it wants just now. */
	public static boolean wanted(int entity) {
		return WANTED.containsKey(entity);
	}

	/** Notes how a mob about to be drawn moves. */
	public static void note(int entity, LivingEntityRenderState state) {
		Wish wish = WANTED.get(entity);
		state.setData(POSE, wish == null ? null : wish.limbs);
		if (wish != null) {
			wish.state.accept(state);
		}
	}

	/** Poses a model, once the game has done so. The game does it anew for every layer of a mob. */
	public static void apply(Model<?> model, Object of) {
		if (of instanceof LivingEntityRenderState state) {
			Consumer<Limbs> pose = state.getData(POSE);
			if (pose != null) {
				pose.accept(new Limbs(model));
			}
		}
	}
}
