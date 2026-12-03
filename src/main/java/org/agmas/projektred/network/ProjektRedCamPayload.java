package org.agmas.projektred.network;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.agmas.projektred.ProjektRed;

/** 客户端选好落点后回传，服务端做传送 */
public record ProjektRedCamPayload(Vec3 pos) implements CustomPacketPayload {

	public static final ResourceLocation PAYLOAD_ID = ProjektRed.id("cam_confirm");
	public static final StreamCodec<RegistryFriendlyByteBuf, ProjektRedCamPayload> CODEC =
			StreamCodec.composite(
					ByteBufCodecs.DOUBLE, p -> p.pos().x,
					ByteBufCodecs.DOUBLE, p -> p.pos().y,
					ByteBufCodecs.DOUBLE, p -> p.pos().z,
					(x, y, z) -> new ProjektRedCamPayload(new Vec3(x, y, z)));
	public static final CustomPacketPayload.Type<ProjektRedCamPayload> TYPE =
			new CustomPacketPayload.Type<>(PAYLOAD_ID);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
