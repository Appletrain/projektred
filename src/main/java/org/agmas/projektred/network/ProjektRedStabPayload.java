package org.agmas.projektred.network;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import org.agmas.projektred.ProjektRed;

/** 袖剑右键：客户端自己算好射线，只回传命中目标的实体 id */
public record ProjektRedStabPayload(int target) implements CustomPacketPayload {

	public static final ResourceLocation PAYLOAD_ID = ProjektRed.id("sabre_stab");
	public static final StreamCodec<RegistryFriendlyByteBuf, ProjektRedStabPayload> CODEC =
			StreamCodec.composite(
					ByteBufCodecs.VAR_INT, ProjektRedStabPayload::target,
					ProjektRedStabPayload::new);
	public static final CustomPacketPayload.Type<ProjektRedStabPayload> TYPE =
			new CustomPacketPayload.Type<>(PAYLOAD_ID);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
