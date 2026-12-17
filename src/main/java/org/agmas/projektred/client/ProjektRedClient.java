package org.agmas.projektred.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import org.agmas.projektred.network.ProjektRedFreeCamPayload;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@Environment(EnvType.CLIENT)
public class ProjektRedClient implements ClientModInitializer {

	@Override
	public void onInitializeClient() {
		ClientPlayNetworking.registerGlobalReceiver(ProjektRedFreeCamPayload.TYPE,
				(payload, context) -> context.client().execute(() -> {
					if (!payload.enter()) {
						ProjektRedFreeCam.exit();
					} else if (ProjektRedFreeCam.isActive()) {
						// 技能键第二次按下：同一条包再发一次，这里当成确认
						ProjektRedFreeCam.confirm();
					} else {
						ProjektRedFreeCam.enter(payload.durationTicks());
					}
				}));

		ClientPlayNetworking.registerGlobalReceiver(
				org.agmas.projektred.network.ProjektRedCamResultPayload.TYPE,
				(payload, context) -> context.client().execute(() -> ProjektRedFreeCam.onResult(payload.ok())));

		// 恐惧推力：只收水平坐标，y 不动
		ClientPlayNetworking.registerGlobalReceiver(org.agmas.projektred.network.ProjektRedFearPosPayload.TYPE,
				(payload, context) -> context.client().execute(
						() -> ProjektRedFearClient.pushTo(payload.x(), payload.z())));

		ClientPlayNetworking.registerGlobalReceiver(org.agmas.projektred.network.ProjektRedFearPayload.TYPE,
				(payload, context) -> context.client().execute(() -> {
					if (payload.active()) {
						ProjektRedFearClient.lock(payload.yaw(), payload.ticks());
					} else {
						ProjektRedFearClient.unlock();
					}
				}));

		ClientPlayNetworking.registerGlobalReceiver(
				org.agmas.projektred.network.ProjektRedMarksPayload.TYPE,
				(payload, context) -> context.client().execute(() -> {
					Map<UUID, Integer> next = new HashMap<>();
					for (int i = 0; i < payload.targets().size(); i++) {
						next.put(payload.targets().get(i), payload.layers().get(i));
					}
					ProjektRedMarksHud.apply(next);
				}));

		// 服务端的 swing 只广播给追踪者，自己的客户端收不到，所以本地补一次。
		// 这是原版左键挥手的同一条路径：写 attackAnim 并让手臂跟随，与手上拿什么无关。
		ClientPlayNetworking.registerGlobalReceiver(
				org.agmas.projektred.logic.ProjektRedHitAnimPayload.TYPE,
				(payload, context) -> context.client().execute(() -> {
					var player = context.client().player;
					if (player != null) {
						player.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
					}
				}));

		ClientTickEvents.END_CLIENT_TICK.register(ProjektRedFreeCam::tick);
		ClientTickEvents.END_CLIENT_TICK.register(ProjektRedFearClient::tick);
		ProjektRedMarksHud.init();
		ProjektRedFirstPersonLock.init();
	}
}
