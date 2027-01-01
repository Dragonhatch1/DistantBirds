package com.xyrth.distantbirds.dh;

import static net.minecraftforge.common.BiomeDictionary.Type.*;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import net.minecraft.world.biome.BiomeGenBase;
import net.minecraftforge.common.BiomeDictionary;
import net.minecraftforge.common.BiomeDictionary.Type;

import com.xyrth.distantbirds.Config;
import com.xyrth.distantbirds.client.BirdModel;
import com.xyrth.distantbirds.flight.Habitat;
import com.xyrth.distantbirds.flight.HeightMap;

/**
 * Which birds live in each biome. It goes by Forge's biome tags, so that biomes from other mods work too. Sets of birds
 * are bit masks, to store one for each cell of a {@link HeightMap}.
 */
class BirdBiomes {

    private static final int SNOW_GOOSE = bit(BirdModel.SNOW_GOOSE);
    private static final int GOOSE = bit(BirdModel.GOOSE);
    private static final int GOLDEN_EAGLE = bit(BirdModel.GOLDEN_EAGLE);
    private static final int BALD_EAGLE = bit(BirdModel.BALD_EAGLE);
    private static final int RED_TAILED_HAWK = bit(BirdModel.RED_TAILED_HAWK);
    private static final int GULL = bit(BirdModel.GULL);
    private static final int STARLING = bit(BirdModel.STARLING);
    private static final int CROW = bit(BirdModel.CROW);
    private static final int RAVEN = bit(BirdModel.RAVEN);
    private static final int HERON = bit(BirdModel.HERON);

    /** Never changes after the constructor, so other threads can read it. */
    private final Map<BiomeGenBase, Integer> birds = new IdentityHashMap<>();

    /** Use this on the client thread: Forge may still have to guess the tags of some biomes, and stores its guesses. */
    BirdBiomes() {
        for (BiomeGenBase biome : BiomeGenBase.getBiomeGenArray()) {
            if (biome != null) {
                birds.put(biome, birdsIn(biome.biomeName, Arrays.asList(BiomeDictionary.getTypesForBiome(biome))));
            }
        }
    }

    static int bit(BirdModel model) {
        return 1 << Arrays.asList(BirdModel.ALL)
            .indexOf(model);
    }

    /** Birds that could follow this kind of terrain, and are switched on. */
    static int birdsOf(Habitat habitat) {
        int birds = 0;
        for (BirdModel model : BirdModel.ALL) {
            if (habitatOf(model) == habitat && Config.isEnabled(model)) {
                birds |= bit(model);
            }
        }
        return birds;
    }

    static Habitat habitatOf(BirdModel model) {
        if (model.kind == BirdModel.Kind.GULL) {
            return Habitat.SEA;
        }
        if (model.kind == BirdModel.Kind.STARLING) {
            return Habitat.FIELD;
        }
        if (model.kind == BirdModel.Kind.RAPTOR) {
            return Habitat.PEAK;
        }
        if (model.kind == BirdModel.Kind.CROW) {
            return Habitat.WOODS;
        }
        if (model.kind == BirdModel.Kind.RAVEN) {
            return Habitat.RIDGE;
        }
        if (model.kind == BirdModel.Kind.HERON) {
            return Habitat.WETLAND;
        }
        return model == BirdModel.SNOW_GOOSE ? Habitat.VALLEY : Habitat.SKYLINE;
    }

    /**
     * Birds that live in a biome.
     *
     * @param biome any object. All birds live in something that isn't a known biome, because no birds at all would be
     *              worse than birds in an odd place.
     */
    int birdsIn(Object biome) {
        Integer found = birds.get(biome);
        return found == null ? HeightMap.ANY_BIRD : found;
    }

    /** Names of the birds that live in a biome, for chat. */
    String describe(BiomeGenBase biome) {
        int mask = birdsIn(biome);
        List<String> names = new ArrayList<>();
        for (BirdModel model : BirdModel.ALL) {
            if ((mask & bit(model)) != 0) {
                names.add(Config.isEnabled(model) ? model.name : model.name + " (switched off)");
            }
        }
        return biome.biomeName + ": " + (names.isEmpty() ? "no birds" : String.join(", ", names));
    }

    static int birdsIn(String name, List<Type> tags) {
        Set<Type> types = EnumSet.noneOf(Type.class);
        types.addAll(tags);
        // Forge stores its general WATER tag as both of these. Marshes and lakes have it, and they aren't the open
        // ocean.
        if (types.contains(RIVER)) {
            types.remove(OCEAN);
        }
        // Biomes O' Plenty biomes with tags that are missing or misleading.
        if ("Land of Lakes".equals(name)) {
            types.addAll(Arrays.asList(RIVER, CONIFEROUS, FOREST));
        } else if ("Kelp Forest".equals(name) || "Coral Reef".equals(name)) {
            types.add(OCEAN);
        } else if ("Crag".equals(name)) {
            types.remove(SPOOKY);
        }

        boolean barren = types.contains(SPOOKY) && hasAny(types, DEAD, MAGICAL);
        if (barren || hasAny(types, NETHER, END, MUSHROOM)) {
            return 0;
        }

        boolean snowy = types.contains(SNOWY);
        int birds = 0;
        // White birds can't be seen against snow or ice.
        if (hasAny(types, OCEAN, BEACH) && !snowy) {
            birds |= GULL;
        }
        if (hasAny(types, OCEAN, JUNGLE)) {
            return birds;
        }

        boolean hot = types.contains(HOT);
        boolean cold = types.contains(COLD);
        boolean dry = types.contains(DRY);
        boolean sandy = types.contains(SANDY);
        boolean forest = types.contains(FOREST);

        if ((hasAny(types, PLAINS, SWAMP, RIVER) || cold && types.contains(WASTELAND))
            && !(hot || snowy || dry && sandy || hasAny(types, DENSE, MOUNTAIN))) {
            birds |= SNOW_GOOSE;
        }
        if ((forest || cold || hasAny(types, PLAINS, SWAMP, RIVER, HILLS)) && !hot && !sandy) {
            birds |= GOOSE;
        }
        if ((cold || dry || hasAny(types, MOUNTAIN, HILLS)) && !types.contains(SWAMP)) {
            birds |= GOLDEN_EAGLE;
        }
        if ((hasAny(types, CONIFEROUS, RIVER) || forest && (cold || types.contains(WET))) && !hot && !dry) {
            birds |= BALD_EAGLE;
        }
        if ((forest || sandy || hasAny(types, PLAINS, SAVANNA, MESA)) && !snowy) {
            birds |= RED_TAILED_HAWK;
        }
        if (hasAny(types, PLAINS, SWAMP, RIVER) && !(hot || snowy || sandy || hasAny(types, DENSE, MOUNTAIN))) {
            birds |= STARLING;
        }
        if ((forest || hasAny(types, PLAINS, SWAMP, RIVER, HILLS)) && !hot && !sandy) {
            birds |= CROW;
        }
        if ((cold || hasAny(types, MOUNTAIN, HILLS, CONIFEROUS)) && !(hot || sandy || types.contains(SWAMP))) {
            birds |= RAVEN;
        }
        // Herons need open water to fish in.
        if (hasAny(types, SWAMP, RIVER) && !(hot || snowy || sandy || types.contains(MOUNTAIN))) {
            birds |= HERON;
        }
        return birds;
    }

    private static boolean hasAny(Set<Type> types, Type... wanted) {
        for (Type type : wanted) {
            if (types.contains(type)) {
                return true;
            }
        }
        return false;
    }
}
