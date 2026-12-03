package org.agmas.projektred.mixin;

import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.cca.SREPlayerShopComponent;
import io.wifi.starrailexpress.cca.SREWorldBlackoutComponent;
import io.wifi.starrailexpress.index.TMMItems;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemCooldowns;
import org.agmas.projektred.game.roles.killer.ProjektRedRole;
import org.agmas.projektred.init.ModSounds;
import org.agmas.projektred.shop.ProjektRedBlackoutShopEntry;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.lang.reflect.Field;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 关灯冷却在 SRE 里一共三处写入点：
 * 1. useBlackout(Player,int) 开头，场上已有灯就整条失败；
 * 2. triggerBlackout 成功后遍历 level.players()，给每个人写一份全局冷却，
 *    这一份被 habitrain 的 SREBlackoutGlobalCooldownMixin 用 ModifyArg 换掉了 lambda；
 * 3. 最后给施放者自己再写一份 ITEM_COOLDOWNS 里的时长。
 * ItemCooldowns 的写入是 put 覆盖，后一份整份盖掉前一份，不是取小。
 *
 * 所以红的关灯走 HEAD 分流（自己 5 秒灯、60 秒冷却，别人一份都不进）；
 * 而别人关灯时第 2 处照样会给红写一份全局冷却，那层没有角色判断。
 * 这里不跟 habitrain 抢同一个注入点，改用「开灯前记下红原本的剩余冷却，
 * 结束时原样还回去」——别人的冷却写入照旧，红的份额被还原。
 */
@Mixin(SREPlayerShopComponent.class)
public class ShopBlackoutMixin {

    private static final Map<UUID, Integer> SAVED = new ConcurrentHashMap<>();


    // useBlackout 有两个同名重载，必须带描述符；描述符里的 MC 类型写中介名
    @Inject(method = "useBlackout(Lnet/minecraft/class_1657;I)Z", at = @At("HEAD"), cancellable = true)
    private static void projektred$blackout(Player player, int ticks, CallbackInfoReturnable<Boolean> cir) {
        if (player == null) return;
        SREGameWorldComponent game = SREGameWorldComponent.getInstance(player);
        if (game == null) return;
        if (!game.isRole(player, ProjektRedRole.PROJEKT_RED)) return;

        SREWorldBlackoutComponent blackout = SREWorldBlackoutComponent.getInstance(player);
        if (blackout == null) return;

        // 场上已有灯：延长现有那盏，不再新开一盏
        boolean extending = blackout.blackOutRemainingTicks > 0;
        boolean ok = extending
                ? (extendExisting(blackout, ProjektRedBlackoutShopEntry.EXTEND_TICKS) > 0
                        && extendDarkness(player, blackout))
                : blackout.triggerBlackout(true, ProjektRedBlackoutShopEntry.DURATION_TICKS);
        if (ok && extending) {
            // 延长不算新开一盏，原版那层逐人写冷却不会走；这里按原版口径补写一遍，
            // 排除红自己（他走上面 60 秒那份）。数值取自 GameConstants，不落常量。
            if (player.level() instanceof ServerLevel sl2) {
                for (ServerPlayer other : sl2.players()) {
                    if (other == player) continue;
                    if (game.isRole(other, ProjektRedRole.PROJEKT_RED)) continue;
                    // 跟原版同一个取值入口，配置改了这里自动跟上，不写死数值
                    other.getCooldowns().addCooldown(TMMItems.BLACKOUT,
                            io.wifi.starrailexpress.game.GameConstants.getBlackoutCooldownGlobal());
                }
            }
            blackout.sync();
        }
        if (!ok) {
            cir.setReturnValue(false);
            return;
        }
        player.getCooldowns().addCooldown(TMMItems.BLACKOUT,
                ProjektRedBlackoutShopEntry.COOLDOWN_TICKS);

        // 我们这声也要全场听得到。level.playSound 播放范围按音量算，音量 1.0 只有 16 格，
        // 所以逐个玩家单发 ClientboundSoundPacket，不筛存活，位置放在触发者身上。
        if (player.level() instanceof ServerLevel sl) {
            ClientboundSoundPacket packet = new ClientboundSoundPacket(
                    BuiltInRegistries.SOUND_EVENT.wrapAsHolder(ModSounds.BLACKOUT),
                    SoundSource.PLAYERS,
                    player.getX(), player.getY(), player.getZ(),
                    // 音量 100 换算约 1600 格，等于全场；1.0 只有 16 格（原版 playSound 公式）
                    100.0f, 1.0f, sl.random.nextLong());
            for (ServerPlayer target : sl.players()) {
                target.connection.send(packet);
            }
        }

        cir.setReturnValue(true);
    }

