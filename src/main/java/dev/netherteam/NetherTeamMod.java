package dev.netherteam;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

public class NetherTeamMod implements ModInitializer {

    @Override
    public void onInitialize() {
        KitManager.createDefaults();
        ServerTickEvents.END_SERVER_TICK.register(server -> Spawner.tick());
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> Spawner.clear());

        // Fase tardia: roda depois do VexBot ter registrado /vexbot
        Identifier late = Identifier.fromNamespaceAndPath("netherteam", "late");
        CommandRegistrationCallback.EVENT.addPhaseOrdering(Event.DEFAULT_PHASE, late);
        CommandRegistrationCallback.EVENT.register(late, (dispatcher, registry, env) -> register(dispatcher));
    }

    private static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("netherteam")
                .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                .then(team("spawn"))
                .then(army("army"))
                .then(Commands.literal("reload").executes(ctx -> reload(ctx.getSource()))));

        // Atalhos dentro de /vexbot, só se o VexBot já registrou o comando
        if (dispatcher.getRoot().getChild("vexbot") != null) {
            dispatcher.register(Commands.literal("vexbot")
                    .then(team("spawn_nether_team"))
                    .then(army("spawn_nether_army")));
        }
    }

    private static LiteralArgumentBuilder<CommandSourceStack> team(String name) {
        return Commands.literal(name)
                .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                .executes(ctx -> Spawner.spawnTeam(ctx.getSource()));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> army(String name) {
        return Commands.literal(name)
                .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                .then(Commands.argument("quantidade", IntegerArgumentType.integer(1, 50))
                        .executes(ctx -> Spawner.spawnArmy(ctx.getSource(),
                                IntegerArgumentType.getInteger(ctx, "quantidade"))));
    }

    private static int reload(CommandSourceStack source) {
        int errors = 0;
        for (String kit : KitManager.KITS) {
            try {
                KitManager.load(kit);
            } catch (Exception e) {
                errors++;
                source.sendFailure(Component.literal(kit + ".json: " + e.getMessage()));
            }
        }
        int ok = KitManager.KITS.size() - errors;
        source.sendSuccess(() -> Component.literal(ok + " kits válidos."), false);
        return ok;
    }
}
