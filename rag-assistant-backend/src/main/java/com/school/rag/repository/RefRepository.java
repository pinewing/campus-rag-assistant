package com.school.rag.repository;

import com.school.rag.model.RefDoc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;

@Repository
public class RefRepository {

    private final JdbcTemplate jdbc;

    public RefRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    private static final RowMapper<RefDoc> MAPPER = new RowMapper<RefDoc>() {
        @Override
        public RefDoc mapRow(ResultSet rs, int rowNum) throws SQLException {
            RefDoc d = new RefDoc();
            d.setId(rs.getLong("id"));
            d.setTitle(rs.getString("title"));
            d.setAuthors(rs.getString("authors"));
            d.setYear(rs.getInt("pub_year"));
            d.setSource(rs.getString("source"));
            d.setKind(rs.getString("kind"));
            d.setAbstractText(rs.getString("abstract_text"));
            d.setKeywords(rs.getString("keywords"));
            return d;
        }
    };

    public List<RefDoc> findAll() {
        return jdbc.query("SELECT * FROM t_reference_doc ORDER BY pub_year DESC, id DESC", MAPPER);
    }

    public int count() {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM t_reference_doc", Integer.class);
        return n == null ? 0 : n;
    }

    public void save(RefDoc d) {
        jdbc.update("INSERT INTO t_reference_doc(title, authors, pub_year, source, kind, abstract_text, keywords) VALUES (?, ?, ?, ?, ?, ?, ?)",
                d.getTitle(), d.getAuthors(), d.getYear(), d.getSource(), d.getKind(), d.getAbstractText(), d.getKeywords());
    }
}