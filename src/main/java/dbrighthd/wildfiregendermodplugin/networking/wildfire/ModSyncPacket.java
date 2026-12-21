package dbrighthd.wildfiregendermodplugin.networking.wildfire;

import dbrighthd.wildfiregendermodplugin.networking.minecraft.CraftInputStream;
import dbrighthd.wildfiregendermodplugin.networking.minecraft.CraftOutputStream;
import dbrighthd.wildfiregendermodplugin.wildfire.ModUser;

import java.io.IOException;
import java.util.UUID;

/**
 * Network packet for sending and receiving a user's mod configuration.
 *
 * @author winnpixie
 */
public interface ModSyncPacket {
    /**
     * The protocol version identifier for this packet
     *
     * @return the {@code int} representation of this protocol version identifier
     */
    int getVersion();

    /**
     * The range of mod versions this packet supports.
     *
     * @return a {@code String} in the form of "major<sup>1</sup>.minor<sup>1</sup>.patch<sup>1</sup> - major<sup>2</sup>.minor<sup>2</sup>.patch<sup>2</sup>"
     */
    String getModRange();

    /**
     * Decodes data from a {@link CraftInputStream} to create a {@link ModUser}
     *
     * @param input The input stream to read data from.
     * @return the {@link ModUser} value read.
     * @throws IOException if an I/O error occurs in the supplied {@link CraftInputStream}
     */
    ModUser read(CraftInputStream input) throws IOException;

    /**
     * Decodes data from a {@link CraftInputStream} to create a {@link ModUser} with the sender's UUID.
     *
     * @param input    The input stream to read data from.
     * @param senderId The UUID of the sender.
     * @return the {@link ModUser} value read.
     * @throws IOException if an I/O error occurs in the supplied {@link CraftInputStream}
     */
    default ModUser read(CraftInputStream input, UUID senderId) throws IOException {
        return read(input);
    }

    /**
     * Encodes modConfiguration from a {@link ModUser} with a {@link CraftOutputStream}
     *
     * @param user   The {@link ModUser} to send over the network.
     * @param output The output stream to write {@code modConfiguration} to.
     * @throws IOException if an I/O error occurs in the supplied {@link CraftOutputStream}
     */
    void write(ModUser user, CraftOutputStream output) throws IOException;
}
