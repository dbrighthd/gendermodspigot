package dbrighthd.wildfiregendermodplugin.listeners;

import dbrighthd.wildfiregendermodplugin.GenderModPlugin;
import dbrighthd.wildfiregendermodplugin.networking.InboundPacketGuard;
import dbrighthd.wildfiregendermodplugin.networking.NetworkManager;
import dbrighthd.wildfiregendermodplugin.wildfire.ModConstants;
import dbrighthd.wildfiregendermodplugin.wildfire.ModUser;
import io.papermc.paper.connection.PlayerCommonConnection;
import io.papermc.paper.connection.PlayerConnection;
import io.papermc.paper.connection.PlayerConfigurationConnection;
import io.papermc.paper.connection.PlayerGameConnection;
import org.bukkit.entity.Player;
import org.bukkit.plugin.messaging.PluginMessageListener;
import org.jetbrains.annotations.NotNull;

import java.io.IOException;
import java.util.UUID;

/**
 * Handles payload packets from mod users.
 *
 * @author winnpixie
 */
public class ModPayloadListener implements PluginMessageListener {
    private final GenderModPlugin plugin;

    public ModPayloadListener(GenderModPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public void onPluginMessageReceived(@NotNull String channel, @NotNull Player player, byte[] message) {
        // Paper invokes the connection overload for both play and configuration payloads.
    }

    @Override
    public void onPluginMessageReceived(
            @NotNull String channel,
            @NotNull PlayerConnection connection,
            byte[] message) {
        if (!(connection instanceof PlayerCommonConnection commonConnection)) return;

        if (channel.equals(plugin.getNetworkManager().serverboundHelloChannel())) {
            handleHello(commonConnection, message);
            return;
        }

        if (!channel.equals(ModConstants.SEND_GENDER_INFO)
                && !channel.equals(ModConstants.FORGE)
                && !channel.equals(ModConstants.SERVERBOUND_SYNC)) return;

        boolean modernSync = channel.equals(ModConstants.SERVERBOUND_SYNC);
        if (modernSync && !plugin.getNetworkManager().supportsConfigurationHello()) return;
        if (!(connection instanceof PlayerGameConnection gameConnection)) return;

        Player player = gameConnection.getPlayer();
        UUID playerId = player.getUniqueId();
        String playerName = player.getName();
        if (message.length > InboundPacketGuard.MAX_SYNC_BYTES) {
            warn(playerId, playerName, "Rejected oversized sync payload from %s (" + message.length + " bytes)");
            return;
        }

        if (!plugin.getInboundPacketGuard().tryAcquire(playerId)) {
            warn(playerId, playerName, "Rate limit exceeded by %s; dropping client payloads");
            return;
        }

        ModUser user;
        try {
            user = modernSync
                    ? plugin.getNetworkManager().deserializeUser(message, false, playerId)
                    : plugin.getNetworkManager().deserializeUser(message, channel.equals(ModConstants.FORGE));
        } catch (IOException ex) {
            warn(playerId, playerName, ex, "Rejected malformed sync payload from %s");
            return;
        }

        if (!playerId.equals(user.userId())) {
            warn(playerId, playerName, "Unauthorized configuration update by %s for " + user.userId());

            // Early return, unauthorized attempt to set another player's data.
            return;
        }

        plugin.getUserManager().put(user);
        plugin.getCustomLogger().debug("Stored %s as %s",
                player.getName(), user.configuration().generalOptions().genderIdentity().name());

        plugin.getNetworkManager().broadcast(player, user);
    }

    private void handleHello(PlayerCommonConnection connection, byte[] message) {
        UUID playerId;
        String playerName;
        if (connection instanceof PlayerConfigurationConnection configurationConnection) {
            if (!plugin.getNetworkManager().supportsConfigurationHello()) return;
            var profile = configurationConnection.getProfile();
            playerId = profile.getId();
            if (playerId == null) {
                plugin.getCustomLogger().warning("Rejected configuration-phase hello without a player UUID");
                return;
            }
            playerName = profile.getName() == null ? playerId.toString() : profile.getName();
        } else if (connection instanceof PlayerGameConnection gameConnection) {
            if (!plugin.getNetworkManager().supportsHello()) return;
            Player player = gameConnection.getPlayer();
            playerId = player.getUniqueId();
            playerName = player.getName();
        } else {
            return;
        }

        if (message.length > InboundPacketGuard.MAX_HELLO_BYTES) {
            warn(playerId, playerName, "Rejected oversized hello payload from %s (" + message.length + " bytes)");
            return;
        }
        if (!plugin.getInboundPacketGuard().tryAcquire(playerId)) {
            warn(playerId, playerName, "Rate limit exceeded by %s; dropping client payloads");
            return;
        }

        try {
            NetworkManager.HelloResult result = plugin.getNetworkManager().handleHello(connection, message);
            if (result.compatible()) {
                plugin.getCustomLogger().debug("Accepted sync hello from %s (protocol %d)",
                        playerName, result.clientVersion());
                plugin.getSyncStateCoordinator().onHelloAccepted(connection);
            } else {
                warn(playerId, playerName,
                        "Unsupported sync hello version from %s: " + result.clientVersion());
            }
        } catch (IOException ex) {
            warn(playerId, playerName, ex, "Rejected malformed hello payload from %s");
        }
    }

    private void warn(UUID playerId, String playerName, String message) {
        if (plugin.getInboundPacketGuard().shouldWarn(playerId)) {
            plugin.getCustomLogger().warning(message, playerName);
        }
    }

    private void warn(UUID playerId, String playerName, Throwable throwable, String message) {
        if (plugin.getInboundPacketGuard().shouldWarn(playerId)) {
            plugin.getCustomLogger().warning(throwable, message, playerName);
        }
    }
}
