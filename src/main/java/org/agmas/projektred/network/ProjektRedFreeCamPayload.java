package org.agmas.projektred.network;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import org.agmas.projektred.ProjektRed;

/** 服务端通知客户端进入/退出自由视角 */
public record ProjektRedFreeCamPayload(boolean enter, int durationTicks) implements CustomPacketPayload {

	public static final ResourceLocation PAYLOAD_ID = ProjektRed.id("free_cam");
	public static final StreamCodec<RegistryFriendlyByteBuf, ProjektRedFreeCamPayload> CODEC =
			StreamCodec.composite(
					ByteBufCodecs.BOOL, ProjektRedFreeCamPayload::enter,
					ByteBufCodecs.VAR_INT, ProjektRedFreeCamPayload::durationTicks,
					ProjektRedFreeCamPayload::new);
	public static final CustomPacketPayload.Type<ProjektRedFreeCamPayload> TYPE =
			new CustomPacketPayload.Type<>(PAYLOAD_ID);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
