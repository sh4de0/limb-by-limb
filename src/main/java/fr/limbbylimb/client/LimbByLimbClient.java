package fr.limbbylimb.client;

import fr.limbbylimb.client.blow.Blows;
import fr.limbbylimb.client.corpse.Corpses;
import fr.limbbylimb.client.limb.LimbPresence;
import fr.limbbylimb.client.render.ClientTime;
import fr.limbbylimb.client.gore.Decapitations;
import fr.limbbylimb.client.gore.TearEffects;
import fr.limbbylimb.client.grab.GrabClient;
import fr.limbbylimb.limb.Crawling;
import fr.limbbylimb.limb.Limb;
import fr.limbbylimb.network.BlowSeenPayload;
import fr.limbbylimb.network.GrabStatePayload;
import fr.limbbylimb.network.LimbStatePayload;
import fr.limbbylimb.network.ModNetwork;
import fr.limbbylimb.network.ModPayload;

import java.util.Set;

/**
 * Client-side startup, whatever the loader: receiving the server's packets. Called by the loader's glue
 * only on a physical client, which also registers {@link KeyBindings#ALL} and plugs the loader's events
 * into {@link ClientEvents}.
 */
public final class LimbByLimbClient {

    private LimbByLimbClient() {}

    public static void init() {
        ModNetwork.setClientReceiver(LimbByLimbClient::receive);
        Crawling.setClientPresence(LimbPresence::isPresent);
    }

    /** Every server -> client payload, on the game thread. */
    private static void receive(ModPayload payload) {
        if (payload instanceof LimbStatePayload limbs) {
            // A body dead since the last frame is about to be whole again: gone, or respawned.
            if (!limbs.missing().contains(Limb.HEAD)) Corpses.notice(ClientTime.partialTick());
            Set<Limb> lost = LimbPresence.set(limbs.player(), limbs.missing());
            if (limbs.torn()) {
                GrabClient.onTorn(limbs.player(), lost);
                Decapitations.onTorn(limbs.player(), lost);
                TearEffects.onTorn(limbs.player(), lost);
            }
        } else if (payload instanceof GrabStatePayload grab) {
            GrabClient.onState(grab);
        } else if (payload instanceof BlowSeenPayload blow) {
            Blows.seen(blow.struck());
        }
    }
}
