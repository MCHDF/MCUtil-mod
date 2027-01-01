package io.github.mchdf.mcutil.net;

import io.github.mchdf.mcutil.MCUtil;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.util.Util;

/**
 * One {@link Wire} message as Minecraft carries it: the bytes, and nothing around them. {@code came} is the moment at which it came,
 * by {@link Util#getNanos}; it may be a while before the game has time for it.
 */
public record WirePayload(byte[] bytes, long came) implements CustomPacketPayload {
	public static final Type<WirePayload> TYPE = new Type<>(MCUtil.id("dungeon"));
	public static final StreamCodec<FriendlyByteBuf, WirePayload> CODEC = CustomPacketPayload.codec(
			(payload, buffer) -> buffer.writeBytes(payload.bytes),
			buffer -> {
				byte[] bytes = new byte[buffer.readableBytes()];
				buffer.readBytes(bytes);
				return new WirePayload(bytes);
			});

	public WirePayload(byte[] bytes) {
		this(bytes, Util.getNanos());
	}

	@Override
	public Type<WirePayload> type() {
		return TYPE;
	}
}
