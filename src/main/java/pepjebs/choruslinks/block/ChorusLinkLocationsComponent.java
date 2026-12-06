package pepjebs.choruslinks.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.ladysnake.cca.api.v3.component.ComponentV3;
import org.ladysnake.cca.api.v8.level.LevelComponentFactoryRegistry;
import org.ladysnake.cca.api.v8.level.LevelComponentInitializer;
import pepjebs.choruslinks.ChorusLinksMod;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Every Chorus Link in the world (all dimensions, as GlobalPos), stored on the overworld only.
 * Server-side data: never synced to clients.
 */
public class ChorusLinkLocationsComponent implements ComponentV3, LevelComponentInitializer {

    private final Set<GlobalPos> chorusLinkPositions = new HashSet<>();

    /** The component lives on the overworld; always go through this so every dimension sees the same data. */
    public static ChorusLinkLocationsComponent get(ServerLevel anyLevel) {
        return ChorusLinksMod.LINK_LOCATIONS_KEY.get(anyLevel.getServer().overworld());
    }

    @Override
    public void readData(ValueInput input) {
        chorusLinkPositions.clear();
        int size = input.getIntOr("size", 0);
        for (int i = 0; i < size; i++) {
            String entry = input.getStringOr("elem_" + i, "");
            String[] entries = entry.split("::");
            if (entries.length != 2) continue;
            var coords = Arrays.stream(entries[1].split(",")).map(Integer::parseInt).toList();
            chorusLinkPositions.add(GlobalPos.of(
                    ResourceKey.create(Registries.DIMENSION, Identifier.parse(entries[0])),
                    new BlockPos(coords.get(0), coords.get(1), coords.get(2))));
        }
    }

    @Override
    public void writeData(ValueOutput output) {
        output.putInt("size", chorusLinkPositions.size());
        List<GlobalPos> posList = chorusLinkPositions.stream().toList();
        for (int i = 0; i < posList.size(); i++) {
            var pos = posList.get(i).pos();
            output.putString("elem_" + i,
                    posList.get(i).dimension().identifier() + "::" + pos.getX() + "," + pos.getY() + "," + pos.getZ());
        }
    }

    public Set<GlobalPos> getChorusLinkPositions() {
        return chorusLinkPositions;
    }

    @Override
    public boolean equals(Object o) {
        if (!(o instanceof ChorusLinkLocationsComponent comp)) return false;
        return comp.getChorusLinkPositions().equals(this.getChorusLinkPositions());
    }

    @Override
    public int hashCode() {
        return chorusLinkPositions.hashCode();
    }

    @Override
    public void registerLevelComponentFactories(LevelComponentFactoryRegistry registry) {
        registry.registerFor(Level.OVERWORLD, ChorusLinksMod.LINK_LOCATIONS_KEY, level -> new ChorusLinkLocationsComponent());
    }
}
