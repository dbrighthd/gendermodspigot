package dbrighthd.wildfiregendermodplugin.wildfire;

/**
 * Utility class for interoperability with Wildfire's Female Gender Mod.
 *
 * @author winnpixie
 */
public final class ModConstants {
    /**
     * The payload namespace for Wildfire's Female Gender Mod.
     */
    public static final String MOD_ID = "female_gender_mod";

    /**
     * Namespace used by mod versions before the 5.0.0-Beta.5 protocol.
     */
    public static final String LEGACY_MOD_ID = "wildfire_gender";

    /**
     * Payload channel used by mod users to send their bodily configuration to the server.
     */
    public static final String SEND_GENDER_INFO = LEGACY_MOD_ID + ":send_gender_info";

    /**
     * Functions similarly to {@link ModConstants#SEND_GENDER_INFO}, but used by Forge users.
     */
    public static final String FORGE = LEGACY_MOD_ID + ":main_channel";

    /**
     * Payload channel used the server to send mod users others' bodily configurations.
     */
    public static final String SYNC = LEGACY_MOD_ID + ":sync";

    /**
     * V6 sync payload sent by a Fabric client during the game phase.
     */
    public static final String SERVERBOUND_SYNC = MOD_ID + ":serverbound/sync";

    /**
     * V6 sync payload sent to a Fabric client during the game phase.
     */
    public static final String CLIENTBOUND_SYNC = MOD_ID + ":clientbound/sync";

    /**
     * Sync protocol hello sent from a Fabric client.
     */
    public static final String SERVERBOUND_HELLO = MOD_ID + ":serverbound/hello";

    /**
     * Sync protocol hello response sent to a Fabric client.
     */
    public static final String CLIENTBOUND_HELLO = MOD_ID + ":clientbound/hello";

    /**
     * Hello channels used by the V5 protocol.
     */
    public static final String LEGACY_SERVERBOUND_HELLO = LEGACY_MOD_ID + ":serverbound/hello";
    public static final String LEGACY_CLIENTBOUND_HELLO = LEGACY_MOD_ID + ":clientbound/hello";

    private ModConstants() {
    }
}
