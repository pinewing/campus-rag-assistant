package com.school.rag.repository;

import com.school.rag.model.Question;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

@Repository
public class QuestionRepository {

    private final JdbcTemplate jdbc;

    public QuestionRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    private static final RowMapper<Question> MAPPER = new RowMapper<Question>() {
        @Override
        public Question mapRow(ResultSet rs, int rowNum) throws SQLException {
            Question q = new Question();
            q.setId(rs.getLong("id"));
            q.setSubject(rs.getString("subject"));
            q.setKnowledge(rs.getString("knowledge"));
            q.setDifficulty(rs.getString("difficulty"));
            q.setType(rs.getString("type"));
            q.setStem(rs.getString("stem"));
            q.setOptions(rs.getString("options"));
            q.setAnswer(rs.getString("answer"));
            q.setAnalysis(rs.getString("analysis"));
            q.setKeywords(rs.getString("keywords"));
            return q;
        }
    };

    public List<Question> findAll() {
        return jdbc.query("SELECT * FROM t_question ORDER BY id", MAPPER);
    }

    public List<Question> findBySubject(String subject) {
        return jdbc.query("SELECT * FROM t_question WHERE subject = ? ORDER BY id", MAPPER, subject);
    }

    public List<Question> findByKnowledge(String knowledge) {
        return jdbc.query("SELECT * FROM t_question WHERE knowledge LIKE ? ORDER BY id", MAPPER, "%" + knowledge + "%");
    }

    public Optional<Question> findById(Long id) {
        return jdbc.query("SELECT * FROM t_question WHERE id = ?", MAPPER, id).stream().findFirst();
    }

    public List<Question> findByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return java.util.Collections.emptyList();
        }
        String placeholders = String.join(",", java.util.Collections.nCopies(ids.size(), "?"));
        return jdbc.query("SELECT * FROM t_question WHERE id IN (" + placeholders + ") ORDER BY id",
                MAPPER, ids.toArray());
    }

    public Long save(Question q) {
        jdbc.update("INSERT INTO t_question(subject, knowledge, difficulty, type, stem, options, answer, analysis, keywords) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)",
                q.getSubject(), q.getKnowledge(), q.getDifficulty(), q.getType(), q.getStem(),
                q.getOptions(), q.getAnswer(), q.getAnalysis(), q.getKeywords());
        return jdbc.queryForObject("SELECT id FROM t_question ORDER BY id DESC LIMIT 1", Long.class);
    }

    public int count() {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM t_question", Integer.class);
        return n == null ? 0 : n;
    }
}