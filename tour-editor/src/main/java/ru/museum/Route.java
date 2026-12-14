package ru.museum;

import java.util.*;
import ru.museum.Model.*;

final class Route {
    static Map<String,String> diagnose(Revision rev) {
        Map<String,String> errors = new LinkedHashMap<>();
        Map<String,List<String>> edges = new HashMap<>();
        Map<String,String> names = new HashMap<>();
        for (Hall h : rev.halls) {
            edges.put(h.id, new ArrayList<>());
            names.put(h.id, h.name);
        }
        Deque<String> queue = new ArrayDeque<>();
        if (edges.containsKey(rev.startHallId)) queue.add(rev.startHallId);
        else errors.put("start", "Выберите начальный зал");
        for (NavigationLink link : rev.links) {
            String from = link.fromHallId(), to = link.toHallId();
            if (edges.containsKey(from) && edges.containsKey(to)) edges.get(from).add(to);
            else errors.put("link:" + link.id(), "Переход " + link.id() + ": "
                    + names.getOrDefault(from, "нет исходного зала " + from) + " → "
                    + names.getOrDefault(to, "нет целевого зала " + to));
        }
        Set<String> seen = new HashSet<>();
        while (!queue.isEmpty()) {
            String id = queue.removeFirst();
            if (seen.add(id)) queue.addAll(edges.get(id));
        }
        for (Hall h : rev.halls)
            if (!seen.contains(h.id)) errors.put("hall:" + h.id, "Недостижимый зал: " + h.name
                    + " (" + h.id + "), старт: " + names.getOrDefault(rev.startHallId, "не выбран"));
        return errors;
    }
}
