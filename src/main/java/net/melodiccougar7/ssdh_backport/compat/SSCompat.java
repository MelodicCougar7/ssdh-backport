package net.melodiccougar7.ssdh_backport.compat;

import com.seibel.distanthorizons.api.interfaces.world.IDhApiLevelWrapper;
import net.melodiccougar7.ssdh_backport.SSDHBPMain;
//import net.melodiccougar7.ssdh_backport.SSDHClient;
import net.melodiccougar7.ssdh_backport.texture.SeasonMetaTexture;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import sereneseasons.api.season.ISeasonState;
import sereneseasons.api.season.Season;
import sereneseasons.api.season.SeasonHelper;

/**
 * Detects Serene Seasons sub-season transitions on the client.
 *
 * Detection uses enum reference comparison (current != lastKnownSubSeason).
 * SubSeason instances are singletons so this is an identity comparison —
 * effectively free. No string allocations, no .equals() overhead.
 *
 * lastKnownSubSeason is reset to null when the player leaves the world,
 * so re-entry (rejoin or dimension return) always triggers a fresh cache
 * clear on the first tick back. The DhApiLevelLoadEvent in DHCompat handles
 * the DH-side trigger for those cases; SSCompat handles the ongoing
 * per-season-transition trigger during active play.
 */
@Mod.EventBusSubscriber(modid = SSDHBPMain.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public class SSCompat {

    private static Season.SubSeason lastKnownSubSeason = null;

    @SubscribeEvent
    public static void onEndTick(TickEvent.ClientTickEvent event) {
        if (event.phase == TickEvent.Phase.END) {
            if (Minecraft.getInstance().level == null) {
                // Reset on world exit so re-entry fires a fresh clear
                lastKnownSubSeason = null;
                SeasonMetaTexture.INSTANCE.clear();
                return;
            }

            ISeasonState seasonState;
            try {
                seasonState = SeasonHelper.getSeasonState(Minecraft.getInstance().level);
            } catch (Exception e) {
                return;
            }
            if (seasonState == null) return;

            Season.SubSeason current = seasonState.getSubSeason();
            if (current == null) {
                SeasonMetaTexture.INSTANCE.clear();
                return;
            }

            SeasonMetaTexture.INSTANCE.update(current);

            if (lastKnownSubSeason == null) {
                // First tick after joining or re-entering the overworld.
                // DHCompat's level load event handles the cache clear for this case,
                // so we just record the current season without firing again.
                lastKnownSubSeason = current;
                return;
            }

            // Enum reference comparison — no allocation, no string cost
            if (current != lastKnownSubSeason) {
                Season.SubSeason previous = lastKnownSubSeason;
                lastKnownSubSeason = current;
                onSeasonChanged(current, previous);
            }
        }
    }

    private static void onSeasonChanged(Season.SubSeason current, Season.SubSeason previous) {
        IDhApiLevelWrapper level = DHCompat.getOverworldLevel();
        if (level == null) {
//            SSDHClient.LOGGER.warn("[SSDH] Season changed ({} → {}) but DH overworld level not available — skipping refresh.",
//                    previous.name().toLowerCase(), current.name().toLowerCase());
            return;
        }

//        SSDHClient.LOGGER.info("[SSDH] Season changed: {} → {}. Refreshing DH LOD colors.",
//                previous.name().toLowerCase(), current.name().toLowerCase());

        DHCompat.scheduleSeasonChangeRefresh(level);
    }

    /** Returns the last sub-season seen by SSCompat, or null if not in a world. */
    public static Season.SubSeason getLastKnownSubSeason() {
        return lastKnownSubSeason;
    }
}