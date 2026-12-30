package com.example.nersentinel.roads;

import org.junit.jupiter.api.Test;
import java.util.List;
import java.util.Set;
import static org.junit.jupiter.api.Assertions.*;

class RoadGraphTest {
    @Test
    void honoursDirectionAndMatchesTheInteriorOfSegments() {
        var edge = new RoadGraph.Edge("way", "A", "B", true, "test", 1000,
            List.of(List.of(88.60, 27.31), List.of(88.61, 27.31)));
        var graph = new RoadGraph(new RoadGraph.Network("", "", List.of(), "", "", "", List.of(edge)));
        assertEquals(List.of(0), graph.nearby(27.3101, 88.605, 35));
        assertTrue(graph.nearby(27.311, 88.605, 35).isEmpty());
        assertEquals(1, graph.alternatives("A", "B", Set.of()).size());
        assertTrue(graph.alternatives("B", "A", Set.of()).isEmpty());
        assertTrue(graph.alternatives("A", "B", Set.of(0)).isEmpty());
    }
}
