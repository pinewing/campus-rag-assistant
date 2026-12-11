package com.school.rag.repository;

import com.school.rag.model.Submission;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

@Repository
public class SubmissionRepository {

    private final JdbcTemplate jdbc;

    public SubmissionRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    private static final RowMapper<Submission> MAPPER = new RowMapper<Submission>() {
        @Override
        public Submission mapRow(ResultSet rs, int rowNum) throws SQLException {
            Submission s = new Submission();
            s.setId(rs.getLong("id"));
            s.setPaperId(rs.getLong("paper_id"));
            s.setUserId(rs.getLong("user_id"));
            s.setAnswers(rs.getString("answers"));
            s.setScore(rs.getInt("score"));
            s.setDetail(rs.getString("detail"));
            s.setNeedManual(rs.getInt("need_manual"));
            s.setCreatedAt(rs.getTimestamp("created_at").toLocalDateTime());
            return s;
        }
    };

    public Long save(Submission s) {
        jdbc.update("INSERT INTO t_submission(paper_id, user_id, answers, score, detail, need_manual) VALUES (?, ?, ?, ?, ?, ?)",
                s.getPaperId(), s.getUserId(), s.getAnswers(), s.getScore(), s.getDetail(), s.getNeedManual());
        return jdbc.queryForObject("SELECT id FROM t_submission ORDER BY id DESC LIMIT 1", Long.class);
    }

    public void updateScore(Long id, int score, String detail, int needManual) {
        jdbc.update("UPDATE t_submission SET score = ?, detail = ?, need_manual = ? WHERE id = ?",
                score, detail, needManual, id);
    }

    public List<Submission> findByUserId(Long userId) {
        return jdbc.query("SELECT * FROM t_submission WHERE user_id = ? ORDER BY id DESC", MAPPER, userId);
    }

    public List<Submission> findByPaperId(Long paperId) {
        return jdbc.query("SELECT * FROM t_submission WHERE paper_id = ? ORDER BY id DESC", MAPPER, paperId);
    }

    public List<Submission> findAll() {
        return jdbc.query("SELECT * FROM t_submission ORDER BY id DESC", MAPPER);
    }

    public Optional<Submission> findById(Long id) {
        return jdbc.query("SELECT * FROM t_submission WHERE id = ?", MAPPER, id).stream().findFirst();
    }

    public int count() {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM t_submission", Integer.class);
        return n == null ? 0 : n;
    }

    public double averageScore() {
        Double v = jdbc.queryForObject("SELECT AVG(score) FROM t_submission", Double.class);
        return v == null ? 0 : v;
    }
}