package org.agmas.projektred.logic;

import io.wifi.starrailexpress.contract.match.PlayerParticipation;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import org.agmas.projektred.network.ProjektRedCamPayload;
import org.agmas.projektred.network.ProjektRedFreeCamPayload;
import org.agmas.projektred.network.ProjektRedMarksPayload;
import org.agmas.projektred.network.ProjektRedStabPayload;

public class ProjektRedNet {

	public static void init() {
		PayloadTypeRegistry.playC2S().register(ProjektRedCamPayload.TYPE, ProjektRedCamPayload.CODEC);
		PayloadTypeRegistry.playC2S().register(
				org.agmas.projektred.network.ProjektRedCamCancelPayload.TYPE,
				org.agmas.projektred.network.ProjektRedCamCancelPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(ProjektRedFreeCamPayload.TYPE, ProjektRedFreeCamPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(org.agmas.projektred.network.ProjektRedFearPayload.TYPE, org.agmas.projektred.network.ProjektRedFearPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(ProjektRedMarksPayload.TYPE, ProjektRedMarksPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(org.agmas.projektred.network.ProjektRedFearPosPayload.TYPE, org.agmas.projektred.network.ProjektRedFearPosPayload.CODEC);
		PayloadTypeRegistry.playC2S().register(ProjektRedStabPayload.TYPE, ProjektRedStabPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(ProjektRedHitAnimPayload.TYPE, ProjektRedHitAnimPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(
				org.agmas.projektred.network.ProjektRedCamResultPayload.TYPE,
				org.agmas.projektred.network.ProjektRedCamResultPayload.CODEC);

		ServerPlayNetworking.registerGlobalReceiver(ProjektRedCamPayload.TYPE,
				(payload, context) -> context.server().execute(() -> {
					var sp = context.player();
					if (sp == null) return;
					// 不加这道门，改包就能 16 格瞬移并给人盖章
					var world = io.wifi.starrailexpress.cca.SREGameWorldComponent.getInstance(sp);
					if (world == null) return;
					if (!world.isRole(sp, org.agmas.projektred.game.roles.killer.ProjektRedRole.PROJEKT_RED)) return;
					// 畸形坐标直接丢弃，别送进射线计算
					var want = payload.pos();
					if (!Double.isFinite(want.x) || !Double.isFinite(want.y) || !Double.isFinite(want.z)) return;
					// 会话必须存在、未过期、技能真的可用，且只能消费一次。
					// 这一句是 R01 的唯一门：过不去就什么都不发生。
					if (!ProjektRedSkills.tryConsumeWindow(sp)) {
						ServerPlayNetworking.send(sp, new org.agmas.projektred.network.ProjektRedCamResultPayload(false));
						return;
					}
					boolean ok = WolfPackHandler.teleport(sp, want);
					// 不管成没成都要回话：不回，客户端只能自己猜，猜错就白退一次视角
					ServerPlayNetworking.send(sp, new org.agmas.projektred.network.ProjektRedCamResultPayload(ok));
				}));

		// 取消选点：服务端窗口跟着关，再按技能键能立刻重开
		ServerPlayNetworking.registerGlobalReceiver(
				org.agmas.projektred.network.ProjektRedCamCancelPayload.TYPE,
				(payload, context) -> context.server().execute(() -> {
					var sp = context.player();
					if (sp == null) return;
					ProjektRedSkills.closeWindow(sp);
				}));
		// 袖剑：客户端只报命中目标的 id，这里做范围与状态复核，判定权在服务端
		ServerPlayNetworking.registerGlobalReceiver(ProjektRedStabPayload.TYPE,
				(payload, context) -> context.server().execute(() -> {
					var sp = context.player();
					if (sp == null || sp.isSpectator()) return;
					var world = io.wifi.starrailexpress.cca.SREGameWorldComponent.getInstance(sp);
					if (world == null) return;
					if (!world.isRole(sp, org.agmas.projektred.game.roles.killer.ProjektRedRole.PROJEKT_RED)) return;
					if (!(sp.serverLevel().getEntity(payload.target()) instanceof net.minecraft.server.level.ServerPlayer victim)) return;
					if (!PlayerParticipation.isActive(victim)) return;
					net.minecraft.world.item.ItemStack held = sp.getMainHandItem();
					if (!(held.getItem() instanceof org.agmas.projektred.content.item.ProjektRedSabreItem sabre)) return;
					if (sp.getCooldowns().isOnCooldown(sabre)) return;
					// 客户端射线取 4 格是自瞄余量，服务端这里按真reach复核，改包最多打到 3.5 格
					if (sp.distanceTo(victim) > org.agmas.projektred.content.item.ProjektRedSabreItem.REACH) return;
					int layers = ProjektRedHandler.layersOf(victim.getUUID());
					sp.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
					ServerPlayNetworking.send(sp, ProjektRedHitAnimPayload.INSTANCE);
					io.wifi.starrailexpress.game.GameUtils.killPlayer(victim, true, sp,
							org.agmas.projektred.content.item.ProjektRedSabreItem.DEATH_REASON);
					// 买过强化的话基础值从 60 掉到 30，每层仍减 10
					int base = ProjektRedUpgrade.has(sp) ? ProjektRedHandler.SABRE_BASE_COOLDOWN_UPGRADED
							: ProjektRedHandler.SABRE_BASE_COOLDOWN;
					sp.getCooldowns().addCooldown(sabre, ProjektRedHandler.sabreCooldownSeconds(layers, base) * 20);
				}));

	}
}
