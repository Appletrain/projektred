package org.agmas.projektred.init;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import org.agmas.projektred.ProjektRed;
import org.agmas.projektred.content.item.ProjektRedSabreItem;

public class ModItems {
	public static final ProjektRedSabreItem PROJEKT_RED_SABRE = new ProjektRedSabreItem(new Item.Properties().stacksTo(1));
	/** 商店「处决模式」条目的图标载体，无任何玩法逻辑，不进背包 */
	public static final Item EXECUTION_MODE = new Item(new Item.Properties().stacksTo(1));

	public static void init() {
		Registry.register(BuiltInRegistries.ITEM, ProjektRed.id("projekt_red_sabre"), PROJEKT_RED_SABRE);
		Registry.register(BuiltInRegistries.ITEM, ProjektRed.id("execution_mode"), EXECUTION_MODE);
	}
}
