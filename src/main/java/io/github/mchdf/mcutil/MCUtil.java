package io.github.mchdf.mcutil;

import io.github.mchdf.mcutil.net.WirePayload;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class MCUtil implements ModInitializer {
	public static final String MOD_ID = "mcutil";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	@Override
	public void onInitialize() {
		PayloadTypeRegistry.clientboundPlay().register(WirePayload.TYPE, WirePayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(WirePayload.TYPE, WirePayload.CODEC);
	}

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}
}
