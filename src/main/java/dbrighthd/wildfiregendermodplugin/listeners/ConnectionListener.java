package dbrighthd.wildfiregendermodplugin.listeners;

import dbrighthd.wildfiregendermodplugin.GenderModPlugin;
import io.papermc.paper.event.connection.configuration.AsyncPlayerConnectionConfigureEvent;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRegisterChannelEvent;
import org.bukkit.event.player.PlayerUnregisterChannelEvent;

import java.util.UUID;

/**
 * Handles player channel and lifecycle events.
 *
 * @author winnpixie
 */
public class ConnectionListener implements Listener {
    private final GenderModPlugin plugin;

    public ConnectionListener(GenderModPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    void onChannelRegistered(PlayerRegisterChannelEvent event) {
        plugin.getSyncStateCoordinator().onChannelRegistered(event.getPlayer(), event.getChannel());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    void onChannelUnregistered(PlayerUnregisterChannelEvent event) {
        plugin.getSyncStateCoordinator().onChannelUnregistered(event.getPlayer(), event.getChannel());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    void onPlayerJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        for (String channel : player.getListeningPluginChannels()) {
            plugin.getSyncStateCoordinator().onChannelRegistered(player, channel);
        }
    }

    @EventHandler
    void onPlayerConfigure(AsyncPlayerConnectionConfigureEvent event) {
        plugin.getNetworkManager().sendConfigurationHello(event.getConnection());
    }

    @EventHandler(priority = EventPriority.LOWEST)
    void onPlayerQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        UUID uuid = player.getUniqueId();

        plugin.getCustomLogger().debug("Removing %s", player.getName());
        plugin.getSyncStateCoordinator().remove(player);
        plugin.getInboundPacketGuard().remove(uuid);
        plugin.getUserManager().remove(uuid);
    }
}
