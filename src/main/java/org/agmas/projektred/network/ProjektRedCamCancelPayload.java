package org.agmas.projektred.network;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import org.agmas.projektred.ProjektRed;

/** 客户端右键取消选点：用来让服务端立刻关掉窗口，否则要等 30 秒才能重新开 */
public record ProjektRedCamCancelPayload() implements CustomPacketPayload {

	public static final ResourceLocation PAYLOAD_ID = ProjektRed.id("cam_cancel");
	public static final StreamCodec<RegistryFriendlyByteBuf, ProjektRedCamCancelPayload> CODEC =
			StreamCodec.unit(new ProjektRedCamCancelPayload());
	public static final CustomPacketPayload.Type<ProjektRedCamCancelPayload> TYPE =
			new CustomPacketPayload.Type<>(PAYLOAD_ID);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
