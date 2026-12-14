package fr.limbbylimb.server;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import fr.limbbylimb.limb.Limb;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import java.util.Collection;
import java.util.EnumSet;
import java.util.Set;

/**
 * {@code /limb <targets> <right_arm|left_arm|right_leg|left_leg|head|all> <remove|restore>}: takes limbs
 * away from players or gives them back ({@link PlayerLimbs}), for testing and administration.
 * {@code all remove} takes the four limbs, not the head (taking it off will be a kill once the game
 * decides so): the head only goes on its own. {@code all restore} gives everything back, head included.
 * Operators only (level 2, like {@code /gamemode}). Returns how many players changed.
 */
public final class LimbCommand {

    private static final String TARGETS = "targets";

    private LimbCommand() {}

    static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        var targets = Commands.argument(TARGETS, EntityArgument.players());
        for (Limb limb : Limb.values()) targets.then(choice(limb.id(), EnumSet.of(limb), EnumSet.of(limb)));
        targets.then(choice("all", Limb.limbs(), EnumSet.allOf(Limb.class)));
        dispatcher.register(Commands.literal("limb")
                //? if >=26.1 {
                /*.requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                *///?} else {
                .requires(source -> source.hasPermission(Commands.LEVEL_GAMEMASTERS))
                //?}
                .then(targets));
    }

    /** {@code name remove} and {@code name restore}, each with the parts it changes. */
    private static LiteralArgumentBuilder<CommandSourceStack> choice(String name, Set<Limb> removed, Set<Limb> restored) {
        return Commands.literal(name)
                .then(Commands.literal("remove").executes(context -> run(context, name, removed, true)))
                .then(Commands.literal("restore").executes(context -> run(context, name, restored, false)));
    }

    private static int run(CommandContext<CommandSourceStack> context, String name, Set<Limb> limbs, boolean remove)
            throws CommandSyntaxException {
        Collection<ServerPlayer> players = EntityArgument.getPlayers(context, TARGETS);
        int changed = 0;
        for (ServerPlayer player : players) {
            if (remove ? PlayerLimbs.remove(player, limbs) : PlayerLimbs.restore(player, limbs)) changed++;
        }
        String action = remove ? "remove" : "restore";
        Component limbName = Component.translatable("limb.limbbylimb." + name);
        if (changed == 0) {
            context.getSource().sendFailure(Component.translatable("commands.limbbylimb.limb." + action + ".unchanged"));
        } else if (players.size() == 1) {
            Component player = players.iterator().next().getDisplayName();
            context.getSource().sendSuccess(() -> Component.translatable("commands.limbbylimb.limb." + action + ".single", limbName, player), true);
        } else {
            int count = changed;
            context.getSource().sendSuccess(() -> Component.translatable("commands.limbbylimb.limb." + action + ".multiple", limbName, count), true);
        }
        return changed;
    }
}
