package org.agmas.projektred.network;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import org.agmas.projektred.ProjektRed;

/**
 * 落点回执：服务端告诉客户端这次传送成没成。
 *
 * 没有它的时候，客户端发完就当成功退了视角。而落点可能因为竖直方向
 * 找不到可站立地面、或离原地太近传不过去，人在原地没动，观感就成了
 * 「视角被收回身体」。现在失败不退出，留在选点状态重按一次即可。
 */
public record ProjektRedCamResultPayload(boolean ok) implements CustomPacketPayload {

	public static final ResourceLocation PAYLOAD_ID = ProjektRed.id("cam_result");
	public static final StreamCodec<RegistryFriendlyByteBuf, ProjektRedCamResultPayload> CODEC =
			StreamCodec.composite(
					ByteBufCodecs.BOOL, ProjektRedCamResultPayload::ok,
					ProjektRedCamResultPayload::new);
	public static final CustomPacketPayload.Type<ProjektRedCamResultPayload> TYPE =
			new CustomPacketPayload.Type<>(PAYLOAD_ID);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
