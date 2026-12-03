package org.agmas.projektred.logic;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.Item;
import org.agmas.projektred.init.ModItems;
import org.agmas.projektred.init.ModSounds;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 袖剑的切出音效
 *
 * 服务端给每名玩家记一份上一 tick 主手物品，物品变成袖剑的那一 tick 播一声。
 * 用 END_SERVER_TICK 而不是 inventoryTick，是因为主手槽位切换只在服务端 tick 边界稳定。
 */
public class SabreDrawSound {

	private static final Logger LOGGER = LoggerFactory.getLogger("ProjektRed-Draw");
	private static final Map<UUID, Item> LAST = new ConcurrentHashMap<>();

	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
				Item now = sp.getMainHandItem().getItem();
				Item before = LAST.put(sp.getUUID(), now);
				if (now == ModItems.PROJEKT_RED_SABRE && before != ModItems.PROJEKT_RED_SABRE) {
					// 只发给红自己。别人听见拔刀音就等于知道袖剑在手，这个音效不能外泄。
					sp.playNotifySound(ModSounds.SABRE_DRAW, net.minecraft.sounds.SoundSource.PLAYERS, 1.0f, 1.0f);
				}
			}
		});
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
			if (handler.getPlayer() != null) LAST.remove(handler.getPlayer().getUUID());
		});
		LOGGER.info("sabre draw sound ready");
	}
}
