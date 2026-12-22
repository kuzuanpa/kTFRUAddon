/*
 * This class was created by <kuzuanpa>. It is distributed as
 * part of the kTFRUAddon Mod. Get the Source Code in github:
 * https://github.com/kuzuanpa/kTFRUAddon
 *
 * kTFRUAddon is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU Affero General Public License for more details.

 * kTFRUAddon is Open Source and distributed under the
 * AGPLv3 License: https://www.gnu.org/licenses/agpl-3.0.txt
 *
 */

package cn.kuzuanpa.ktfruaddon;

import cn.kuzuanpa.ktfruaddon.api.fluid.fluidPreInit;
import cn.kuzuanpa.ktfruaddon.api.tile.structure.snapshot.StructureScheduler;
import cn.kuzuanpa.ktfruaddon.command.CommandDysonAccess;
import cn.kuzuanpa.ktfruaddon.space.dyson.DysonMonitorNetwork;
import cn.kuzuanpa.ktfruaddon.space.dyson.DysonProjects;
import cn.kuzuanpa.ktfruaddon.api.i18n.i18nPostInit;
import cn.kuzuanpa.ktfruaddon.api.item.ItemTickRegistry;
import cn.kuzuanpa.ktfruaddon.api.material.materialPreInit;
import cn.kuzuanpa.ktfruaddon.api.network.*;
import cn.kuzuanpa.ktfruaddon.api.research.ResearchTree;
import cn.kuzuanpa.ktfruaddon.api.tile.computerCluster.ComputerCluster;
import cn.kuzuanpa.ktfruaddon.compat.draconic.DraconicIntegration;
import cn.kuzuanpa.ktfruaddon.compat.waila.CompatWaila;
import cn.kuzuanpa.ktfruaddon.item.ItemPostInit;
import cn.kuzuanpa.ktfruaddon.item.itemPreInit;
import cn.kuzuanpa.ktfruaddon.loot.lootPostInit;
import cn.kuzuanpa.ktfruaddon.recipe.recipeInit;
import cn.kuzuanpa.ktfruaddon.research.ResearchTrees;
import cn.kuzuanpa.ktfruaddon.tile.tileEntityInit0;
import cn.kuzuanpa.ktfruaddon.tile.tileEntityPreInit;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.Loader;
import cpw.mods.fml.common.event.*;
import cpw.mods.fml.common.eventhandler.EventPriority;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.PlayerEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import gregapi.api.Abstract_Proxy;
import gregapi.network.NetworkHandler;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.config.Configuration;

import static cn.kuzuanpa.ktfruaddon.ktfruaddon.*;

