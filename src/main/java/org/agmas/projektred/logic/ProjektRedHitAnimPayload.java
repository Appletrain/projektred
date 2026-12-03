package org.agmas.projektred.logic;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** 服务端通知客户端“该摆一次手了”。无载荷。 */
public record ProjektRedHitAnimPayload() implements CustomPacketPayload {

	public static final ProjektRedHitAnimPayload INSTANCE = new ProjektRedHitAnimPayload();
	public static final Type<ProjektRedHitAnimPayload> TYPE =
			new Type<>(ResourceLocation.fromNamespaceAndPath("projektred", "hit_anim"));
	public static final StreamCodec<RegistryFriendlyByteBuf, ProjektRedHitAnimPayload> CODEC =
			StreamCodec.unit(INSTANCE);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
