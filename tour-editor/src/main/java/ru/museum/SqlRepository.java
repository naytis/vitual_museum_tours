package ru.museum;

import java.io.IOException;
import java.nio.file.*;
import java.sql.*;
import java.util.*;
import ru.museum.Model.*;

/** Один локальный редактор сохраняет снимок каталога одной транзакцией. */
public final class SqlRepository implements Repository, AutoCloseable {
    private final Connection db;

    public SqlRepository(Path dir) throws IOException, SQLException {
        Files.createDirectories(dir);
        db = DriverManager.getConnection("jdbc:sqlite:" + dir.resolve("catalog.db"));
        try (var in = getClass().getResourceAsStream("/schema.sql"); var st = db.createStatement()) {
            for (String sql : new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8).split(";"))
                if (!sql.isBlank()) st.execute(sql);
            if (st.executeQuery("PRAGMA user_version").getInt(1) == 0) {
                Catalog old = new JsonRepository(dir).load();
                for (Museum m : old.museums) for (Tour t : m.tours) for (Revision r : t.revisions)
                    if (r.status == Status.APPROVED) r.status = Status.ADMIN;
                save(old);
            }
        } catch (IOException | SQLException | RuntimeException e) {
            db.close();
            throw e;
        }
    }

    private void insert(String table, Object... values) throws SQLException {
        String marks = String.join(",", Collections.nCopies(values.length, "?"));
        try (var ps = db.prepareStatement("INSERT INTO " + table + " VALUES (" + marks + ")")) {
            for (int i=0; i<values.length; i++) ps.setObject(i+1, values[i]);
            ps.executeUpdate();
        }
    }

    public void save(Catalog catalog) throws IOException {
        try (var st = db.createStatement()) {
            db.setAutoCommit(false);
            st.executeUpdate("DELETE FROM museums");
            for (Museum m : catalog.museums) {
                insert("museums",m.id,m.name);
                for (Tour t : m.tours) {
                    insert("tours",t.id,m.id,t.title);
                    for (Revision r : t.revisions) write(t.id,r);
                }
            }
            st.execute("PRAGMA user_version=1");
            db.commit();
        } catch (SQLException | RuntimeException e) {
            try { db.rollback(); } catch (SQLException ex) { e.addSuppressed(ex); }
            throw new IOException("Запись каталога отменена: " + e.getMessage(),e);
        } finally {
            try { db.setAutoCommit(true); } catch (SQLException e) { throw new IOException(e); }
        }
    }

    private void write(String tour, Revision r) throws SQLException {
        insert("revisions",r.id,tour,r.number,r.status.name(),r.startHallId,r.reviewer,r.reviewNote,r.publishedAt);
        for (Hall h : r.halls) {
            insert("halls",r.id,h.id,h.name);
            Panorama p = h.panorama;
            if (p != null) insert("panoramas",r.id,h.id,p.assetPath(),p.source(),p.width(),p.height());
        }
        for (Exhibit e : r.exhibits) insert("exhibits",r.id,e.id(),e.hallId(),e.title(),e.author(),e.dating(),e.description());
        for (InteractivePoint p : r.points) insert("points",r.id,p.id(),p.hallId(),p.exhibitId(),p.yaw(),p.pitch());
        for (NavigationLink l : r.links) insert("links",r.id,l.id(),l.fromHallId(),l.toHallId(),l.yaw(),l.pitch());
        for (Decision d : r.decisions) insert("reviews",null,r.id,d.role(),d.who(),d.note(),d.approved()?1:0,d.at());
    }

    private interface Row { void read(ResultSet row) throws SQLException; }
    private void rows(String table, Row read) throws SQLException {
        try (var st = db.createStatement(); var rs = st.executeQuery("SELECT * FROM " + table)) {
            while (rs.next()) read.read(rs);
        }
    }

    public Catalog load() throws IOException {
        Catalog c = new Catalog();
        Map<String,Museum> museums = new HashMap<>();
        Map<String,Tour> tours = new HashMap<>();
        Map<String,Revision> revisions = new HashMap<>();
        try {
            rows("museums",s -> {
                Museum m = new Museum();
                m.id=s.getString(1); m.name=s.getString(2);
                museums.put(m.id,m); c.museums.add(m);
            });
            rows("tours",s -> {
                Tour t = new Tour();
                t.id=s.getString(1); t.title=s.getString(3);
                tours.put(t.id,t); museums.get(s.getString(2)).tours.add(t);
            });
            rows("revisions",s -> {
                Revision r = new Revision();
                r.id=s.getString(1); r.number=s.getInt(3); r.status=Status.valueOf(s.getString(4));
                r.startHallId=s.getString(5); r.reviewer=s.getString(6); r.reviewNote=s.getString(7); r.publishedAt=s.getString(8);
                revisions.put(r.id,r); tours.get(s.getString(2)).revisions.add(r);
            });
            rows("halls LEFT JOIN panoramas ON halls.rev=panoramas.rev AND halls.id=panoramas.hall",s -> {
                Hall h = new Hall();
                h.id=s.getString(2); h.name=s.getString(3);
                if (s.getString(6)!=null) h.panorama=new Panorama(s.getString(6),s.getString(7),s.getInt(8),s.getInt(9));
                revisions.get(s.getString(1)).halls.add(h);
            });
            rows("exhibits",s -> revisions.get(s.getString(1)).exhibits.add(new Exhibit(s.getString(2),s.getString(3),
                    s.getString(4),s.getString(5),s.getString(6),s.getString(7))));
            rows("links",s -> revisions.get(s.getString(1)).links.add(new NavigationLink(s.getString(2),s.getString(3),
                    s.getString(4),s.getDouble(5),s.getDouble(6))));
            rows("points",s -> revisions.get(s.getString(1)).points.add(new InteractivePoint(s.getString(2),s.getString(3),
                    s.getString(4),s.getDouble(5),s.getDouble(6))));
            rows("(SELECT rev,role,who,note,approved,at FROM reviews ORDER BY id)",s -> revisions.get(s.getString(1)).decisions.add(new Decision(s.getString(2),
                    s.getString(3),s.getString(4),s.getBoolean(5),s.getString(6))));
            return c;
        } catch (SQLException e) { throw new IOException(e); }
    }

    public void close() throws SQLException { db.close(); }
}

