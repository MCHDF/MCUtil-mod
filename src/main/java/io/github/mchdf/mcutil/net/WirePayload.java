package io.github.mchdf.mcutil.net;

import io.github.mchdf.mcutil.MCUtil;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** One {@link Wire} message as Minecraft carries it: the bytes, and nothing around them. */
public record WirePayload(byte[] bytes) implements CustomPacketPayload {
	public static final Type<WirePayload> TYPE = new Type<>(MCUtil.id("dungeon"));
	public static final StreamCodec<FriendlyByteBuf, WirePayload> CODEC = CustomPacketPayload.codec(
			(payload, buffer) -> buffer.writeBytes(payload.bytes),
			buffer -> {
				byte[] bytes = new byte[buffer.readableBytes()];
				buffer.readBytes(bytes);
				return new WirePayload(bytes);
			});

	@Override
	public Type<WirePayload> type() {
		return TYPE;
	}
}
