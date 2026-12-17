package org.agmas.projektred.network;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import org.agmas.projektred.ProjektRed;

/**
 * 恐惧期间的推力同步：只带水平坐标，y 一律交给客户端自己算。
 *
 * 不能用 connection.teleport 做这件事——那条包会连 y 一起钉死，服务端不走重力，
 * 客户端重力算完又被拉回原高度，观感就是被推着悬空平移。
 */
public record ProjektRedFearPosPayload(double x, double z) implements CustomPacketPayload {

	public static final ResourceLocation PAYLOAD_ID = ProjektRed.id("fear_pos");
	public static final StreamCodec<RegistryFriendlyByteBuf, ProjektRedFearPosPayload> CODEC =
			StreamCodec.composite(
					ByteBufCodecs.DOUBLE, ProjektRedFearPosPayload::x,
					ByteBufCodecs.DOUBLE, ProjektRedFearPosPayload::z,
					ProjektRedFearPosPayload::new);
	public static final CustomPacketPayload.Type<ProjektRedFearPosPayload> TYPE =
			new CustomPacketPayload.Type<>(PAYLOAD_ID);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
