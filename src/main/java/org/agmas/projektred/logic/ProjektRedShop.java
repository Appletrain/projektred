package org.agmas.projektred.logic;

import io.wifi.starrailexpress.index.TMMItems;
import io.wifi.starrailexpress.util.ShopEntry;
import net.minecraft.world.item.ItemStack;
import org.agmas.projektred.game.roles.killer.ProjektRedRole;
import org.agmas.projektred.init.ModItems;
import org.agmas.projektred.shop.ProjektRedBlackoutShopEntry;
import org.agmas.projektred.shop.ProjektRedUpgradeShopEntry;

import java.util.ArrayList;
import java.util.List;

public final class ProjektRedShop {

    private ProjektRedShop() {
    }

    public static List<ShopEntry> build() {
        int lockpick = 50;
        List<ShopEntry> out = new ArrayList<>(5);
        out.add(new ShopEntry(new ItemStack(ModItems.PROJEKT_RED_SABRE), ProjektRedRole.SABRE_PRICE, ShopEntry.Type.WEAPON));
        out.add(new ShopEntry(new ItemStack(TMMItems.LOCKPICK), lockpick, ShopEntry.Type.TOOL));
        out.add(new ProjektRedBlackoutShopEntry(new ItemStack(TMMItems.BLACKOUT), ProjektRedRole.BLACKOUT_PRICE));
        out.add(new ShopEntry(new ItemStack(TMMItems.POISON_VIAL), ProjektRedRole.POISON_PRICE, ShopEntry.Type.TOOL));
        out.add(new ProjektRedUpgradeShopEntry(upgradeStack()));
        return out;
    }

    /** 强化条目用袖剑本身当图标，名字在 lang 里覆盖 */
    private static ItemStack upgradeStack() {
        ItemStack s = new ItemStack(ModItems.EXECUTION_MODE);
        s.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME,
                net.minecraft.network.chat.Component.translatable("item.projektred.sabre_upgrade"));
        s.set(net.minecraft.core.component.DataComponents.LORE, lore(
                "tooltip.projektred.sabre_upgrade.1",
                "tooltip.projektred.sabre_upgrade.2"));
        return s;
    }

    /** 条目说明用 lore 承载：商店悬停画的就是物品自身 tooltip */
    private static net.minecraft.world.item.component.ItemLore lore(String... keys) {
        List<net.minecraft.network.chat.Component> lines = new ArrayList<>();
        for (String key : keys) {
            lines.add(net.minecraft.network.chat.Component.translatable(key)
                    .withStyle(net.minecraft.ChatFormatting.GRAY));
        }
        return new net.minecraft.world.item.component.ItemLore(lines);
    }
}
