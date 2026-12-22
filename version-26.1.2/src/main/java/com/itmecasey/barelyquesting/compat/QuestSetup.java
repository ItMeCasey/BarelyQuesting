package com.itmecasey.barelyquesting.compat;

import com.itmecasey.barelycore.api.compat.BarelyCoreMods;
import com.itmecasey.barelycore.api.config.BarelyCoreConfigs;
import com.itmecasey.barelycore.api.config.ConfigEntry;
import com.itmecasey.barelycore.api.event.BarelyCoreEvents;
import com.itmecasey.barelycore.api.network.BarelyCorePayloads;
import com.itmecasey.barelycore.api.registration.BarelyCoreRegistrations;
import com.itmecasey.barelycore.api.registration.BarelyCoreTabs;
import com.itmecasey.barelycore.api.storage.BarelyCoreStorages;
import com.itmecasey.barelyquesting.core.config.ConfigKeys;
import com.itmecasey.barelyquesting.core.config.ConfigMigration;
import com.itmecasey.barelyquesting.core.config.Settings;
import com.itmecasey.barelyquesting.core.script.Bridges;
import com.itmecasey.barelyquesting.ui.ClientState;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;

/** Everything the mod registers on both sides, through Barely Core, so each loader's entry class only calls {@link #init}. */
public final class QuestSetup {
    private static final String MOD = "barelyquesting";
    private static final int LIMIT = 1 << 20;

    /** The mod's messages: byte arrays in its own wire format (see core.net.Wire), one type for each direction. */
    private record ToServer(byte[] data) implements CustomPacketPayload {
        static final Type<ToServer> TYPE = new Type<>(Mc.id("barelyquesting", "to_server"));
        static final StreamCodec<RegistryFriendlyByteBuf, ToServer> CODEC = ByteBufCodecs.byteArray(LIMIT).map(ToServer::new, ToServer::data).cast();

        @Override
        public Type<ToServer> type() {
            return TYPE;
        }
    }

    private record ToClient(byte[] data) implements CustomPacketPayload {
        static final Type<ToClient> TYPE = new Type<>(Mc.id("barelyquesting", "to_client"));
        static final StreamCodec<RegistryFriendlyByteBuf, ToClient> CODEC = ByteBufCodecs.byteArray(LIMIT).map(ToClient::new, ToClient::data).cast();

        @Override
        public Type<ToClient> type() {
            return TYPE;
        }
    }

    private static Supplier<BlockEntityType<DeliveryBoxBlockEntity>> boxType;

    static BlockEntityType<DeliveryBoxBlockEntity> deliveryBox() {
        return boxType.get();
    }

    private QuestSetup() {
    }

