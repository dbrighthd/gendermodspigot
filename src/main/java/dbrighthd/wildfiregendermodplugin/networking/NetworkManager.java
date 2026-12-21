package dbrighthd.wildfiregendermodplugin.networking;

import dbrighthd.wildfiregendermodplugin.GenderModPlugin;
import dbrighthd.wildfiregendermodplugin.networking.minecraft.CraftInputStream;
import dbrighthd.wildfiregendermodplugin.networking.minecraft.CraftOutputStream;
import dbrighthd.wildfiregendermodplugin.networking.wildfire.ModSyncPacket;
import dbrighthd.wildfiregendermodplugin.networking.wildfire.ModSyncPacketV2;
import dbrighthd.wildfiregendermodplugin.networking.wildfire.ModSyncPacketV3;
import dbrighthd.wildfiregendermodplugin.networking.wildfire.ModSyncPacketV4;
import dbrighthd.wildfiregendermodplugin.networking.wildfire.ModSyncPacketV5;
import dbrighthd.wildfiregendermodplugin.networking.wildfire.ModSyncPacketV6;
import dbrighthd.wildfiregendermodplugin.wildfire.ModConstants;
import dbrighthd.wildfiregendermodplugin.wildfire.ModUser;
import io.papermc.paper.connection.PlayerCommonConnection;
import io.papermc.paper.connection.PlayerConfigurationConnection;
import org.bukkit.entity.Player;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Map;
import java.util.UUID;

/**
 * Serializes mod data and routes it through each recipient's registered transport.
 *
 * @author winnpixie
 */
public class NetworkManager {
    public static final int SYNC_HELLO_VERSION = 1;
    public static final int CONFIGURATION_SYNC_HELLO_VERSION = 2;

    private static final Map<Integer, ModSyncPacket> PACKET_FORMATS = Map.of(
            2, new ModSyncPacketV2(),
            3, new ModSyncPacketV3(),
            4, new ModSyncPacketV4(),
            5, new ModSyncPacketV5(),
            6, new ModSyncPacketV6()
    );

    private final GenderModPlugin plugin;
    private ModSyncPacket packetFormat;

    public NetworkManager(GenderModPlugin plugin) {
        this.plugin = plugin;
    }

    public boolean init() {
        int protocolVersion = plugin.getConfig().getInt("mod.protocol", -1);
        packetFormat = protocolVersion == -1 ? PACKET_FORMATS.get(6) : PACKET_FORMATS.get(protocolVersion);
        if (packetFormat == null) return false;

        plugin.getCustomLogger().info("Using protocol %d for mod version(s) %s",
                packetFormat.getVersion(), packetFormat.getModRange());
        return true;
    }

    public boolean supportsHello() {
        return packetFormat != null && packetFormat.getVersion() >= 5;
    }

    public boolean supportsConfigurationHello() {
        return packetFormat != null && packetFormat.getVersion() >= 6;
    }

    public String serverboundHelloChannel() {
        return supportsConfigurationHello()
                ? ModConstants.SERVERBOUND_HELLO
                : ModConstants.LEGACY_SERVERBOUND_HELLO;
    }

    public String clientboundHelloChannel() {
        return supportsConfigurationHello()
                ? ModConstants.CLIENTBOUND_HELLO
                : ModConstants.LEGACY_CLIENTBOUND_HELLO;
    }

    public boolean sendConfigurationHello(PlayerConfigurationConnection target) {
        if (!supportsConfigurationHello()) return false;

        String channel = clientboundHelloChannel();
        if (!target.getListeningPluginChannels().contains(channel)) {
            plugin.getCustomLogger().warning(
                    "Cannot send configuration hello to %s: client is not listening on %s",
                    target.getProfile().getName(), channel);
            return false;
        }

        try (ByteArrayOutputStream payload = new ByteArrayOutputStream();
             CraftOutputStream output = new CraftOutputStream(payload)) {
            output.writeVarInt(1);
            output.writeVarInt(CONFIGURATION_SYNC_HELLO_VERSION);
            target.sendPluginMessage(plugin, channel, payload.toByteArray());
            plugin.getCustomLogger().debug("Sent configuration sync hello to %s", target.getProfile().getName());
            return true;
        } catch (IOException ex) {
            plugin.getCustomLogger().warning(ex, "Could not send configuration hello to %s",
                    target.getProfile().getName());
            return false;
        }
    }

