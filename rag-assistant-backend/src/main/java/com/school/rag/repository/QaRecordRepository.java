package com.school.rag.repository;

import com.school.rag.model.QaRecord;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;

@Repository
public class QaRecordRepository {

    private final JdbcTemplate jdbc;

    public QaRecordRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    private static final RowMapper<QaRecord> MAPPER = new RowMapper<QaRecord>() {
        @Override
        public QaRecord mapRow(ResultSet rs, int rowNum) throws SQLException {
            QaRecord q = new QaRecord();
            q.setId(rs.getLong("id"));
            q.setUserId(rs.getLong("user_id"));
            q.setQuestion(rs.getString("question"));
            q.setAnswer(rs.getString("answer"));
            q.setSources(rs.getString("sources"));
            q.setCreatedAt(rs.getTimestamp("created_at").toLocalDateTime());
            return q;
        }
    };

    public void save(QaRecord record) {
        jdbc.update("INSERT INTO t_qa_record(user_id, question, answer, sources) VALUES (?, ?, ?, ?)",
                record.getUserId(), record.getQuestion(), record.getAnswer(), record.getSources());
    }

    public List<QaRecord> findByUserId(Long userId) {
        return jdbc.query("SELECT * FROM t_qa_record WHERE user_id = ? ORDER BY id DESC", MAPPER, userId);
    }

    public int count() {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM t_qa_record", Integer.class);
        return n == null ? 0 : n;
    }

    public List<QaRecord> findRecent(int limit) {
        return jdbc.query("SELECT * FROM t_qa_record ORDER BY id DESC LIMIT ?", MAPPER, limit);
    }
}
