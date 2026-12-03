package org.agmas.projektred.logic;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 恐惧的强制远离。
 *
 * 方向只在施加的那一瞬算一次（施加者 -> 受害者的水平反向），之后每 tick 照这个方向推，
 * 不重算位置。撞墙也不结束，照样推满剩余时间——位移由原版 move 的碰撞自己挡，贴着墙就是贴住不动。
 *
 * 推力必须走 move(MoverType.SELF, vec)，不能只 setDeltaMovement —— 服务端那个每 tick
 * 会被客户端上行移动包覆盖。
 */
public final class ProjektRedFear {

	private static final class Fear {
		final Vec3 dir;
		final float yaw;
		int remain;

		Fear(Vec3 dir, float yaw, int remain) {
			this.dir = dir;
			this.yaw = yaw;
			this.remain = remain;
		}
	}

	/** 每 tick 推多远。0.10 约等于每秒两格，比走路慢一半 */
	private static final double STEP = 0.10;

	private static final Map<UUID, Fear> ACTIVE = new ConcurrentHashMap<>();

	private ProjektRedFear() {
	}

	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(ProjektRedFear::tick);
		io.wifi.starrailexpress.event.OnGameStarted.EVENT.register(level -> clearAll());
		io.wifi.starrailexpress.event.OnGameEnd.EVENT.register((level, game) -> clearAll());
	}

	public static void clearAll() {
		ACTIVE.clear();
	}

	/** 从施加者位置朝受害者方向施加逃离状态 */
	public static void apply(ServerPlayer victim, Vec3 fearerPos, int ticks) {
		if (victim == null) return;
		Vec3 delta = victim.position().subtract(fearerPos);
		Vec3 flat = new Vec3(delta.x, 0.0, delta.z);
		if (flat.lengthSqr() < 1.0E-4) {
			float yaw = victim.getYRot();
			flat = new Vec3(-Math.sin(Math.toRadians(yaw)), 0.0, Math.cos(Math.toRadians(yaw)));
		}
		if (flat.lengthSqr() < 1.0E-4) return;
		Vec3 unit = flat.normalize();
		// 反推"朝这个方向走"的 yaw：原版朝向向量是 (-sin(yaw), 0, cos(yaw))
		float yaw = (float) Math.toDegrees(Math.atan2(-unit.x, unit.z));
		ACTIVE.put(victim.getUUID(), new Fear(unit, yaw, ticks));
		net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(victim,
				new org.agmas.projektred.network.ProjektRedFearPayload(true, yaw, ticks));
	}

	private static void tick(MinecraftServer server) {
		if (ACTIVE.isEmpty()) return;
		Iterator<Map.Entry<UUID, Fear>> it = ACTIVE.entrySet().iterator();
		while (it.hasNext()) {
			Map.Entry<UUID, Fear> entry = it.next();
			Fear fear = entry.getValue();
			ServerPlayer p = server.getPlayerList().getPlayer(entry.getKey());
			if (p == null || !p.isAlive() || p.isSpectator() || fear.remain <= 0) {
				if (p != null) {
					net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(p,
							new org.agmas.projektred.network.ProjektRedFearPayload(false, 0f, 0));
				}
				it.remove();
				continue;
			}
			// 撞墙也不结束，照样每 tick 施加推力:位移由原版 move 的碰撞自己挡，
			// 贴着墙就是贴住不动，恐惧照走满剩余时间
			double beforeX = p.getX(), beforeY = p.getY(), beforeZ = p.getZ();
			p.move(net.minecraft.world.entity.MoverType.SELF, fear.dir.scale(STEP));
			p.fallDistance = 0.0f;
			p.hurtMarked = true;
			// 朝向也走服务端强制。客户端那层每 tick 写 yRot 只能压住水平，而且会被
			// 上行包和位置包来回覆盖；把 yaw 塞进 position 包，客户端 absMoveTo 会连朝向一起定住。
			// 不在服务端每 tick 掰朝向:客户端那层已经锁住输入,服务端再掰等于每 tick
			// 把玩家的转向请求抹一次。只在真被掰歪时靠位置包纠正。
			float yawDiff = Math.abs(net.minecraft.util.Mth.wrapDegrees(fear.yaw - p.getYRot()));
			// 服务端推的只是自己那份，客户端不知道自己该动。不纠正的话下一 tick
			// 客户端上行包会把它那份旧位置发上来，观感就是推出去又弹回来。
			// 位移或朝向还偏着才发，撞墙不动、朝向也对的时候不要每 tick 刷位置包。
			boolean moved = p.getX() != beforeX || p.getY() != beforeY || p.getZ() != beforeZ;
			if (moved || yawDiff > 0.5f) {
				p.connection.teleport(p.getX(), p.getY(), p.getZ(), fear.yaw, p.getXRot());
			}
			fear.remain--;
			if (fear.remain <= 0) {
				net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(p,
						new org.agmas.projektred.network.ProjektRedFearPayload(false, 0f, 0));
				it.remove();
			}
		}
	}
}
