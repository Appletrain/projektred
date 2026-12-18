package org.agmas.projektred.logic;

import io.wifi.starrailexpress.contract.economy.EconomyEvents.LedgerCategory;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Projekt Red 的运行时逻辑
 *
 * 两张表都是静态的，跨局必须清，否则上一局的层数会带到下一局。
 */
public class ProjektRedHandler {

	private static final Logger LOGGER = LoggerFactory.getLogger("ProjektRed-Handler");

	/**
	 * 狩猎标记：键是被打上标记的玩家，值是层数
	 *
	 * 标记挂在玩家身上，人一死标记就没了（主人定）。袖剑击杀时读死者身上叠了几层，
	 * 按层数减冷却。标记来源是狼群的恐惧，不是袖剑自己盖的。
	 */
	private static final Map<UUID, Integer> FEAR_MARKS = new ConcurrentHashMap<>();

	public static final int SABRE_REDUCE_PER_STACK = 10;
	public static final int WOLF_REDUCE_PER_STACK = 5;
	public static final int SABRE_BASE_COOLDOWN = 60;
	/** 买过袖剑强化后的基础冷却：60 → 30，每层仍减 10，得 30/20/10/0 */
	public static final int SABRE_BASE_COOLDOWN_UPGRADED = 30;
	public static final int WOLF_FORCED_BASE = 15;
	public static final int MAX_STACKS = 3;
	/** 三层标记被非红击杀时，传给这个半径内最近的非杀手 */
	public static final double TRANSFER_RANGE = 5.0;

	/** 关灯期间击杀，灯延长 3 秒 */
	public static final int BLACKOUT_EXTEND_ON_KILL = 20 * 3;

	/** 杀手击杀带标记的玩家时，每层标记额外给的金币 */
	public static final int COIN_PER_STACK = 10;

	public static void init() {
		io.wifi.starrailexpress.event.OnGameStarted.EVENT.register(level -> clearAll());
		io.wifi.starrailexpress.event.OnGameEnd.EVENT.register((level, game) ->
				clearAll(level instanceof net.minecraft.server.level.ServerLevel sl ? sl.getServer() : null));
		// 标记挂在玩家身上，人一死就该没。
		// 击杀奖励与死亡事件可能挤在同一 tick，次序不赌——字节码里 playerKilled(645) 早于
		// OnPlayerDeath(2233)，但 01:31 实测读到的层数是 0，真因待 death mark clear 打点确认。
		// 恐惧盖了一层，被杀时 layers=0，标记在 playerKilled 之前就没了）。所以不赌次序，
		// 把清理推到下一 tick，击杀那边一定读得到层数。
		io.wifi.starrailexpress.event.OnPlayerDeath.EVENT.register((player, deathReason) -> {
			if (player == null) return;
			UUID id = player.getUUID();
			var server = player.level() instanceof net.minecraft.server.level.ServerLevel sl ? sl.getServer() : null;
			if (server != null) server.execute(() -> dropMarks(id));
			else dropMarks(id);
		});
		// 击杀奖励：杀手阵营击杀带狩猎标记的玩家，每层额外 10 金币。
		// 读层数时标记一定还在——上面的清理已推到下一 tick，不再依赖事件次序。
		io.wifi.starrailexpress.event.OnPlayerKilledPlayer.EVENT.register((victim, killer, reason) -> {
			if (killer == null || victim == null) return;
			int layers = layersOf(victim.getUUID());
			boolean isKiller = io.wifi.starrailexpress.cca.SREGameWorldComponent.isKillerTeamStatic(killer);
			// 两条打点必须打全：layers 为 0 是「读不到标记」，阵营为假是「不是杀手」——
			// 两种不入账的原因完全不同，只打一条分不出来。
			if (layers <= 0) return;
			if (!isKiller) return;
			// 金币只有一个入口：商店余额。原版击杀给钱走的也是这条（GameMode 偏移 2421 处 addToBalance）。
			// setBalance 内部值有变才 sync()，写进去客户端当轮就看得到。
			// economy 那套 addCoinNum 是另一份存储，商店面板从不读它——01:46 定案。
			var shop = io.wifi.starrailexpress.cca.SREPlayerShopComponent.KEY.get(killer);
			if (shop == null) {
				LOGGER.warn("[projektred] kill coin skipped, shop component null for {}", killer.getGameProfile().getName());
				return;
			}
			shop.award(layers * COIN_PER_STACK, LedgerCategory.MODIFIER_EFFECT);
			// 击杀带标记的玩家，每层额外减狼群技能冷却 5 秒（45 → 40/35/30）。
			// setSkillCooldown 是覆盖写不是减法，所以要读当前剩余再减。
			var ability = io.wifi.starrailexpress.cca.SREAbilityPlayerComponent.KEY.get(killer);
			if (ability != null) {
				var state = ability.getSkillState(ProjektRedSkills.WOLF_SKILL_ID);
				if (state != null && state.cooldown > 0) {
					int reduce = layers * WOLF_REDUCE_PER_STACK * 20;
					ability.setSkillCooldown(ProjektRedSkills.WOLF_SKILL_ID, Math.max(0, state.cooldown - reduce));
				}
			}
		});
		// 关灯期间红杀人，场上每一条灯的剩余时间各 +3 秒。主人口径：不区分谁关的灯，
		// 只要灯还亮着（isBlackoutActive 为真）就延，没有上限，连杀继续叠。
		// 落实点在 ProjektRedBlackout：serverTick 每 tick 从条目 time 重算剩余量。
		io.wifi.starrailexpress.event.OnPlayerKilledPlayer.EVENT.register((victim, killer, reason) -> {
			if (killer == null || victim == null) return;
			var game = io.wifi.starrailexpress.cca.SREGameWorldComponent.getInstance(killer);
			if (game == null) return;
			if (!game.isRole(killer, org.agmas.projektred.game.roles.killer.ProjektRedRole.PROJEKT_RED)) return;
			var blackout = io.wifi.starrailexpress.cca.SREWorldBlackoutComponent.getInstance(killer);
			if (blackout == null) return;
			if (!blackout.isBlackoutActive()) return;
			int n = ProjektRedBlackout.extendAll(blackout, BLACKOUT_EXTEND_ON_KILL);
			if (n > 0) {
				// 只延长条目等于只延长了灯：黑暗与失明是触发时一次性给的，不会跟着走。
				// 这里把在场玩家身上那两份拉到跟条目同期。
				if (killer.level() instanceof net.minecraft.server.level.ServerLevel sl) {
					ProjektRedBlackoutFx.extendAll(sl, ProjektRedBlackout.maxTime(blackout));
				}
				blackout.sync();
				LOGGER.info("[projektred] blackout extended {} by kill", BLACKOUT_EXTEND_ON_KILL);
			}
		});
		// 三层标记的人被非红（含旁观、无角色）击杀，标记传给半径 5 格内最近的非杀手玩家，
		// 被传者听狼群音效。与上面两条同挂 OnPlayerKilledPlayer：读层数时死亡清理还没跑。
		io.wifi.starrailexpress.event.OnPlayerKilledPlayer.EVENT.register((victim, killer, reason) -> {
			if (killer == null || victim == null) return;
			if (layersOf(victim.getUUID()) < MAX_STACKS) return;
			var game = io.wifi.starrailexpress.cca.SREGameWorldComponent.getInstance(killer);
			if (game != null && game.isRole(killer, org.agmas.projektred.game.roles.killer.ProjektRedRole.PROJEKT_RED)) return;
			if (!(victim.level() instanceof net.minecraft.server.level.ServerLevel sl)) return;
			net.minecraft.server.level.ServerPlayer heir = findMarkHeir(sl, victim, TRANSFER_RANGE);
			if (heir == null) return;
			FEAR_MARKS.put(heir.getUUID(), MAX_STACKS);
			heir.playNotifySound(org.agmas.projektred.init.ModSounds.WOLF_TELEPORT,
				net.minecraft.sounds.SoundSource.PLAYERS, 1.0f, 1.0f);
			LOGGER.info("[projektred] marks x{} transferred to {}", MAX_STACKS, heir.getGameProfile().getName());
		});
		LOGGER.info("ProjektRed handler ready");
	}

