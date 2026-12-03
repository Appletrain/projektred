package org.agmas.projektred.mixin;

import io.wifi.starrailexpress.api.GameMode;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import org.agmas.projektred.game.roles.killer.ProjektRedRole;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

/**
 * 红免疫巫毒伤害。
 *
 * 巫毒死亡走 VoodooDeathHandler 两条分支：
 * - 巫毒本人触发，走 forceKillPlayer，五参 killPlayer 最后一位传 true；
 * - 冷霄触发，走普通 killPlayer，最后一位传 false。
 *
 * 而 GameMode.killPlayer 里四道 allowDeath 门（Role.allowDeath / AllowPlayerDeath /
 * AllowPlayerDeathWithKiller / AfterShieldAllowPlayerDeath）后面都紧跟 iload 5 加 ifne，
 * force 为真时整层跳过。所以挂事件挡不住巫毒本人那条，只能拦这个方法本身。
 *
 * 注意：vanilla_override 的滞时鬼临时生命到点也复用同一个 voodoo 死因
 * （VanillaRoleService 里 GameUtils.killPlayer(victim, true, null, VOODOO)），
 * 只按死因判会把那条也挡掉，红被标记后永远不死。所以要先读
 * DelayerComponent.isForceEndingTempLife()，为真说明是临时生命结算，放行。
 * 该组件走反射访问，vanilla_override 不在时整条判据跳过。
 */
@Mixin(GameMode.class)
public class VoodooImmuneMixin {

    @Unique
    private static boolean projektred$reflectionResolved = false;
    @Unique
    private static Object projektred$delayerKey = null;
    @Unique
    private static Method projektred$get = null;
    @Unique
    private static Method projektred$isForceEnding = null;

    @Unique
    private static synchronized void projektred$resolveReflection() {
        if (projektred$reflectionResolved) return;
        projektred$reflectionResolved = true;
        try {
            Class<?> comps = Class.forName("com.habitrain.vanillaoverride.component.VanillaComponents");
            Field kf = comps.getField("DELAYER");
            projektred$delayerKey = kf.get(null);
            Class<?> keyClass = Class.forName("org.ladysnake.cca.api.v3.component.ComponentKey");
            // 用 getNullable 而不是 get：组件未提供时静默返 null，不必靠异常做控制流。
            projektred$get = keyClass.getMethod("getNullable", Object.class);
            Class<?> compClass = Class.forName("com.habitrain.vanillaoverride.component.DelayerComponent");
            projektred$isForceEnding = compClass.getMethod("isForceEndingTempLife");
        } catch (Throwable ignored) {
            projektred$delayerKey = null;
            projektred$get = null;
            projektred$isForceEnding = null;
        }
    }

    @Unique
    private static boolean projektred$isTempLifeEnding(Player victim) {
        projektred$resolveReflection();
        if (projektred$delayerKey == null || projektred$get == null || projektred$isForceEnding == null) return false;
        try {
            Object comp = projektred$get.invoke(projektred$delayerKey, victim);
            if (comp == null) return false;
            Object r = projektred$isForceEnding.invoke(comp);
            return r instanceof Boolean && (Boolean) r;
        } catch (Throwable ignored) {
            return false;
        }
    }

    @Inject(method = "killPlayer(Lnet/minecraft/class_1657;ZLnet/minecraft/class_1657;Lnet/minecraft/class_2960;Z)V",
            at = @At("HEAD"), cancellable = true)
    private void projektred$immuneVoodoo(Player victim, boolean isKiller, Player killer,
                                         ResourceLocation deathReason, boolean force, CallbackInfo ci) {
        if (victim == null || deathReason == null) return;
        if (!"voodoo".equals(deathReason.getPath())) return;
        SREGameWorldComponent game = SREGameWorldComponent.getInstance(victim);
        if (game == null) return;
        if (!game.isRole(victim, ProjektRedRole.PROJEKT_RED)) return;
        // 滞时鬼临时生命到点：同一个 voodoo 死因，必须放行，否则红永远不会死。
        if (projektred$isTempLifeEnding(victim)) return;
        ci.cancel();
    }
}
