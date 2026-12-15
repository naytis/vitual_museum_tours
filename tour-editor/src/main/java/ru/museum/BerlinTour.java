package ru.museum;

import java.io.IOException;
import java.nio.file.Path;
import ru.museum.Model.Catalog;

final class BerlinTour {
    private static final String MUSEUM = "Галерея уличного искусства · Берлин";
    private static final String TITLE = "Тойфельсберг. От двора до крыши";
    private final TourService service;
    private final String tour;
    private final String revision;

    static void ensurePresent(Repository db, Path root) throws IOException {
        Catalog catalog = db.load();
        for (var museum : catalog.museums)
            if (MUSEUM.equals(museum.name) && museum.tours.stream().anyMatch(t -> TITLE.equals(t.title))) return;

        // Сначала собираем все сцены отдельно. При ошибке импорта каталог останется прежним.
        var staging = new Repository() {
            public Catalog load() { return new Catalog(); }
            public void save(Catalog next) {}
        };
        var service = new TourService(staging, root);
        new BerlinTour(service).build();
        catalog.museums.addAll(service.snapshot().museums);
        db.save(catalog);
    }

    private BerlinTour(TourService service) throws IOException {
        this.service = service;
        tour = service.createTour(service.createMuseum(MUSEUM), TITLE);
        revision = service.firstRevision(tour);
    }

    private String scene(String title, String file) throws IOException {
        String id = service.addHall(tour, revision, title);
        service.importPanorama(tour, revision, id, Path.of("berlin/manifest.json"), "teufelsberg_" + file + ".jpg");
        return id;
    }

    private void card(String hall, double yaw, double pitch, String title, String text) throws IOException {
        String id = service.addExhibit(tour, revision, hall, title, "", "", text);
        service.addPoint(tour, revision, hall, id, yaw, pitch);
    }

    private void connect(String a, double yawA, double pitchA, String b, double yawB, double pitchB) throws IOException {
        service.addLink(tour, revision, a, b, yawA, pitchA);
        service.addLink(tour, revision, b, a, yawB, pitchB);
    }

    private void build() throws IOException {
        String entrance = scene("Двор с портретом", "ground_1");
        String yard = scene("Площадь муралов", "ground_2");
        String gallery = scene("Крытая галерея", "inner");
        String balcony = scene("Смотровая площадка", "lookout");
        String roof = scene("Крыша и купола", "roof");
        service.setStart(tour, revision, entrance);

        card(entrance, -36, 2, "Тойфельсберг, 6 ноября 2016 года",
                "На месте бывшей станции прослушивания в Берлине появилась галерея уличного искусства. Пять панорам Грега Заала сохранили её такой, какой она была в день съёмки. Начните с названия холма, написанного на стене.");
        card(entrance, -54, 6, "Портрет на тёмном фоне",
                "Посмотрите на границу между лицом и стеной. Чёрный фон сливается с тенями вокруг головы, а цветные пятна на плечах связывают портрет с соседней росписью.");
        card(entrance, -75, 11, "Буквы или ленты?",
                "Попробуйте проследить одну белую линию слева направо. Она то прячется под соседними штрихами, то выходит на передний план. Так на плоской стене появляется глубина.");

        card(yard, 158, 16, "Взгляд поверх стены",
                "На дальнем фасаде видна пара глаз. Нижнюю часть лица закрывает ближняя стена. Из этой точки две разные постройки на мгновение складываются в один рисунок.");
        card(yard, 163, 3, "Две стены, два масштаба",
                "Посмотрите на красное крыло над синей башней на ближней стене. Сравните её размер с глазами на фасаде за ней. Что вы заметили первым, когда оказались во дворе?");
        card(yard, 72, 7, "Купол в конце двора",
                "Найдите белую сферу над розовой башней. Запомните её силуэт. На последней остановке похожие купола можно будет рассмотреть вблизи.");

        card(gallery, -115, -6, "Лицо со множеством глаз",
                "На розовом лице несколько глаз расположены один над другим. Прикройте рукой левую половину рисунка, затем правую. Как меняется выражение лица?");
        card(gallery, -83, -5, "Лента над маской",
                "Длинная оранжевая лента проходит над фиолетовой маской. Найдите похожий оттенок на другом конце стены. Повтор цвета объединяет отдельных персонажей.");
        card(gallery, 71, -3, "Объёмные буквы",
                "На противоположной стене проследите за тёмным контуром цветных букв. Смещённые края напоминают тень, хотя все линии нанесены на одну поверхность.");

        card(balcony, 0, -4, "Берлин в раме",
                "Вертикальные стойки делят панораму города на отдельные картины. Сравните осенний лес у подножия холма и тонкую полосу застройки на горизонте.");
        card(balcony, 42, 8, "Спираль на узкой опоре",
                "Небольшой рисунок занимает простенок у самого края проёма. Здесь художнику пришлось вписать округлую форму в узкую вертикальную полосу.");
        card(balcony, 146, 28, "Геометрия на изгибе",
                "Найдите маленькие цветные треугольники на белой плоскости. Оглянитесь вокруг. На крыше тот же мотив появится в самой конструкции купола.");

        card(roof, 84, 13, "Из треугольников в сферу",
                "Посмотрите на сетку швов белого купола. Прямые рёбра образуют треугольники, которые вместе повторяют округлую форму. Сравните целые панели с открытыми участками каркаса.");
        card(roof, 119, 17, "Башня в полоску",
                "Светлые горизонтальные пояса чередуются с тёмными рядами проёмов. Найдите у основания полосатую роспись, которая подхватывает этот ритм.");
        card(roof, 112, -30, "Рисунок под ногами",
                "На влажной поверхности крыши отражаются башня и небо. Проследите за красной линией. Где заканчивается краска и начинается её отражение?");

        connect(entrance, 10, -17, yard, -116, -16);
        connect(yard, 94, -10, gallery, -168, -17);
        connect(gallery, 37, -16, balcony, -98, -20);
        connect(balcony, 56, -19, roof, 132, -9);
        connect(roof, 64, -14, entrance, -154, -12);
        service.submit(tour, revision);
        service.review(tour, revision, "Куратор (демо)", "Маршрут проверен", true);
        service.authorize(tour, revision, "Администрация (демо)", "Выпуск разрешён", true);
        service.publish(tour, revision);
        service.newRevision(tour, revision);
    }
}