    // 别人关灯：先记下在场每个红原本的剩余冷却，等原版写完再还回去
    @Inject(method = "useBlackout(Lnet/minecraft/class_1657;I)Z", at = @At("HEAD"))
    private static void projektred$saveRedCooldown(Player player, int ticks, CallbackInfoReturnable<Boolean> cir) {
        SAVED.clear();
        if (!(player.level() instanceof ServerLevel sl)) return;
        SREGameWorldComponent game = SREGameWorldComponent.getInstance(player);
        if (game == null) return;
        boolean selfIsRed = game.isRole(player, ProjektRedRole.PROJEKT_RED);
        if (selfIsRed) return;
        for (ServerPlayer sp : sl.players()) {
            if (!game.isRole(sp, ProjektRedRole.PROJEKT_RED)) continue;
            SAVED.put(sp.getUUID(), remainingTicks(sp.getCooldowns(), TMMItems.BLACKOUT));
        }
    }

    @Inject(method = "useBlackout(Lnet/minecraft/class_1657;I)Z", at = @At("RETURN"))
    private static void projektred$restoreRedCooldown(Player player, int ticks, CallbackInfoReturnable<Boolean> cir) {
        if (SAVED.isEmpty()) return;
        if (!(player.level() instanceof ServerLevel sl)) {
            SAVED.clear();
            return;
        }
        for (ServerPlayer sp : sl.players()) {
            Integer left = SAVED.get(sp.getUUID());
            if (left == null) continue;
            ItemCooldowns cd = sp.getCooldowns();
            if (left > 0) {
                if (remainingTicks(cd, TMMItems.BLACKOUT) != left) {
                    cd.addCooldown(TMMItems.BLACKOUT, left);
                }
            } else if (remainingTicks(cd, TMMItems.BLACKOUT) > 0) {
                cd.removeCooldown(TMMItems.BLACKOUT);
            }
        }
        SAVED.clear();
    }

    // 延长场上已有的灯：给 blackouts 里每条 time 加值。
    // BlackoutDetails 的 time 是 private 且没有 setter，只能反射写。
    private static int extendExisting(SREWorldBlackoutComponent blackout, int add) {
        int n = 0;
        for (Object d : blackout.blackouts) {
            try {
                Field f = d.getClass().getDeclaredField("time");
                f.setAccessible(true);
                f.setInt(d, f.getInt(d) + add);
                n++;
            } catch (Throwable ignored) {
            }
        }
        return n;
    }

    /**
     * 延长已有灯时，把在场玩家身上已有的黑暗与失明一并拉到跟条目同期。
     * 原版只在触发那一刻给一次，续条目本身不碰效果。
     */
    private static boolean extendDarkness(Player player, SREWorldBlackoutComponent blackout) {
        if (!(player.level() instanceof ServerLevel sl)) return true;
        org.agmas.projektred.logic.ProjektRedBlackoutFx.extendAll(
                sl, org.agmas.projektred.logic.ProjektRedBlackout.maxTime(blackout));
        return true;
    }

    // 读某个物品还剩多少 tick。ItemCooldowns 内部是 cooldowns 那个 Map 加 tickCount
    // 的全局计数，条目里 endTime 是结束时刻，相减即剩余。
    //
    // 字段名分两套：生产包里是中间名（field_8024 等），开发环境里是 named 名
    // （cooldowns/tickCount/endTime）。两套都试并缓存，换环境不会静默失效——
    // 原来写死中间名，named 环境读不到就一路返回 0，跟「真的没冷却」分不开。
    private static Field fMap;
    private static Field fTick;
    private static Field fEnd;
    private static boolean resolved;

    private static Field pick(Class<?> type, String... names) {
        for (String name : names) {
            try {
                Field f = type.getDeclaredField(name);
                f.setAccessible(true);
                return f;
            } catch (Throwable ignored) {
            }
        }
        return null;
    }

    private static void resolve() {
        if (resolved) return;
        resolved = true;
        fMap = pick(ItemCooldowns.class, "cooldowns", "field_8024");
        fTick = pick(ItemCooldowns.class, "tickCount", "field_8025");
        Class<?> inner = ItemCooldowns.class.getDeclaredClasses().length > 0
                ? ItemCooldowns.class.getDeclaredClasses()[0] : ItemCooldowns.class;
        fEnd = pick(inner, "endTime", "field_8027");
    }

    private static int remainingTicks(ItemCooldowns cd, Item item) {
        try {
            resolve();
            if (fMap == null || fTick == null || fEnd == null) return 0;
            Object entry = ((Map<?, ?>) fMap.get(cd)).get(item);
            if (entry == null) return 0;
            return Math.max(0, fEnd.getInt(entry) - fTick.getInt(cd));
        } catch (Throwable t) {
            return 0;
        }
    }
}