    public void syncTo(Player target) {
        for (ModUser user : plugin.getUserManager().snapshot()) {
            sendEncoded(target, encodeUser(user));
        }
    }

    public void broadcast(Player source, ModUser user) {
        EncodedUser encoded = encodeUser(user);
        for (Player recipient : plugin.getServer().getOnlinePlayers()) {
            if (!recipient.getUniqueId().equals(source.getUniqueId())) {
                sendEncoded(recipient, encoded);
            }
        }
    }

    public ModUser deserializeUser(byte[] data, boolean forge) throws IOException {
        return deserializeUser(data, forge, null);
    }

    public ModUser deserializeUser(byte[] data, boolean forge, UUID senderId) throws IOException {
        try (CraftInputStream input = CraftInputStream.ofBytes(data)) {
            if (forge && input.readUnsignedByte() != 1) {
                throw new IOException("Invalid Forge packet discriminator");
            }

            ModSyncPacket format = formatFor(forge);
            ModUser user = senderId == null ? format.read(input) : format.read(input, senderId);
            if (input.available() != 0) {
                throw new IOException("Unexpected trailing data in sync payload");
            }
            ModUserValidator.validate(user);
            return user;
        } catch (RuntimeException ex) {
            throw new IOException("Could not deserialize user (forge=" + forge + ")", ex);
        }
    }

    public HelloResult handleHello(PlayerCommonConnection target, byte[] data) throws IOException {
        try (CraftInputStream input = CraftInputStream.ofBytes(data)) {
            int clientVersion = input.readVarInt();
            if (input.available() != 0) {
                throw new IOException("Unexpected trailing data in sync hello");
            }

            int helloVersion = supportsConfigurationHello()
                    ? CONFIGURATION_SYNC_HELLO_VERSION
                    : SYNC_HELLO_VERSION;
            if (!supportsConfigurationHello()) {
                try (ByteArrayOutputStream payload = new ByteArrayOutputStream();
                     CraftOutputStream output = new CraftOutputStream(payload)) {
                    output.writeVarInt(helloVersion);
                    sendIfListening(target, clientboundHelloChannel(), payload.toByteArray());
                }
            }
            return new HelloResult(clientVersion, clientVersion == helloVersion);
        } catch (RuntimeException ex) {
            throw new IOException("Could not handle sync hello", ex);
        }
    }

    private EncodedUser encodeUser(ModUser user) {
        return new EncodedUser(user.userId(), serializeUser(user, false), serializeUser(user, true));
    }

    private byte[] serializeUser(ModUser user, boolean forge) {
        try (ByteArrayOutputStream payload = new ByteArrayOutputStream();
             CraftOutputStream output = new CraftOutputStream(payload)) {
            if (forge) output.writeByte(1);

            formatFor(forge).write(user, output);
            return payload.toByteArray();
        } catch (IOException | RuntimeException ex) {
            plugin.getCustomLogger().warning(ex, "Could not serialize user (forge=%s)", forge);
            return new byte[0];
        }
    }

    private void sendEncoded(Player target, EncodedUser user) {
        if (!target.isOnline() || target.getUniqueId().equals(user.userId())) return;

        String channel = plugin.getSyncStateCoordinator().preferredChannel(target);
        if ((ModConstants.SYNC.equals(channel) || ModConstants.CLIENTBOUND_SYNC.equals(channel))
                && user.fabricData().length > 0) {
            target.sendPluginMessage(plugin, channel, user.fabricData());
        } else if (ModConstants.FORGE.equals(channel) && user.forgeData().length > 0) {
            target.sendPluginMessage(plugin, channel, user.forgeData());
        }
    }

    private void sendIfListening(PlayerCommonConnection target, String channel, byte[] data) {
        if (target.getListeningPluginChannels().contains(channel)) {
            target.sendPluginMessage(plugin, channel, data);
        }
    }

    private ModSyncPacket formatFor(boolean forge) {
        return forge && supportsConfigurationHello() ? PACKET_FORMATS.get(5) : packetFormat;
    }

    private record EncodedUser(UUID userId, byte[] fabricData, byte[] forgeData) {
    }

    public record HelloResult(int clientVersion, boolean compatible) {
    }
}