    /** @param commonFile the name the server settings' file has always had on this loader */
    public static void init(String commonFile) {
        Mc.configDir = BarelyCoreMods.gameDir().resolve("config");
        Supplier<Item> book = BarelyCoreRegistrations.register(MOD, Registries.ITEM, "quest_book", id -> new QuestBookItem(new Item.Properties().setId(ResourceKey.create(Registries.ITEM, id)).stacksTo(1)));
        Supplier<Block> box = BarelyCoreRegistrations.register(MOD, Registries.BLOCK, "delivery_box", id -> new DeliveryBoxBlock(
                BlockBehaviour.Properties.of().setId(ResourceKey.create(Registries.BLOCK, id)).strength(2.5F).sound(SoundType.WOOD)));
        BarelyCoreRegistrations.register(MOD, Registries.ITEM, "delivery_box", id -> new BlockItem(box.get(), new Item.Properties().setId(ResourceKey.create(Registries.ITEM, id)).useBlockDescriptionPrefix()));
        boxType = BarelyCoreRegistrations.register(MOD, Registries.BLOCK_ENTITY_TYPE, "delivery_box",
                id -> BarelyCoreRegistrations.blockEntityType(DeliveryBoxBlockEntity::new, box.get()));
        BarelyCoreTabs.register(MOD, "main", Component.translatable("itemGroup.barelyquesting"), book, output -> {
            output.accept(book.get());
            output.accept(box.get());
        });
        BarelyCoreStorages.exposeItems(boxType, (entity, side) -> entity.items());
        BarelyCoreStorages.exposeFluidStorage(boxType, (entity, side) -> entity.fluidIntake);
        BarelyCoreStorages.exposeEnergyStorage(boxType, (entity, side) -> entity.energyIntake);
        ConfigMigration.run(Mc.configDir, commonFile);
        config(ConfigKeys.Side.COMMON, BarelyCoreConfigs.Side.LOCAL, commonFile);
        config(ConfigKeys.Side.CLIENT, BarelyCoreConfigs.Side.CLIENT, "barelyquesting-client.toml");
        Settings.writer(QuestSetup::write);
        Bridges.install(BarelyCoreMods.gameDir());

        BarelyCorePayloads.playToServer(ToServer.TYPE, ToServer.CODEC, (message, player) -> ServerHooks.message(player, message.data()));
        BarelyCorePayloads.playToClient(ToClient.TYPE, ToClient.CODEC, (message, player) -> ClientState.get().handle(message.data()));
        Mc.toPlayer = (player, data) -> BarelyCorePayloads.sendToPlayer(player, new ToClient(data));

        BarelyCoreEvents.commands((dispatcher, context) -> QuestCommands.register(dispatcher));
        BarelyCoreEvents.serverStarted(server -> {
            ServerHooks.started(server);
            DevHooks.serverStarted(server);
        });
        BarelyCoreEvents.serverStopping(server -> ServerHooks.stopping());
        BarelyCoreEvents.serverTick(ServerHooks::tick);
        BarelyCoreEvents.playerJoin(ServerHooks::join);
        BarelyCoreEvents.livingDeath((victim, source) -> {
            if (source.getEntity() instanceof ServerPlayer player) {
                ServerHooks.kill(player, victim);
            }
        });
        BarelyCoreEvents.itemCrafted(ServerHooks::crafted);
        BarelyCoreEvents.itemPickedUp(ServerHooks::pickedUp);
        BarelyCoreEvents.advancementEarned((player, id) -> ServerHooks.advancement(player, id.toString()));
    }

    /** Sends a message to the server; the client's setup installs it. */
    static void sendToServer(byte[] data) {
        BarelyCorePayloads.sendToServer(new ToServer(data));
    }

    /** One file with every setting of a side. Loaded and reloaded values are pushed into {@link Settings}. */
    @SuppressWarnings("unchecked")
    private static void config(ConfigKeys.Side keys, BarelyCoreConfigs.Side side, String file) {
        BarelyCoreConfigs.Builder builder = BarelyCoreConfigs.builder(MOD, side, file);
        Map<String, Supplier<?>> values = new LinkedHashMap<>();
        for (ConfigKeys.Key key : ConfigKeys.keys(keys)) {
            builder.comment(key.comment());
            switch (key.type()) {
                case BOOL -> values.put(key.name(), builder.define(key.name(), ((Boolean) key.def()).booleanValue()));
                case STRING -> values.put(key.name(), builder.define(key.name(), (String) key.def()));
                case CHOICE -> values.put(key.name(), builder.define(key.name(), (String) key.def(), key.choices()::contains));
                case LIST -> values.put(key.name(), builder.define(key.name(), (List<String>) key.def()));
            }
        }
        builder.onChange(() -> {
            Map<String, Object> loaded = new HashMap<>();
            values.forEach((name, value) -> loaded.put(name, value.get()));
            Settings.load(loaded);
        });
        builder.register();
    }

    /** Puts values the mod changed itself into the files. */
    private static void write(Map<String, Object> changes) {
        for (ConfigEntry entry : BarelyCoreConfigs.entries(MOD)) {
            Object value = changes.get(entry.name());
            if (value != null && entry.editable() && entry.accepts(value) && !value.equals(entry.value())) {
                entry.set(value instanceof List<?> list ? new ArrayList<>(list) : value);
            }
        }
    }
}
