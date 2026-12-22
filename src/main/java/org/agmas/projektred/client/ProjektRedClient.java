package org.agmas.projektred.client;

import io.wifi.starrailexpress.contract.client.PlayerDimensionsAndRenderApi;
import io.wifi.starrailexpress.content.block_entity.PlateTrayBlockEntity;
import io.wifi.starrailexpress.api.role.RoleClient;
import io.wifi.starrailexpress.index.TMMParticles;
import com.habitrain.core.api.client.input.ClientInputLockApi;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.Minecraft;
import org.agmas.projektred.ProjektRed;
import io.wifi.starrailexpress.api.registry.RoleClientBootstrap;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import org.agmas.projektred.network.ProjektRedFreeCamPayload;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@Environment(EnvType.CLIENT)
public class ProjektRedClient implements RoleClientBootstrap.Initializer {

	@Override
	public void onInitializeClient() {
        ClientInputLockApi.registerInputLock(ProjektRed.id("fear"), player -> ProjektRedFearClient.isLocked()
                ? ClientInputLockApi.LOCK_MOVEMENT | ClientInputLockApi.LOCK_CAMERA_ROTATION
                    | ClientInputLockApi.LOCK_JUMP | ClientInputLockApi.LOCK_SNEAK : 0);
        PlayerDimensionsAndRenderApi.HIDE_PLAYER.register(player ->
                player == Minecraft.getInstance().player && ProjektRedFreeCam.isActive());
        PlayerDimensionsAndRenderApi.HIDE_HANDS.register(player -> ProjektRedFreeCam.isActive());
        HudRenderCallback.EVENT.register((graphics, delta) -> {
            int color = ProjektRedFearClient.overlayAlpha();
            if (color != 0) graphics.fill(0, 0, graphics.guiWidth(), graphics.guiHeight(), color);
        });
        PlateTrayBlockEntity.registerClientTick((world, pos, tray) -> {
            if (tray.getPoisoner() == null || tray.getArmorer() != null || !RoleClient.isKiller()) return;
            if (world.random.nextInt(20) >= 17) world.addParticle(TMMParticles.POISON,
                    pos.getX() + .5, pos.getY(), pos.getZ() + .5, 0, .05, 0);
        });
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

        net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.DISCONNECT.register(
                (handler, client) -> client.execute(() -> {
                    if (client.getConnection() != null && client.getConnection() != handler) return;
                    ProjektRedMarksHud.apply(java.util.Map.of());
                    ProjektRedFearClient.reset();
                    if (ProjektRedFreeCam.isActive()) ProjektRedFreeCam.exit();
                }));
		ClientTickEvents.END_CLIENT_TICK.register(ProjektRedFreeCam::tick);
		ClientTickEvents.END_CLIENT_TICK.register(ProjektRedFearClient::tick);
		ProjektRedMarksHud.init();
		ProjektRedFirstPersonLock.init();
	}
}
