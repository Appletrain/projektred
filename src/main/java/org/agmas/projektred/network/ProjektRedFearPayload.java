package org.agmas.projektred.network;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import org.agmas.projektred.ProjektRed;

/** 恐惧：通知客户端锁输入并强制朝向。active=false 即解锁 */
public record ProjektRedFearPayload(boolean active, float yaw, int ticks) implements CustomPacketPayload {

	public static final ResourceLocation PAYLOAD_ID = ProjektRed.id("fear_lock");
	public static final StreamCodec<RegistryFriendlyByteBuf, ProjektRedFearPayload> CODEC =
			StreamCodec.composite(
					ByteBufCodecs.BOOL, ProjektRedFearPayload::active,
					ByteBufCodecs.FLOAT, ProjektRedFearPayload::yaw,
					ByteBufCodecs.VAR_INT, ProjektRedFearPayload::ticks,
					ProjektRedFearPayload::new);
	public static final CustomPacketPayload.Type<ProjektRedFearPayload> TYPE =
			new CustomPacketPayload.Type<>(PAYLOAD_ID);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
