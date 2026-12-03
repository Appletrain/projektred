package org.agmas.projektred.logic;

import net.minecraft.server.level.ServerPlayer;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 袖剑强化：商店 400 金币买一次，本局内永久生效。
 *
 * 记录方式与狩猎标记一致，走静态表，开局与局末各清一次。
 * 掉线重连不清——同一局里买过的强化应该还在。
 */
public final class ProjektRedUpgrade {

	private static final Set<UUID> OWNED = ConcurrentHashMap.newKeySet();

	private ProjektRedUpgrade() {
	}

	public static boolean has(ServerPlayer sp) {
		return sp != null && OWNED.contains(sp.getUUID());
	}

	public static void grant(ServerPlayer sp) {
		if (sp != null) OWNED.add(sp.getUUID());
	}

	public static void clearAll() {
		OWNED.clear();
	}
}
