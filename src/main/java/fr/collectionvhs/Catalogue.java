package fr.collectionvhs;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
class Catalogue {
    private static final int PAGE_SIZE = 4;
    private final JdbcClient db;

    Catalogue(JdbcClient db) {
        this.db = db;
    }

    int countFilms() {
        return db.sql("SELECT COUNT(*) FROM film").query(Integer.class).single();
    }

    List<Category> categories() {
        return db.sql("""
            SELECT c.id, c.name, COUNT(f.id) AS film_count
            FROM category c JOIN film f ON f.category_id = c.id
            GROUP BY c.id, c.name, c.sort_order
            ORDER BY c.sort_order
            """).query((row, index) -> new Category(row.getInt("id"),
                row.getString("name"), row.getInt("film_count"))).list();
    }

    Slide slide(int page) {
        List<PageSlice> slices = new ArrayList<>();
        for (Category category : categories()) {
            for (int offset = 0; offset < category.filmCount(); offset += PAGE_SIZE) {
                slices.add(new PageSlice(category, offset));
            }
        }
        int lastPage = slices.size() + 2;
        if (page == lastPage) {
            return new Slide(page, lastPage, null, 0, 0, List.of());
        }
        if (page < 2 || page > lastPage) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }

        PageSlice slice = slices.get(page - 2);
        List<Film> films = db.sql("""
            SELECT id, title, price, release_year, director, cast_members, poster
            FROM film WHERE category_id = ? ORDER BY COALESCE(display_order, id), id LIMIT ? OFFSET ?
            """).params(slice.category().id(), PAGE_SIZE, slice.offset())
            .query((row, index) -> new Film(row.getInt("id"), row.getString("title"),
                row.getBigDecimal("price"), row.getObject("release_year", Integer.class),
                row.getString("director"), row.getString("cast_members"), row.getString("poster")))
            .list();
        return new Slide(page, lastPage, slice.category(), slice.offset() + 1,
            slice.offset() + films.size(), films);
    }

    record Category(int id, String name, int filmCount) {}
    record Film(int id, String title, BigDecimal price, Integer releaseYear,
                String director, String castMembers, String poster) {}
    record Slide(int page, int totalPages, Category category, int firstItem, int lastItem, List<Film> films) {}
    private record PageSlice(Category category, int offset) {}
}
