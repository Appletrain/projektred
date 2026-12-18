package org.agmas.projektred.logic;

import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.cca.SREWorldBlackoutComponent;
import io.wifi.starrailexpress.contract.role.RoleBehaviorEvents;
import io.wifi.starrailexpress.game.GameConstants;
import io.wifi.starrailexpress.index.TMMItems;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import org.agmas.projektred.game.roles.killer.ProjektRedRole;
import org.agmas.projektred.init.ModSounds;
import org.agmas.projektred.shop.ProjektRedBlackoutShopEntry;

public final class ProjektRedBlackout implements RoleBehaviorEvents.Blackout {
    public static int extendAll(SREWorldBlackoutComponent blackout, int ticks) {
        return blackout == null ? 0 : blackout.extendActive(ticks);
    }

    public static int maxTime(SREWorldBlackoutComponent blackout) {
        return blackout == null ? 0 : blackout.longestRemaining();
    }

    @Override public boolean handles(Player player) {
        var game = SREGameWorldComponent.KEY.getNullable(player.level());
        return game != null && game.isRole(player, ProjektRedRole.PROJEKT_RED);
    }

    @Override public boolean activate(Player player, int duration) {
        var blackout = SREWorldBlackoutComponent.getInstance(player);
        if (blackout == null) return false;
        if (blackout.isBlackoutActive()) {
            if (extendAll(blackout, ProjektRedBlackoutShopEntry.EXTEND_TICKS) == 0) return false;
            if (player.level() instanceof ServerLevel level) {
                ProjektRedBlackoutFx.extendAll(level, maxTime(blackout));
                for (var other : level.players()) {
                    if (other != player && !handles(other)) {
                        other.getCooldowns().addCooldown(TMMItems.BLACKOUT, GameConstants.getBlackoutCooldownGlobal());
                    }
                }
            }
            blackout.sync();
        } else if (!blackout.triggerBlackout(true, ProjektRedBlackoutShopEntry.DURATION_TICKS)) return false;
        player.getCooldowns().addCooldown(TMMItems.BLACKOUT, ProjektRedBlackoutShopEntry.COOLDOWN_TICKS);
        if (player.level() instanceof ServerLevel level) {
            var sound = new ClientboundSoundPacket(BuiltInRegistries.SOUND_EVENT.wrapAsHolder(ModSounds.BLACKOUT),
                    SoundSource.PLAYERS, player.getX(), player.getY(), player.getZ(), 100f, 1f, level.random.nextLong());
            for (var target : level.players()) target.connection.send(sound);
        }
        return true;
    }
}
