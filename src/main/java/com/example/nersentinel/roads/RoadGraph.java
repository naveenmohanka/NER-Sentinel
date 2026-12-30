package com.example.nersentinel.roads;

import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.util.*;

/** OSM nodes define connectivity. A crossing in the drawing does not create a junction. */
@Component
public final class RoadGraph {
    public record Edge(String way, String a, String b, boolean oneWay, String name,
                       int metres, List<List<Double>> line) {}
    public record Network(String source, String retrieved, List<Double> bbox, String attribution,
                          String license, String sourceHash, List<Edge> edges) {}
    public record Path(int metres, List<Integer> edges) {}
    private record Arc(String dest, int index, int metres) {}
    private record Step(String node, int metres, int via, Step previous) {}
    private final Network network;
    private final Map<String, List<Arc>> outgoing = new HashMap<>();

    @org.springframework.beans.factory.annotation.Autowired
    public RoadGraph(ObjectMapper mapper) throws IOException {
        this(load(mapper));
    }

    private static Network load(ObjectMapper mapper) throws IOException {
        try (var file = new ClassPathResource("gangtok-roads.json").getInputStream()) {
            return mapper.readValue(file, Network.class);
        }
    }

    RoadGraph(Network network) {
        this.network = network;
        for (int i = 0; i < network.edges.size(); i++) {
            Edge e = network.edges.get(i);
            if (e.metres <= 0 || e.line.size() < 2) throw new IllegalArgumentException("Invalid road");
            outgoing.computeIfAbsent(e.a, k -> new ArrayList<>()).add(new Arc(e.b, i, e.metres));
            var reverse = outgoing.computeIfAbsent(e.b, k -> new ArrayList<>());
            if (!e.oneWay) reverse.add(new Arc(e.a, i, e.metres));
        }
    }

    public Network network() { return network; }
    public boolean hasNode(String key) { return outgoing.containsKey(key); }

    boolean inside(double lat, double lng) {
        var box = network.bbox;
        return lng >= box.get(0) && lng <= box.get(2) && lat >= box.get(1) && lat <= box.get(3);
    }

    // Local equirectangular projection centred on the observation, in metres.
    List<Integer> nearby(double lat, double lng, int radius) {
        double dx = 111195 * Math.cos(Math.toRadians(lat));
        List<Integer> hits = new ArrayList<>();
        for (int i = 0; i < network.edges.size(); i++) {
            var line = network.edges.get(i).line;
            for (int j = 1; j < line.size(); j++) {
                var a = line.get(j - 1);
                var b = line.get(j);
                double x = (a.get(0) - lng) * dx, y = (a.get(1) - lat) * 111195;
                double u = (b.get(0) - a.get(0)) * dx, v = (b.get(1) - a.get(1)) * 111195;
                double len2 = u*u + v*v;
                double t = len2 == 0 ? 0 : Math.max(0, Math.min(1, -(x*u + y*v) / len2));
                if (Math.hypot(x + t*u, y + t*v) <= radius) {
                    hits.add(i);
                    break;
                }
            }
        }
        return hits;
    }

    Path shortest(String start, String end, Set<Integer> blocked, int omit) {
        var queue = new PriorityQueue<>(Comparator.comparingInt(Step::metres).thenComparing(Step::node));
        var visited = new HashSet<String>();
        queue.add(new Step(start, 0, -1, null));
        while (!queue.isEmpty()) {
            Step current = queue.remove();
            if (!visited.add(current.node)) continue;
            if (current.node.equals(end)) {
                var edges = new LinkedList<Integer>();
                for (Step s = current; s.previous != null; s = s.previous) edges.addFirst(s.via);
                return new Path(current.metres, List.copyOf(edges));
            }
            for (var arc : outgoing.get(current.node)) {
                if (arc.index == omit || blocked.contains(arc.index) || visited.contains(arc.dest)) continue;
                queue.add(new Step(arc.dest, current.metres + arc.metres, arc.index, current));
            }
        }
        return null;
    }

    // Any different simple path must omit at least one edge of the shortest path.
    List<Path> alternatives(String start, String end, Set<Integer> blocked) {
        Path first = shortest(start, end, blocked, -1);
        if (first == null) return List.of();
        Path second = null;
        for (int edge : first.edges) {
            Path candidate = shortest(start, end, blocked, edge);
            if (candidate != null && (second == null || candidate.metres < second.metres)) second = candidate;
        }
        return second == null ? List.of(first) : List.of(first, second);
    }
}
