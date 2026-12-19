package org.agmas.projektred;

import com.habitrain.core.api.role.v3.RoleBehaviorBootstrap;
import com.habitrain.core.api.role.v3.RoleBindings;
import com.habitrain.core.api.role.v3.definition.RoleDefinition;
import org.agmas.projektred.game.roles.killer.ProjektRedRole;

public final class RoleProvider implements RoleBehaviorBootstrap {
    @Override public void onCommitted() {
        io.wifi.starrailexpress.contract.role.RoleBehaviorEvents.REMOTE_VOICE_LISTENER.register(player -> {
            if (!(player instanceof net.minecraft.server.level.ServerPlayer server)
                    || !org.agmas.projektred.logic.ProjektRedSkills.isInWindow(server)) return false;
            var world = io.wifi.starrailexpress.cca.SREGameWorldComponent.getInstance(server);
            return world != null && world.isRole(server, ProjektRedRole.PROJEKT_RED);
        });
    }

    @Override public boolean requiresClient() { return true; }

    @Override
    public void register(RoleBindings registrar) {
        registrar.bind(ProjektRedRole.PROJEKT_RED);
    }
}
