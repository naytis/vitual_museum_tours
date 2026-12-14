package ru.museum;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.Path;
import java.io.IOException;
import ru.museum.Model.*;
import static org.junit.jupiter.api.Assertions.*;

class SqlTest {
    @Test void migrateAndRollback(@TempDir Path root) throws Exception {
        TourService service = new TourService(new JsonRepository(root),root);
        String t = service.createTour(service.createMuseum("Музей"),"Тур");
        String r = service.firstRevision(t);
        String h = service.addHall(t,r,"Зал");
        service.setStart(t,r,h);
        try (var repo = new SqlRepository(root)) {
            Catalog bad = repo.load();
            bad.museums.getFirst().tours.getFirst().revisions.getFirst().links.add(new NavigationLink("a",h,"missing",0,0));
            assertThrows(IOException.class,()->repo.save(bad));
            new TourService(repo,root).addHall(t,r,"Второй");
        }
        try (var repo = new SqlRepository(root)) {
            Revision saved = new TourService(repo,root).getRevision(t,r);
            assertEquals(2,saved.halls.size());
            assertEquals(h,saved.startHallId);
            assertTrue(saved.links.isEmpty());
        }
    }
}
