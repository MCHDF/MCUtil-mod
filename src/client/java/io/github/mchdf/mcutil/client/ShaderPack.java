package io.github.mchdf.mcutil.client;

import io.github.mchdf.mcutil.MCUtil;
import java.lang.invoke.MethodHandleProxies;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.function.BooleanSupplier;
import net.fabricmc.loader.api.FabricLoader;

/**
 * The shader packs of Iris. While one draws the world it only knows the game's own pipelines: what is drawn with one of
 * ours is left out (Iris 1.12) or torn all over the screen (1.11), and whatever is in the game's picture by then is
 * covered by the pack's own. After the world, and on screens, everything is as without it.
 */
public final class ShaderPack {
	private static final BooleanSupplier IN_USE = find();

	private ShaderPack() {
	}

	/** Whether one draws the world now. The player may switch it on and off at any time. */
	public static boolean inUse() {
		return IN_USE.getAsBoolean();
	}

	/** Looks Iris up by name, because the mod is built and works without it. */
	private static BooleanSupplier find() {
		if (FabricLoader.getInstance().isModLoaded("iris")) {
			try {
				Class<?> api = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
				Object iris = api.getMethod("getInstance").invoke(null);
				return MethodHandleProxies.asInterfaceInstance(BooleanSupplier.class, MethodHandles.publicLookup()
						.findVirtual(api, "isShaderPackInUse", MethodType.methodType(boolean.class)).bindTo(iris));
			} catch (ReflectiveOperationException e) {
				MCUtil.LOGGER.warn("Iris does not say whether a shader pack is in use", e);
			}
		}
		return () -> false;
	}
}
