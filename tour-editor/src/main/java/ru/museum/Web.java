package ru.museum;

import com.sun.net.httpserver.*;
import com.google.gson.JsonObject;
import java.io.*;
import java.net.*;
import java.nio.channels.FileChannel;
import java.nio.file.*;
import java.util.*;
import static java.nio.charset.StandardCharsets.UTF_8;
import static ru.museum.JsonRepository.JSON;

public final class Web {
    private final Path root;
    private final TourService service;

    Web(Path root, TourService service) {
        this.root=root;
        this.service=service;
    }

    public static void main(String[] args) throws Exception {
        Path dir = Files.createDirectories(Path.of(args.length>0 ? args[0] : "data").toAbsolutePath());
        var channel = FileChannel.open(dir.resolve(".lock"),StandardOpenOption.CREATE,StandardOpenOption.WRITE);
        var lock = channel.tryLock();
        if (lock==null) throw new IOException("Каталог уже открыт");
        var db = new SqlRepository(dir);
        try { BerlinTour.ensurePresent(db,dir); }
        catch (IOException | IllegalArgumentException e) {
            System.err.println("Не удалось добавить галерею: " + e.getMessage());
        }
        var app = new Web(dir,new TourService(db,dir));
        var server = HttpServer.create(new InetSocketAddress("127.0.0.1",args.length>1 ? Integer.parseInt(args[1]) : 8765),0);
        server.createContext("/",app::handle);
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            server.stop(1);
            try { db.close(); lock.release(); channel.close(); } catch(Exception e) { e.printStackTrace(); }
        }));
        server.start();
        String url = "http://127.0.0.1:"+server.getAddress().getPort();
        System.out.println(url);
        if (args.length==0 && java.awt.Desktop.isDesktopSupported())
            java.awt.Desktop.getDesktop().browse(URI.create(url));
    }

    private void send(HttpExchange x,int status,String type,byte[] body) throws IOException {
        x.getResponseHeaders().set("Content-Type",type);
        x.getResponseHeaders().set("Cache-Control","no-store");
        x.sendResponseHeaders(status,body.length);
        x.getResponseBody().write(body);
    }

    private synchronized void handle(HttpExchange x) throws IOException {
        String path=x.getRequestURI().getPath();
        try {
            var headers=x.getRequestHeaders();
            String host="127.0.0.1:"+x.getLocalAddress().getPort();
            if (!host.equals(headers.getFirst("Host"))) throw new IOException("Адрес недоступен");
            if (path.equals("/api")) {
                if (!"POST".equals(x.getRequestMethod()) || !"1".equals(headers.getFirst("X-Museum"))
                        || (headers.containsKey("Origin") && !("http://"+host).equals(headers.getFirst("Origin"))))
                    throw new IOException("Запрос отклонён");
                String result;
                if (headers.containsKey("X-Hall")) {
                    upload(x);
                    result="Панорама загружена";
                } else {
                    var q=JSON.fromJson(new String(x.getRequestBody().readNBytes(1000000),UTF_8),JsonObject.class);
                    result=command(q);
                }
                send(x,200,"application/json",JSON.toJson(Map.of("catalog",service.snapshot(),"result",result)).getBytes(UTF_8));
            } else if (path.matches("/assets/[0-9a-f]{64}[.]jpg")) {
                send(x,200,"image/jpeg",Files.readAllBytes(root.resolve(path.substring(1))));
            } else {
                if (path.equals("/")) path="/index.html";
                if (!path.matches("/[a-z]+[.](html|css|js)")) { send(x,404,"text/plain",new byte[0]); return; }
                String mime=path.endsWith("js")?"text/javascript":path.endsWith("css")?"text/css":"text/html";
                try (var in=getClass().getResourceAsStream("/web"+path)) {
                    if (in==null) throw new IOException("Файл не найден");
                    send(x,200,mime+"; charset=utf-8",in.readAllBytes());
                }
            }
        } catch (Exception e) {
            send(x,400,"text/plain; charset=utf-8",Objects.toString(e.getMessage(),"Ошибка операции").getBytes(UTF_8));
        } finally { x.close(); }
    }

    private void upload(HttpExchange x) throws Exception {
        var headers=x.getRequestHeaders();
        Path tmp=Files.createTempDirectory(root,"batch-");
        try {
            Path input=tmp.resolve("photo.jpg"), out=tmp.resolve("output");
            byte[] data=x.getRequestBody().readNBytes(50_000_001);
            if (data.length>50_000_000) throw new IOException("Файл больше 50 МБ");
            Files.write(input,data);
            var p=new ProcessBuilder(System.getenv().getOrDefault("MUSEUM_PYTHON","python"),
                    "../panorama.py",input.toString(),out.toString()).redirectErrorStream(true).start();
            p.getInputStream().transferTo(OutputStream.nullOutputStream());
            if (p.waitFor()!=0) throw new IOException("Проверьте JPEG или PNG 2:1, до 80 Мп, и установку Python с Pillow");
            service.importPanorama(headers.getFirst("X-Tour"),headers.getFirst("X-Revision"),
                    headers.getFirst("X-Hall"),out.resolve("manifest.json"),"photo.jpg");
        } finally {
            try (var paths=Files.walk(tmp)) {
                for (Path file:paths.sorted(Comparator.reverseOrder()).toList()) Files.deleteIfExists(file);
            }
        }
    }

    private String field(JsonObject q,String name) {
        return q.has(name) ? q.get(name).getAsString() : "";
    }

    String command(JsonObject q) throws Exception {
        String t=field(q,"t"),r=field(q,"r"),h=field(q,"h"),id=field(q,"id"),name=field(q,"name");
        String note=field(q,"note"),author=field(q,"author"),date=field(q,"date");
        boolean yes="true".equals(field(q,"yes"));
        double yaw=q.has("yaw")?q.get("yaw").getAsDouble():0;
        double pitch=q.has("pitch")?q.get("pitch").getAsDouble():0;
        switch(field(q,"action")) {
            case "list": return "";
            case "museum": return service.createMuseum(name);
            case "tour": return service.createTour(id,name);
            case "hall": return service.addHall(t,r,name);
            case "rename": service.renameHall(t,r,h,name); break;
            case "removeHall": service.removeHall(t,r,h); break;
            case "start": service.setStart(t,r,h); break;
            case "add": return service.addExhibit(t,r,h,name,author,date,note);
            case "edit": service.editExhibit(t,r,id,name,author,date,note); break;
            case "delete": service.removeExhibit(t,r,id); break;
            case "point": return service.addPoint(t,r,h,id,yaw,pitch);
            case "link": return service.addLink(t,r,h,id,yaw,pitch);
            case "move": service.move(t,r,id,yaw,pitch); break;
            case "remove": service.removeElement(t,r,id); break;
            case "validate": return String.join("\n",service.validate(t,r));
            case "submit": service.submit(t,r); break;
            case "review": service.review(t,r,name,note,yes); break;
            case "authorize": service.authorize(t,r,name,note,yes); break;
            case "publish": service.publish(t,r); break;
            case "new": return service.newRevision(t,r);
            case "export":
                Path target=root.resolve("exports").resolve(UUID.randomUUID().toString());
                service.export(t,r,target);
                return target.resolve("index.html").toString();
            default: throw new IllegalArgumentException("Неизвестная операция");
        }
        return "";
    }
}
