package com.ashencrusade.desktop;

import com.ashencrusade.core.BiomeMapGenerator;

/** Compatibility adapter: both clients use the same shared biome layout generator. */
final class DesktopBiomeMapGenerator {
    private DesktopBiomeMapGenerator() { }

    static void generate(byte[] map, int width, int height, int biome) {
        BiomeMapGenerator.generate(map, width, height, biome);
    }
}
