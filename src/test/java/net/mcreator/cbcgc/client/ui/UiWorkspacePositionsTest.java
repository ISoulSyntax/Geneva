package net.mcreator.cbcgc.client.ui;

import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class UiWorkspacePositionsTest {
    @TempDir Path directory;

    @Test void positionsPersistByIdentityAndModuleId() {
        var ids=List.of("first","second");
        var first=new UiWorkspacePositions(directory,"player|world|workbench");
        assertTrue(first.save(ids,new double[]{312,450},new double[]{130,240}));
        double[] x={0,0},y={0,0};
        first.load(List.of("second","first"),x,y);
        assertArrayEquals(new double[]{450,312},x);
        assertArrayEquals(new double[]{240,130},y);
        double[] other={1,2};
        new UiWorkspacePositions(directory,"other workbench").load(ids,other,new double[]{3,4});
        assertArrayEquals(new double[]{1,2},other);
    }
}
