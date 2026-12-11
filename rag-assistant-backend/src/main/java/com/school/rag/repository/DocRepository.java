package com.school.rag.repository;

import com.school.rag.model.Doc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

@Repository
public class DocRepository {

    private final JdbcTemplate jdbc;

    public DocRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    private static final RowMapper<Doc> MAPPER = new RowMapper<Doc>() {
        @Override
        public Doc mapRow(ResultSet rs, int rowNum) throws SQLException {
            Doc d = new Doc();
            d.setId(rs.getLong("id"));
            d.setTitle(rs.getString("title"));
            d.setFileName(rs.getString("file_name"));
            d.setUploadUser(rs.getString("upload_user"));
            d.setStatus(rs.getString("status"));
            d.setCreatedAt(rs.getTimestamp("created_at").toLocalDateTime());
            return d;
        }
    };

    public Long save(Doc doc) {
        jdbc.update("INSERT INTO t_doc(title, file_name, upload_user, status) VALUES (?, ?, ?, ?)",
                doc.getTitle(), doc.getFileName(), doc.getUploadUser(), doc.getStatus());
        return jdbc.queryForObject("SELECT id FROM t_doc WHERE title = ? ORDER BY id DESC LIMIT 1",
                Long.class, doc.getTitle());
    }

    public List<Doc> findAll() {
        return jdbc.query("SELECT * FROM t_doc ORDER BY id DESC", MAPPER);
    }

    public Optional<Doc> findById(Long id) {
        return jdbc.query("SELECT * FROM t_doc WHERE id = ?", MAPPER, id)
                .stream().findFirst();
    }

    public void updateStatus(Long id, String status) {
        jdbc.update("UPDATE t_doc SET status = ? WHERE id = ?", status, id);
    }

    public void deleteById(Long id) {
        jdbc.update("DELETE FROM t_doc WHERE id = ?", id);
    }

    public List<Doc> findByStatus(String status) {
        return jdbc.query("SELECT * FROM t_doc WHERE status = ? ORDER BY id DESC", MAPPER, status);
    }
}
