package dbrighthd.wildfiregendermodplugin.networking.wildfire;

import dbrighthd.wildfiregendermodplugin.networking.minecraft.CraftInputStream;
import dbrighthd.wildfiregendermodplugin.networking.minecraft.CraftOutputStream;
import dbrighthd.wildfiregendermodplugin.wildfire.ModUser;
import dbrighthd.wildfiregendermodplugin.wildfire.setup.*;

import java.io.IOException;
import java.util.EnumMap;
import java.util.Map;
import java.util.UUID;

public class ModSyncPacketV6 implements ModSyncPacket {
    private static final float DEFAULT_BUOYANCY = 0.333f;
    private static final float DEFAULT_FLOPPINESS = 0.75f;

    @Override
    public int getVersion() {
        return 6;
    }

    @Override
    public String getModRange() {
        return "5.0.0-Beta.5+";
    }

    @Override
    public ModUser read(CraftInputStream input) throws IOException {
        UUID userId = input.readUUID();
        return readConfiguration(input, userId);
    }

    @Override
    public ModUser read(CraftInputStream input, UUID senderId) throws IOException {
        return readConfiguration(input, senderId);
    }

    @Override
    public void write(ModUser user, CraftOutputStream output) throws IOException {
        output.writeUUID(user.userId());
        writeConfiguration(user, output);
    }

    private ModUser readConfiguration(CraftInputStream input, UUID userId) throws IOException {
        if (!input.readBoolean()) {
            return defaultMale(userId);
        }

        GeneralOptions.Builder general = new GeneralOptions.Builder();
        PhysicsOptions.Builder physics = new PhysicsOptions.Builder();
        BreastOptions.Builder breasts = new BreastOptions.Builder();

        general.setGenderIdentity(input.readEnum(GenderIdentities.class));
        breasts.setXOffset(input.readFloat());
        breasts.setYOffset(input.readFloat());
        breasts.setZOffset(input.readFloat());
        breasts.setBustSize(input.readFloat());
        breasts.setCleavage(input.readFloat());

        boolean physicsEnabled = input.readBoolean();
        physics.setBreastPhysics(physicsEnabled);
        if (physicsEnabled) {
            breasts.setUniBoob(input.readBoolean());
            physics.setBuoyancy(input.readFloat());
            physics.setFloppiness(input.readFloat());
        } else {
            breasts.setUniBoob(true);
            physics.setBuoyancy(DEFAULT_BUOYANCY);
            physics.setFloppiness(DEFAULT_FLOPPINESS);
        }

        UVLayouts layouts = readUVLayouts(input);
        general.setHurtSounds(input.readBoolean());
        general.setVoicePitch(input.readFloat());
        boolean showInArmor = input.readBoolean();
        general.setShowInArmor(showInArmor);
        physics.setArmorPhysics(showInArmor);

        return new ModUser(userId, new ModConfiguration(
                general.create(),
                physics.create(),
                breasts.create(),
                layouts));
    }

    private void writeConfiguration(ModUser user, CraftOutputStream output) throws IOException {
        ModConfiguration configuration = user.configuration();
        GeneralOptions general = configuration.generalOptions();
        PhysicsOptions physics = configuration.physicsOptions();
        BreastOptions breasts = configuration.breastOptions();

        if (general.genderIdentity() == GenderIdentities.MALE) {
            output.writeBoolean(false);
            return;
        }

        output.writeBoolean(true);
        output.writeEnum(general.genderIdentity());
        output.writeFloat(breasts.xOffset());
        output.writeFloat(breasts.yOffset());
        output.writeFloat(breasts.zOffset());
        output.writeFloat(breasts.bustSize());
        output.writeFloat(breasts.cleavage());
        output.writeBoolean(physics.breastPhysics());
        if (physics.breastPhysics()) {
            output.writeBoolean(breasts.uniBoob());
            output.writeFloat(physics.buoyancy());
            output.writeFloat(physics.floppiness());
        }

        writeUVLayouts(configuration.uvLayouts(), output);
        output.writeBoolean(general.hurtSounds());
        output.writeFloat(general.voicePitch());
        output.writeBoolean(general.showInArmor());
    }

    private UVLayouts readUVLayouts(CraftInputStream input) throws IOException {
        return new UVLayouts(readLayer(input), readLayer(input));
    }

    private UVLayouts.Layer readLayer(CraftInputStream input) throws IOException {
        return new UVLayouts.Layer(readUVLayout(input), readUVLayout(input));
    }

    private UVLayout readUVLayout(CraftInputStream input) throws IOException {
        int count = input.readVarInt();
        if (count < 0 || count > UVDirection.values().length) {
            throw new IOException("Invalid UV quad count: " + count);
        }

        Map<UVDirection, UVQuad> quads = new EnumMap<>(UVDirection.class);
        for (int i = 0; i < count; i++) {
            int directionId = input.readVarInt();
            if (directionId < 0 || directionId >= UVDirection.values().length) {
                throw new IOException("Invalid UV direction: " + directionId);
            }
            UVDirection direction = UVDirection.values()[directionId];
            UVQuad quad = new UVQuad(
                    input.readVarInt(),
                    input.readVarInt(),
                    input.readVarInt(),
                    input.readVarInt());
            if (quads.put(direction, quad) != null) {
                throw new IOException("Duplicate UV direction: " + direction);
            }
        }
        return new UVLayout(quads);
    }

    private void writeUVLayouts(UVLayouts layouts, CraftOutputStream output) throws IOException {
        if (layouts == null) {
            writeLayer(null, output);
            writeLayer(null, output);
            return;
        }
        writeLayer(layouts.skin(), output);
        writeLayer(layouts.overlay(), output);
    }

    private void writeLayer(UVLayouts.Layer layer, CraftOutputStream output) throws IOException {
        if (layer == null) {
            writeUVLayout(null, output);
            writeUVLayout(null, output);
            return;
        }
        writeUVLayout(layer.left(), output);
        writeUVLayout(layer.right(), output);
    }

    private void writeUVLayout(UVLayout layout, CraftOutputStream output) throws IOException {
        if (layout == null || layout.getQuads() == null) {
            output.writeVarInt(0);
            return;
        }
        Map<UVDirection, UVQuad> quads = layout.getQuads();
        output.writeVarInt(quads.size());
        for (Map.Entry<UVDirection, UVQuad> entry : quads.entrySet()) {
            output.writeVarInt(entry.getKey().ordinal());
            UVQuad quad = entry.getValue();
            output.writeVarInt(quad.x1());
            output.writeVarInt(quad.y1());
            output.writeVarInt(quad.x2());
            output.writeVarInt(quad.y2());
        }
    }

    private ModUser defaultMale(UUID userId) {
        GeneralOptions general = new GeneralOptions(GenderIdentities.MALE, true, 1.0f, true);
        PhysicsOptions physics = new PhysicsOptions(true, true, DEFAULT_BUOYANCY, DEFAULT_FLOPPINESS);
        BreastOptions breasts = new BreastOptions(0.6f, 0.0f, 0.0f, 0.0f, true, 0.0f);
        UVLayouts.Layer emptyLayer = new UVLayouts.Layer(emptyUVLayout(), emptyUVLayout());
        return new ModUser(userId, new ModConfiguration(
                general,
                physics,
                breasts,
                new UVLayouts(emptyLayer, emptyLayer)));
    }

    private UVLayout emptyUVLayout() {
        return new UVLayout(new EnumMap<>(UVDirection.class));
    }
}
