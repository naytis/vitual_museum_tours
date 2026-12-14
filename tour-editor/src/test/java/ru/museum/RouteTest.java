package ru.museum;

import com.google.gson.*;
import java.nio.file.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import ru.museum.Model.*;
import static org.junit.jupiter.api.Assertions.*;

class RouteTest {
    @Test void sharedCases() throws Exception {
        for (JsonElement row : JsonParser.parseString(Files.readString(Path.of("../routes.json"))).getAsJsonArray()) {
            JsonArray data = row.getAsJsonArray();
            Revision r = new Revision();
            r.startHallId = data.get(1).getAsString();
            for (char c : data.get(0).getAsString().toCharArray()) {
                Hall h = new Hall();
                h.id = h.name = String.valueOf(c);
                r.halls.add(h);
            }
            for (JsonElement item : data.get(2).getAsJsonArray()) {
                String s = item.getAsString();
                r.links.add(new NavigationLink(s,s.substring(0,1),s.substring(1),0,0));
            }
            assertEquals(data.get(3),new Gson().toJsonTree(Route.diagnose(r).keySet()),row.toString());
        }
    }

    @Test void missingEndpoints() {
        Revision r = new Revision();
        r.links.add(new NavigationLink("15","A","B",0,0));
        String message = Route.diagnose(r).get("link:15");
        assertTrue(message.contains("15") && message.contains("исходного зала A") && message.contains("целевого зала B"));
    }
}
