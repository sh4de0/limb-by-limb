package fr.limbbylimb.platform.forge;

import fr.limbbylimb.LimbByLimb;
import fr.limbbylimb.network.GrabActionPayload;
import fr.limbbylimb.network.GrabStatePayload;
import fr.limbbylimb.network.LimbStatePayload;
import fr.limbbylimb.network.ModNetwork;
import fr.limbbylimb.network.ModPayload;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.function.Function;

/**
 * The mod's packets on Forge's API (NeoForge 1.20.1): one channel that a client or server without the
 * mod may lack ({@code acceptMissingOr}). Handlers are run on the game thread. A packet's index is its
 * place in {@link #register}: add new ones at the end.
 */
final class ForgeNetwork {

    static final SimpleChannel CHANNEL = NetworkRegistry.ChannelBuilder.named(LimbByLimb.id("main"))
            .networkProtocolVersion(() -> ModNetwork.VERSION)
            .clientAcceptedVersions(NetworkRegistry.acceptMissingOr(ModNetwork.VERSION))
            .serverAcceptedVersions(NetworkRegistry.acceptMissingOr(ModNetwork.VERSION))
            .simpleChannel();

    private static int index;

    private ForgeNetwork() {}

    static void register() {
        toClient(LimbStatePayload.class, LimbStatePayload::read);
        toServer(GrabActionPayload.class, GrabActionPayload::read);
        toClient(GrabStatePayload.class, GrabStatePayload::read);
        ModNetwork.setTransport(new Transport());
    }

    private static <T extends ModPayload> void toServer(Class<T> type, Function<FriendlyByteBuf, T> read) {
        CHANNEL.messageBuilder(type, index++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(ModPayload::write).decoder(read)
                .consumerMainThread((payload, context) -> {
                    ServerPlayer player = context.get().getSender();
                    if (player != null) ModNetwork.handle(player, payload);
                })
                .add();
    }

    private static <T extends ModPayload> void toClient(Class<T> type, Function<FriendlyByteBuf, T> read) {
        CHANNEL.messageBuilder(type, index++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(ModPayload::write).decoder(read)
                .consumerMainThread((payload, context) -> ModNetwork.handle(payload))
                .add();
    }

    private static final class Transport implements ModNetwork.Transport {

        @Override
        public boolean hasMod(ServerPlayer player) {
            return CHANNEL.isRemotePresent(player.connection.connection);
        }

        @Override
        public void send(ServerPlayer player, ModPayload payload) {
            CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), payload);
        }
}
