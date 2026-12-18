package org.agmas.projektred;

import io.wifi.starrailexpress.contract.role.RoleBehaviorEvents;
import io.wifi.starrailexpress.contract.match.PlayerRuleEvents;
import org.agmas.projektred.logic.ProjektRedBlackout;
import org.agmas.projektred.logic.ProjektRedUpgrade;
import net.minecraft.server.level.ServerPlayer;
import net.fabricmc.api.ModInitializer;
import net.minecraft.resources.ResourceLocation;
import org.agmas.projektred.init.ModItems;
import org.agmas.projektred.init.ModSounds;
import org.agmas.projektred.init.ModRoles;
import org.agmas.projektred.logic.ProjektRedNet;
import org.agmas.projektred.logic.ProjektRedSkills;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class ProjektRed implements ModInitializer {
	public static final String MOD_ID = "projektred";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	@Override
	public void onInitialize() {
		LOGGER.info("Loading ProjektRed...");
		ProjektRedNet.init();
		ModItems.init();
		ModSounds.init();
		ModRoles.init();
        RoleBehaviorEvents.registerBlackout(new ProjektRedBlackout());
        PlayerRuleEvents.SILENT_STEPS.register(player -> player instanceof ServerPlayer server && ProjektRedUpgrade.has(server));
		ProjektRedSkills.init();
		org.agmas.projektred.logic.ProjektRedFear.init();
		org.agmas.projektred.logic.ProjektRedMarksSync.init();
		org.agmas.projektred.logic.SabreDrawSound.init();
		LOGGER.info("ProjektRed loaded successfully!");
	}

	public static ResourceLocation id(String path) {
		return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
	}
}