public class commonProxy extends Abstract_Proxy {
    public commonProxy() {
    }
    public void registerRenderers() {
    }
    public void preInit(FMLPreInitializationEvent aEvent) {
        MinecraftForge.EVENT_BUS.register(this);
        FMLCommonHandler.instance().bus().register(this);
        FMLCommonHandler.instance().registerCrashCallable(new EnvironmentHelper.TFRUValidator.TFRUValidatorCallable());
        EnvironmentHelper.update(aEvent);

        kNetworkHandler = new NetworkHandler(MOD_ID, "kAdd", new PacketFxBlockOutline(), new PacketContainerButtonPressed(), new PacketUUIDAssignedData()
                , new PacketSyncDataByteArrayLong( 0), new PacketSyncDataByteArrayLong( 1), new PacketSyncDataByteArrayLong( 2), new PacketSyncDataByteArrayLong( 3), new PacketSyncDataByteArrayLong( 4), new PacketSyncDataByteArrayLong( 5), new PacketSyncDataByteArrayLong( 6), new PacketSyncDataByteArrayLong( 7)
                , new PacketSyncDataByteArrayLongAndIDs( 0), new PacketSyncDataByteArrayLongAndIDs( 1), new PacketSyncDataByteArrayLongAndIDs( 2), new PacketSyncDataByteArrayLongAndIDs( 3), new PacketSyncDataByteArrayLongAndIDs( 4), new PacketSyncDataByteArrayLongAndIDs( 5), new PacketSyncDataByteArrayLongAndIDs( 6), new PacketSyncDataByteArrayLongAndIDs( 7)
        );
        kNetworkHandler2 = new NetworkHandler(MOD_ID, "kAd2", new PacketFxBlockOutline(), new PacketContainerButtonPressed(), new PacketUUIDAssignedData()
                , new PacketSyncDataByteArrayLong( 0), new PacketSyncDataByteArrayLong( 1), new PacketSyncDataByteArrayLong( 2), new PacketSyncDataByteArrayLong( 3), new PacketSyncDataByteArrayLong( 4), new PacketSyncDataByteArrayLong( 5), new PacketSyncDataByteArrayLong( 6), new PacketSyncDataByteArrayLong( 7)
                , new PacketSyncDataByteArrayLongAndIDs( 0), new PacketSyncDataByteArrayLongAndIDs( 1), new PacketSyncDataByteArrayLongAndIDs( 2), new PacketSyncDataByteArrayLongAndIDs( 3), new PacketSyncDataByteArrayLongAndIDs( 4), new PacketSyncDataByteArrayLongAndIDs( 5), new PacketSyncDataByteArrayLongAndIDs( 6), new PacketSyncDataByteArrayLongAndIDs( 7)
        );

        StructureScheduler.init();
        ItemTickRegistry.init();
        PacketManagedStructureReplace.init();
        Configuration config = new Configuration(aEvent.getSuggestedConfigurationFile());
        config.load();
        DraconicIntegration.configure(config, aEvent.getModConfigurationDirectory().getParentFile());
        if (Loader.isModLoaded("advancedRocketry") && EnvironmentHelper.isModTFRU("advancedRocketry")) {
            DysonProjects.configure(config);
            DysonProjects.registerConstruction();
            DysonMonitorNetwork.init(this::receiveDysonSnapshot);
        }
        if (config.hasChanged()) config.save();

      //  new prefixPreInit(aEvent);
        materialPreInit.init(aEvent);
        tileEntityPreInit.init(aEvent);
        itemPreInit.init(aEvent);
        fluidPreInit.init(aEvent);

        PacketUUIDAssignedData.typeMap.put((byte) 0, ResearchTree::receiveUUIDAssignedData);
        PacketUUIDAssignedData.typeMap.put((byte) 1, ComputerCluster::receiveUUIDAssignedData);
    }



    public void init(FMLInitializationEvent aEvent) {
        if (DraconicIntegration.enabled()) DraconicIntegration.init();
        tileEntityInit0.init(aEvent);
        if (Loader.isModLoaded("Waila")) CompatWaila.register();
        ResearchTrees.init();
        PROXY.registerRenderers();
    }

    public void postInit(FMLPostInitializationEvent aEvent) {
        i18nPostInit.init(aEvent);
        recipeInit.init(aEvent);
        lootPostInit.init(aEvent);
        ItemPostInit.init(aEvent);
    }

    protected void receiveDysonSnapshot(DysonMonitorNetwork.Snapshot snapshot) {}

    public void serverStarting(FMLServerStartingEvent aEvent) {
        if (DysonMonitorNetwork.isAvailable()) aEvent.registerServerCommand(new CommandDysonAccess());
    }

    public void serverStarted(FMLServerStartedEvent aEvent) {
        if (DysonMonitorNetwork.isAvailable()) {
            DysonProjects projects = DysonProjects.get();
            if (projects != null) projects.restoreStellarDimensions();
        }
    }

    public void serverStopping(FMLServerStoppingEvent aEvent) {
    }

    public void serverStopped(FMLServerStoppedEvent aEvent) {
        //Cluster state is static, without this a second world in the same session would see stale clusters.
        ComputerCluster.clearServerData();
        PacketManagedStructureReplace.clearPendingRequests();
        if (DysonMonitorNetwork.isAvailable()) DysonProjects.unregisterStellarDimensions();
        DysonMonitorNetwork.clear();
        ResearchTree.allTreeUUIDsServer.clear();
    }
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent e){
        sendMessage(e);
    }

    /** Apply queued GUI requests on the logical server thread. */
    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent event){
        if (event.phase == TickEvent.Phase.END) {
            ComputerCluster.processPendingRequests();
            PacketManagedStructureReplace.processPendingRequests();
            if (DysonMonitorNetwork.isAvailable()) {
                DysonProjects projects = DysonProjects.get();
                if (projects != null) projects.tick();
                DysonMonitorNetwork.processRequests();
            }
        }
    }

    public void sendMessage(PlayerEvent.PlayerLoggedInEvent e){
    }
}
