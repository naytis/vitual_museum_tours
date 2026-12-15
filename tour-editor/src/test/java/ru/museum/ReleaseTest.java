package ru.museum;

import java.nio.file.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ru.museum.Model.*;
import static org.junit.jupiter.api.Assertions.*;

class ReleaseTest {
    private String fixture(TourService service) throws Exception {
        String t = service.createTour(service.createMuseum("Тест"),"Маршрут");
        String r = service.firstRevision(t);
        String a = service.addHall(t,r,"Первый");
        String b = service.addHall(t,r,"Второй");
        service.setStart(t,r,a);
        Path manifest = Path.of("demo-python/manifest.json");
        service.importPanorama(t,r,a,manifest,"gallery.png.jpg");
        service.importPanorama(t,r,b,manifest,"hall.jpg.jpg");
        String x = service.addExhibit(t,r,a,"Картина","","","Описание");
        service.addPoint(t,r,a,x,0,0);
        service.addLink(t,r,a,b,40,0);
        service.addLink(t,r,b,a,-40,0);
        service.submit(t,r);
        service.review(t,r,"Куратор","",true);
        service.authorize(t,r,"Директор","",true);
        service.publish(t,r);
        service.newRevision(t,r);
        return t;
    }

    @Test void existingCatalogKeepsEditsOnRestart(@TempDir Path root) throws Exception {
        try (var db = new SqlRepository(root)) {
            var original = new TourService(db,root).createMuseum("Мой музей");
            fixture(new TourService(db,root));
            var tour = db.load().museums.getLast().tours.getFirst();
            var draft = tour.revisions.getLast();
            new TourService(db,root).renameHall(tour.id,draft.id,draft.startHallId,"Мой зал");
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
            tour=fixture(service);
            var first=service.firstRevision(tour);
            var draft=service.snapshot().museums.getFirst().tours.getFirst().revisions.getLast();
            String id=draft.id;
            assertEquals(2,draft.halls.size());
            assertEquals(2,draft.links.size());
            assertEquals(1,draft.exhibits.size());
            for (var link : draft.links)
                assertTrue(draft.links.stream().anyMatch(l -> l.fromHallId().equals(link.toHallId())
                        && l.toHallId().equals(link.fromHallId())));
            assertTrue(draft.decisions.isEmpty());
            assertThrows(IllegalArgumentException.class,()->service.authorize(tour,id,"Директор","",true));
            String extra=service.addHall(tour,id,"Новый");
            assertEquals(2,service.validate(tour,id).size());
            service.removeHall(tour,id,extra);
            var p=draft.points.getFirst();
            service.move(tour,id,p.id(),-180,90);
            assertThrows(IllegalArgumentException.class,()->service.move(tour,id,p.id(),180,0));
            service.removeExhibit(tour,id,p.exhibitId());
            assertEquals(0,service.getRevision(tour,id).points.size());
            assertEquals(1,service.getRevision(tour,first).points.size());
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

