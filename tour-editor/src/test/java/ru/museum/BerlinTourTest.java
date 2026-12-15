package ru.museum;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.Path;
import static org.junit.jupiter.api.Assertions.*;
import static ru.museum.Model.Status.*;

class BerlinTourTest {
    @Test void gallerySurvivesRestart(@TempDir Path root) throws Exception {
        try (var db = new SqlRepository(root)) {
            new TourService(db,root).createMuseum("Мой музей");
            BerlinTour.ensurePresent(db,root);
        }
        try (var db = new SqlRepository(root)) {
            BerlinTour.ensurePresent(db,root);
            var museums = db.load().museums;
            assertEquals(2,museums.size());
            assertEquals("Мой музей",museums.getFirst().name);
            var t = museums.getLast().tours.getFirst();
            assertEquals(2,t.revisions.size());
            var r = t.revisions.getFirst();
            assertEquals(PUBLISHED,r.status);
            assertEquals(DRAFT,t.revisions.getLast().status);
            assertEquals(5,r.halls.size());
            assertEquals(15,r.points.size());
            assertEquals(15,r.exhibits.size());
            assertEquals(10,r.links.size());
            for (var l : r.links)
                assertTrue(r.links.stream().anyMatch(b -> b.fromHallId().equals(l.toHallId())
                        && b.toHallId().equals(l.fromHallId())));
            assertTrue(new TourService(db,root).validate(t.id,r.id).isEmpty());
        }
    }
}
