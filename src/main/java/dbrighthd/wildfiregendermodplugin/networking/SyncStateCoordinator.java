package dbrighthd.wildfiregendermodplugin.networking;

import dbrighthd.wildfiregendermodplugin.GenderModPlugin;
import dbrighthd.wildfiregendermodplugin.wildfire.ModConstants;
import io.papermc.paper.connection.PlayerConfigurationConnection;
import io.papermc.paper.connection.PlayerConnection;
import io.papermc.paper.connection.PlayerGameConnection;
import org.bukkit.entity.Player;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

public final class SyncStateCoordinator {
    private final GenderModPlugin plugin;
    private final ConcurrentMap<UUID, ViewerState> viewers = new ConcurrentHashMap<>();

    public SyncStateCoordinator(GenderModPlugin plugin) {
        this.plugin = plugin;
    }

    public void onChannelRegistered(Player viewer, String channel) {
        if (!isSyncChannel(channel)) return;

        ViewerState state = state(viewer);
        boolean catchUp;
        synchronized (state) {
            boolean wasReady = preferredChannel(state) != null;
            if (!state.channels.add(channel)) return;
            catchUp = !wasReady && preferredChannel(state) != null;
        }
        if (catchUp) plugin.getNetworkManager().syncTo(viewer);
    }

    public void onChannelUnregistered(Player viewer, String channel) {
        if (!isSyncChannel(channel)) return;

        ViewerState state = viewers.get(viewer.getUniqueId());
        if (state == null) return;

        synchronized (state) {
            state.channels.remove(channel);
            if (channel.equals(ModConstants.SYNC) || channel.equals(ModConstants.CLIENTBOUND_SYNC)) {
                state.helloAccepted = false;
            }
        }
    }

    public void onHelloAccepted(PlayerConnection connection) {
        if (!plugin.getNetworkManager().supportsHello()) return;

        UUID viewerId;
        Player viewer = null;
        if (connection instanceof PlayerConfigurationConnection configurationConnection) {
            viewerId = configurationConnection.getProfile().getId();
        } else if (connection instanceof PlayerGameConnection gameConnection) {
            viewer = gameConnection.getPlayer();
            viewerId = viewer.getUniqueId();
        } else {
            return;
        }
        if (viewerId == null) return;

        ViewerState state = state(viewerId);
        boolean catchUp;
        synchronized (state) {
            boolean wasReady = preferredChannel(state) != null;
            state.helloAccepted = true;
            catchUp = !wasReady && preferredChannel(state) != null;
        }
        if (catchUp && viewer != null) plugin.getNetworkManager().syncTo(viewer);
    }

    public String preferredChannel(Player viewer) {
        ViewerState state = viewers.get(viewer.getUniqueId());
        if (state == null) return null;

        synchronized (state) {
            return preferredChannel(state);
        }
    }

    public void remove(Player player) {
        viewers.remove(player.getUniqueId());
    }

    public void clear() {
        viewers.clear();
    }

    private ViewerState state(Player viewer) {
        return viewers.computeIfAbsent(viewer.getUniqueId(), ignored -> new ViewerState());
    }

    private ViewerState state(UUID viewerId) {
        return viewers.computeIfAbsent(viewerId, ignored -> new ViewerState());
    }

    private String preferredChannel(ViewerState state) {
        if (state.channels.contains(ModConstants.CLIENTBOUND_SYNC)
                && (!plugin.getNetworkManager().supportsHello() || state.helloAccepted)) {
            return ModConstants.CLIENTBOUND_SYNC;
        }
        if (state.channels.contains(ModConstants.SYNC)
                && (!plugin.getNetworkManager().supportsHello() || state.helloAccepted)) {
            return ModConstants.SYNC;
        }
        if (state.channels.contains(ModConstants.FORGE)) return ModConstants.FORGE;
        return null;
    }

    private static boolean isSyncChannel(String channel) {
        return channel.equals(ModConstants.SYNC)
                || channel.equals(ModConstants.CLIENTBOUND_SYNC)
                || channel.equals(ModConstants.FORGE);
    }

    private static final class ViewerState {
        private final Set<String> channels = new HashSet<>();
        private boolean helloAccepted;
    }
}
