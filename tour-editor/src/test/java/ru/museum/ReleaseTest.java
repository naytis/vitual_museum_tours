package ru.museum;

import java.nio.file.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ru.museum.Model.*;
import static org.junit.jupiter.api.Assertions.*;

class ReleaseTest {
    @Test void existingCatalogKeepsEditsOnRestart(@TempDir Path root) throws Exception {
        try (var db = new SqlRepository(root)) {
            var original = new TourService(db,root).createMuseum("Мой музей");
            Nature.ensurePresent(db,root);
            var tour = db.load().museums.getLast().tours.getFirst();
            var draft = tour.revisions.getLast();
            new TourService(db,root).renameHall(tour.id,draft.id,draft.startHallId,"Мой зал");
            Nature.ensurePresent(db,root);
            var museums = db.load().museums;
            assertEquals(2,museums.size());
            assertEquals(original,museums.getFirst().id);
            assertEquals(1,museums.getLast().tours.size());
            var versions = museums.getLast().tours.getFirst().revisions;
            assertEquals(Status.PUBLISHED,versions.getFirst().status);
            assertTrue(versions.getLast().halls.stream().anyMatch(h -> h.name.equals("Мой зал")));
        }
    }

    @Test void lifecycle(@TempDir Path root) throws Exception {
        String tour;
        try (var db=new SqlRepository(root)) {
            var service=new TourService(db,root);
            tour=Nature.create(service);
            var first=service.firstRevision(tour);
            var draft=service.snapshot().museums.getFirst().tours.getFirst().revisions.getLast();
            String id=draft.id;
            assertTrue(draft.decisions.isEmpty());
            assertThrows(IllegalArgumentException.class,()->service.authorize(tour,id,"Директор","",true));
            String extra=service.addHall(tour,id,"Новый");
            assertEquals(2,service.validate(tour,id).size());
            service.removeHall(tour,id,extra);
            var p=draft.points.getFirst();
            service.move(tour,id,p.id(),-180,90);
            assertThrows(IllegalArgumentException.class,()->service.move(tour,id,p.id(),180,0));
            service.removeExhibit(tour,id,p.exhibitId());
            assertEquals(5,service.getRevision(tour,id).points.size());
            assertEquals(6,service.getRevision(tour,first).points.size());
            service.submit(tour,id);
            service.review(tour,id,"Куратор","",true);
            assertThrows(IllegalArgumentException.class,()->service.publish(tour,id));
            service.authorize(tour,id,"Директор","",true);
            service.publish(tour,id);
            service.export(tour,id,root.resolve("web"));
            assertFalse(Files.readString(root.resolve("web/tour.json")).contains("Директор"));
            assertTrue(Files.readString(root.resolve("web/release.js")).contains("data:image/jpeg;base64,"));
        }
        try (var db=new SqlRepository(root)) {
            var service=new TourService(db,root);
            var versions=service.snapshot().museums.getFirst().tours.getFirst().revisions;
            assertEquals(Status.ARCHIVED,versions.getFirst().status);
            assertEquals(Status.PUBLISHED,versions.getLast().status);
            assertEquals(2,versions.getLast().decisions.size());
            assertTrue(service.validate(tour,versions.getLast().id).isEmpty());
        }
    }
}

