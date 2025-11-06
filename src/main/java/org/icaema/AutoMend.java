package org.icaema;
import org.rusherhack.client.api.RusherHackAPI;
import org.rusherhack.client.api.plugin.Plugin;

public class AutoMend extends Plugin {

    @Override
    public void onLoad() {

        //logger
        this.getLogger().info("Icaema's AutoMend Loaded!");

        //creating and registering a new module
        final AutoMendModule autoMendModule = new AutoMendModule();

        RusherHackAPI.getModuleManager().registerFeature(autoMendModule);

    }

    @Override
    public void onUnload() {
        this.getLogger().info("Icaema's AutoMend unloaded!");
    }
}