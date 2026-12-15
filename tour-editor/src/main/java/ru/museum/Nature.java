package ru.museum;

import java.io.IOException;
import java.nio.file.Path;

final class Nature {
    private static final String MUSEUM = "Музей естественной истории";
    private static final String TITLE = "От акулы до кита";

    static void ensurePresent(Repository db, Path root) throws IOException {
        var catalog = db.load();
        for (var museum : catalog.museums)
            if (MUSEUM.equals(museum.name) && museum.tours.stream().anyMatch(t -> TITLE.equals(t.title))) return;

        // Сохраняем экскурсию одним снимком только после успешной сборки всех залов.
        var staging = new Repository() {
            public Model.Catalog load() { return catalog; }
            public void save(Model.Catalog next) {}
        };
        var service = new TourService(staging, root);
        create(service);
        db.save(service.snapshot());
    }

    static String create(TourService s) throws IOException {
        String t=s.createTour(s.createMuseum(MUSEUM),TITLE);
        String r=s.firstRevision(t);
        String a=s.addHall(t,r,"Рыбы"), b=s.addHall(t,r,"Млекопитающие"), c=s.addHall(t,r,"Скелет кита");
        s.setStart(t,r,a);
        Path manifest=Path.of("nature/manifest.json");
        s.importPanorama(t,r,a,manifest,"hall_of_finfish.jpg");
        s.importPanorama(t,r,b,manifest,"hall_of_mammals.jpg");
        s.importPanorama(t,r,c,manifest,"whale_skeleton.jpg");
        s.addPoint(t,r,a,s.addExhibit(t,r,a,"Акулы","","","Сравните форму хвостовых плавников. Верхняя лопасть заметно длиннее нижней."),-42,9);
        s.addPoint(t,r,a,s.addExhibit(t,r,a,"Влажные препараты","","","В прозрачных сосудах можно рассмотреть рыб разных размеров и формы."),42,3);
        s.addPoint(t,r,b,s.addExhibit(t,r,b,"Тигр","","","Вертикальные полосы помогают тигру оставаться незаметным среди травы."),-77,-20);
        s.addPoint(t,r,b,s.addExhibit(t,r,b,"Львы","","","Обратите внимание на отличие окраски льва от полосатой шкуры тигра в соседней витрине."),-30,-18);
        s.addPoint(t,r,c,s.addExhibit(t,r,c,"Рёбра","","","Изогнутые рёбра образуют грудную клетку. Взгляните на расстояние между соседними костями."),-24,6);
        s.addPoint(t,r,c,s.addExhibit(t,r,c,"Позвоночник","","","Посмотрите вдоль ряда позвонков, чтобы оценить протяжённость скелета."),86,24);
        s.addLink(t,r,a,b,-5,-11);
        s.addLink(t,r,b,a,-149,-12);
        s.addLink(t,r,b,c,31,-12);
        s.addLink(t,r,c,b,76,-14);
        s.submit(t,r);
        s.review(t,r,"Куратор (демо)","Маршрут проверен",true);
        s.authorize(t,r,"Директор (демо)","Выпуск разрешён",true);
        s.publish(t,r);
        s.newRevision(t,r);
        return t;
    }
}

