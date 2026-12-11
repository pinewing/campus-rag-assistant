package com.school.rag.repository;

import com.school.rag.model.Paper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

@Repository
public class PaperRepository {

    private final JdbcTemplate jdbc;

    public PaperRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    private static final RowMapper<Paper> MAPPER = new RowMapper<Paper>() {
        @Override
        public Paper mapRow(ResultSet rs, int rowNum) throws SQLException {
            Paper p = new Paper();
            p.setId(rs.getLong("id"));
            p.setTitle(rs.getString("title"));
            p.setSubject(rs.getString("subject"));
            p.setTotalScore(rs.getInt("total_score"));
            p.setQuestionIds(rs.getString("question_ids"));
            p.setCreatedBy(rs.getString("created_by"));
            p.setCreatedAt(rs.getTimestamp("created_at").toLocalDateTime());
            return p;
        }
    };

    public Long save(Paper p) {
        jdbc.update("INSERT INTO t_paper(title, subject, total_score, question_ids, created_by) VALUES (?, ?, ?, ?, ?)",
                p.getTitle(), p.getSubject(), p.getTotalScore(), p.getQuestionIds(), p.getCreatedBy());
        return jdbc.queryForObject("SELECT id FROM t_paper ORDER BY id DESC LIMIT 1", Long.class);
    }

    public List<Paper> findAll() {
        return jdbc.query("SELECT * FROM t_paper ORDER BY id DESC", MAPPER);
    }

    public Optional<Paper> findById(Long id) {
        return jdbc.query("SELECT * FROM t_paper WHERE id = ?", MAPPER, id).stream().findFirst();
    }
}