package com.easyfind;

import net.minecraft.util.math.random.RandomSplitter;
import net.minecraft.util.math.random.Xoroshiro128PlusPlusRandom;

/**
 * Odtwarza generowanie bedrocka z vanilli (1.18+): reguła powierzchni "verticalGradient"
 * z losowością pozycyjną zależną od seeda świata. Dla danej warstwy Y mówi, czy w (x, z) jest bedrock.
 */
final class BedrockGen {
    static final int LAYERS = 12;

    /** 0-3: Overworld y=-63..-60, 4-7: Nether podłoga y=1..4, 8-11: Nether sufit y=123..126. */
    static int layerY(int i) {
        if (i < 4) return -63 + i;
        if (i < 8) return 1 + (i - 4);
        return 123 + (i - 8);
    }

    static String layerName(int i) {
        String dim = i < 4 ? "Overworld" : (i < 8 ? "Nether podłoga" : "Nether sufit");
        return dim + " y=" + layerY(i);
    }

    private final RandomSplitter splitter;
    private final boolean roof;
    private final int y;
    private final double d;

    BedrockGen(long seed, int layer) {
        this.y = layerY(layer);
        this.roof = layer >= 8;
        if (layer < 4) d = 1.0 - (y + 64) / 5.0;
        else if (layer < 8) d = 1.0 - y / 5.0;
        else d = 1.0 - (y - 122) / 5.0;

        RandomSplitter base = new Xoroshiro128PlusPlusRandom(seed).nextSplitter();
        String name = roof ? "minecraft:bedrock_roof" : "minecraft:bedrock_floor";
        this.splitter = base.split(name).nextSplitter();
    }

    boolean isBedrock(int x, int z) {
        float f = splitter.split(x, y, z).nextFloat();
        return roof ? !(f < d) : (f < d);
    }

    /** Czy wzór [z][x] pasuje, gdy jego lewy górny róg (północny zachód) leży w (ox, oz). */
    boolean matches(boolean[][] pattern, int ox, int oz) {
        for (int gz = 0; gz < pattern.length; gz++) {
            boolean[] row = pattern[gz];
            for (int gx = 0; gx < row.length; gx++) {
                if (isBedrock(ox + gx, oz + gz) != row[gx]) return false;
            }
        }
        return true;
    }

    static long parseSeed(String s) {
        s = s.trim();
        try {
            return Long.parseLong(s);
        } catch (NumberFormatException e) {
            return s.hashCode(); // tak jak w vanilli przy seedzie tekstowym
        }
    }
}
