package com.example.nersentinel.roads;

import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/roads")
public class RoadController {
    private final RoadGraph graph;
    private final RoadOperations operations;

    public RoadController(RoadGraph graph, RoadOperations operations) {
        this.graph = graph;
        this.operations = operations;
    }

    @GetMapping("/network")
    public RoadGraph.Network network() { return graph.network(); }

    @GetMapping("/plan")
    public RoadOperations.Plan plan(@RequestParam String from, @RequestParam String to) {
        return operations.plan(from, to);
    }
}
