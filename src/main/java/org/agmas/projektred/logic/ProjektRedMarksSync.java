package org.agmas.projektred.logic;

import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import org.agmas.projektred.game.roles.killer.ProjektRedRole;
import org.agmas.projektred.network.ProjektRedMarksPayload;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 把红的视野里「谁身上有几层狩猎标记」推给红。
 *
 * 层数存在服务端静态表里，客户端无从得知；每 5 tick 算一次，
 * 与上一次发出的内容相同就不发（避免空包刷流量），内容变化才发。
 *
 * 关键一点：红一旦不再被遍历到（旁观、死亡、失去角色），
 * 就再也不会发包，客户端那张表会留着上一次的脏数据。
 * 所以这里对「已经不是红」的玩家补发一次空表并清掉记录。
 */
public class ProjektRedMarksSync {

	public static final double PUSH_RANGE = 40.0;
	private static final int INTERVAL = 5;
	private static int tick = 0;

	/** 上次推给某个玩家的内容，用来判断有没有变化 */
	private static final Map<UUID, Snapshot> LAST = new ConcurrentHashMap<>();

	/**
	 * 客户端手里是否还留着数据。与 LAST 分开：LAST 记的是「上次发了什么」，
	 * 这张表记的是「对方那边现在有没有脏东西」。对局结束时 LAST 会被清空，
	 * 若只靠 LAST 判定，那一刻的收尾空包就发不出去。
	 */
	private static final java.util.Set<UUID> SENT = java.util.concurrent.ConcurrentHashMap.newKeySet();

	private ProjektRedMarksSync() {
	}

	/** 一份同步快照，两个列表并行 */
	public record Snapshot(List<UUID> ids, List<Integer> layers) {
	}

	public static void clear() {
		LAST.clear();
	}

	/** 局末收尾：给此刻还连着的人各发一份空表，再清两张记录表 */
	public static void finishAll(net.minecraft.server.MinecraftServer server) {
		for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
			if (!SENT.contains(sp.getUUID())) continue;
			ServerPlayNetworking.send(sp, new ProjektRedMarksPayload(List.of(), List.of()));
		}
		SENT.clear();
		LAST.clear();
	}

	public static void init() {
		// 退服就把这个人的记录清掉，否则 SENT 会一直挂着，下次进来第一拍没数据也照发空包
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
			if (handler.getPlayer() == null) return;
			java.util.UUID id = handler.getPlayer().getUUID();
			LAST.remove(id);
			SENT.remove(id);
		});
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (++tick % INTERVAL != 0) return;
			for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
				UUID id = sp.getUUID();
				SREGameWorldComponent world = SREGameWorldComponent.getInstance(sp);
				var role = world == null ? null : world.getRole(sp);
				boolean isRed = role != null
						&& ProjektRedRole.PROJEKT_RED_ID.equals(role.identifier())
						&& sp.isAlive()
						&& !sp.isSpectator();

				if (!isRed) {
					LAST.remove(id);
					if (SENT.remove(id)) {
						ServerPlayNetworking.send(sp, new ProjektRedMarksPayload(List.of(), List.of()));
					}
					continue;
				}

				List<UUID> ids = new ArrayList<>();
				List<Integer> layers = new ArrayList<>();
				AABB box = sp.getBoundingBox().inflate(PUSH_RANGE);
				for (Player p : sp.level().getEntitiesOfClass(Player.class, box)) {
					int n = ProjektRedHandler.layersOf(p.getUUID());
					if (n <= 0) continue;
					ids.add(p.getUUID());
					layers.add(n);
				}

				Snapshot now = new Snapshot(ids, layers);
				if (now.equals(LAST.get(id))) continue;
				LAST.put(id, now);
				SENT.add(id);
				ServerPlayNetworking.send(sp, new ProjektRedMarksPayload(ids, layers));
			}
		});
	}
}
