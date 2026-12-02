package com.easyfind;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.minecraft.client.MinecraftClient;

public class EasyFindClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        // Odpalane przy każdym wejściu na świat/serwer, więc zmieniona nazwa komendy
        // zaczyna działać po ponownym wejściu (albo po restarcie gry).
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) ->
            dispatcher.register(
                ClientCommandManager.literal(EasyFindConfig.get().command)
                    .executes(ctx -> {
                        MinecraftClient mc = MinecraftClient.getInstance();
                        // send() = następny tick, inaczej czat zamknie nasze GUI
                        mc.send(() -> mc.setScreen(new EasyFindScreen()));
                        return 1;
                    })
            )
        );
    }
}