	public static void clearAll() {
		clearAll(null);
	}

	/**
	 * 收尾清表。局末走这条：先把客户端手上那张标记表清空再清服务端，
	 * 否则人还在线却再也收不到空包，头顶的爪印会一直挂到退出游戏。
	 */
	public static void clearAll(net.minecraft.server.MinecraftServer server) {
		if (server != null) ProjektRedMarksSync.finishAll(server);
		FEAR_MARKS.clear();
		ProjektRedMarksSync.clear();
		ProjektRedSkills.clearWindows();
		ProjektRedUpgrade.clearAll();
	}

	/** 给被恐惧的人盖一层狩猎标记，上限三层 */
	public static void markFear(UUID victim) {
		if (victim == null) return;
		FEAR_MARKS.merge(victim, 1, (a, b) -> Math.min(MAX_STACKS, a + b));
	}

	/** 半径内最近的非杀手存活玩家；施暴者与非杀手阵营判定都走 SRE 自己的口径 */
	private static net.minecraft.server.level.ServerPlayer findMarkHeir(
			net.minecraft.server.level.ServerLevel level, net.minecraft.world.entity.Entity victim, double r) {
		net.minecraft.world.phys.AABB box = victim.getBoundingBox().inflate(r);
		net.minecraft.server.level.ServerPlayer best = null;
		double bestD = Double.MAX_VALUE;
		for (net.minecraft.server.level.ServerPlayer sp : level.getEntitiesOfClass(net.minecraft.server.level.ServerPlayer.class, box)) {
			if (sp.getUUID().equals(victim.getUUID())) continue;
			if (!sp.isAlive() || sp.isSpectator()) continue;
			if (io.wifi.starrailexpress.cca.SREGameWorldComponent.isKillerTeamStatic(sp)) continue;
			double d = sp.distanceToSqr(victim);
			if (d < bestD) {
				bestD = d;
				best = sp;
			}
		}
		return best;
	}

	/** 读某人身上的标记层数 */
	public static int layersOf(UUID victim) {
		if (victim == null) return 0;
		return Math.min(MAX_STACKS, FEAR_MARKS.getOrDefault(victim, 0));
	}

	/** 人一死标记就没了 */
	public static void dropMarks(UUID victim) {
		if (victim == null) return;
		FEAR_MARKS.remove(victim);
	}

	/** 袖剑实际冷却秒数：一层 50 / 两层 40 / 三层 30 */
	public static int sabreCooldownSeconds(int layers) {
		return sabreCooldownSeconds(layers, SABRE_BASE_COOLDOWN);
	}

	/** 同上，但基础值可换（买过强化传 30） */
	public static int sabreCooldownSeconds(int layers, int base) {
		int s = Math.min(MAX_STACKS, Math.max(0, layers));
		return Math.max(0, base - s * SABRE_REDUCE_PER_STACK);
	}

}
