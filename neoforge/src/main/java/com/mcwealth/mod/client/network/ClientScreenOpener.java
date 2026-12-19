package com.mcwealth.mod.client.network;

import com.mcwealth.mod.client.gui.CompareScreen;
import com.mcwealth.mod.client.gui.ForbesScreen;
import com.mcwealth.mod.client.gui.WealthChartsScreen;
import com.mcwealth.mod.network.ChartData;
import com.mcwealth.mod.network.CompareData;
import com.mcwealth.mod.network.ForbesData;
import net.minecraft.client.Minecraft;

final class ClientScreenOpener {

    private ClientScreenOpener() {
    }

    static void openCharts(ChartData data) {
        Minecraft.getInstance().setScreen(new WealthChartsScreen(data));
    }

    static void openForbes(ForbesData data) {
        Minecraft.getInstance().setScreen(new ForbesScreen(data));
    }

    static void openCompare(CompareData data) {
        Minecraft.getInstance().setScreen(new CompareScreen(data));
    }
}
