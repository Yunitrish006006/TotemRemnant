package dev.totem.remnant.inventory;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.ParseContext;
import net.minecraft.commands.ServerPlayerSuggestionContext;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.PermissionSet;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.server.players.NameAndId;

/** Ensures the shared player-visible root does not expose Remnant administration. */
public final class ContainerSafetyCommandAuthorizationGameTest {
    @SuppressWarnings("removal")
    @GameTest(maxTicks = 20)
    public void totemRootExistsButContainerScanRemainsAdministratorOnly(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        try {
            helper.getLevel().getServer().getPlayerList().getOps().remove(new NameAndId(player.getGameProfile()));
            CommandSourceStack source = player.createCommandSourceStack();
            var commands = helper.getLevel().getServer().getCommands();
            require(helper, !player.permissions().hasPermission(Permissions.COMMANDS_ADMIN),
                    "Expected a non-administrator test player");
            require(helper, commands.suggestionBox().parse("tote", new ServerPlayerSuggestionContext(player))
                            .computeSuggestions().join().getList().stream().anyMatch(s -> s.getText().equals("totem")),
                    "Shared /totem command root is not visible to a normal player");
            try {
                commands.parseBox().parse("totem containers scan",
                        ParseContext.of(source.withPermission(PermissionSet.ALL_PERMISSIONS))).unpack();
            } catch (CommandSyntaxException exception) {
                throw helper.assertionException("Administrator command did not parse: " + exception.getMessage());
            }
            boolean denied = false;
            try {
                commands.parseBox().parse("totem containers scan",
                        ParseContext.of(source.withPermission(PermissionSet.NO_PERMISSIONS))).unpack();
            } catch (CommandSyntaxException expected) {
                denied = true;
            }
            require(helper, denied, "Normal player unexpectedly has access to container diagnostics");
            helper.succeed();
        } finally {
            player.discard();
        }
    }

    private static void require(GameTestHelper helper, boolean condition, String message) {
        if (!condition) {
            throw helper.assertionException(message);
        }
    }
}
