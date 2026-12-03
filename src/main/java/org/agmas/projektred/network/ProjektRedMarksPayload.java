package org.agmas.projektred.network;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import org.agmas.projektred.ProjektRed;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** 服务端把「红周围有狩猎标记的玩家 + 层数」推给红自己，客户端据此画狼爪 */
public record ProjektRedMarksPayload(List<UUID> targets, List<Integer> layers) implements CustomPacketPayload {

	public static final ResourceLocation PAYLOAD_ID = ProjektRed.id("marks");

	public static final StreamCodec<RegistryFriendlyByteBuf, ProjektRedMarksPayload> CODEC = StreamCodec.of(
			(buf, p) -> {
				buf.writeVarInt(p.targets().size());
				for (int i = 0; i < p.targets().size(); i++) {
					buf.writeUUID(p.targets().get(i));
					buf.writeVarInt(p.layers().get(i));
				}
			},
			buf -> {
				int n = buf.readVarInt();
				List<UUID> ids = new ArrayList<>(n);
				List<Integer> lv = new ArrayList<>(n);
				for (int i = 0; i < n; i++) {
					ids.add(buf.readUUID());
					lv.add(buf.readVarInt());
				}
				return new ProjektRedMarksPayload(ids, lv);
			});

	public static final CustomPacketPayload.Type<ProjektRedMarksPayload> TYPE =
			new CustomPacketPayload.Type<>(PAYLOAD_ID);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
