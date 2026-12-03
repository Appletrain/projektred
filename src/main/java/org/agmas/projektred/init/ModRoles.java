package org.agmas.projektred.init;

import org.agmas.projektred.game.roles.killer.ProjektRedRole;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class ModRoles {
	private static final Logger LOGGER = LoggerFactory.getLogger("ProjektRed-Roles");

	public static void init() {
		ProjektRedRole.init();
		LOGGER.info("Registered role: PROJEKT_RED={}", ProjektRedRole.PROJEKT_RED_ID);
	}
}
