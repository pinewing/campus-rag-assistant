package com.school.rag.repository;

import com.school.rag.model.QaRecord;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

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

    /** 按时间段导出提问记录，带提问人账号。 */
    public List<Map<String, Object>> findLog(LocalDateTime from, LocalDateTime to) {
        return jdbc.query(
                "SELECT r.created_at, COALESCE(u.username, '匿名') AS username, r.question, r.sources "
                        + "FROM t_qa_record r LEFT JOIN t_user u ON u.id = r.user_id "
                        + "WHERE r.created_at >= ? AND r.created_at < ? ORDER BY r.id DESC",
                (rs, i) -> {
                    Map<String, Object> row = new LinkedHashMap<>();
                    row.put("time", rs.getTimestamp("created_at").toLocalDateTime());
                    row.put("username", rs.getString("username"));
                    row.put("question", rs.getString("question"));
                    row.put("sources", rs.getString("sources"));
                    return row;
                },
                Timestamp.valueOf(from), Timestamp.valueOf(to));
    }

    /** 按时间段统计高频问题：同一问法合并计数，返回问题、次数与最近提问时间。 */
    public List<Map<String, Object>> hotBetween(LocalDateTime from, LocalDateTime to, int limit) {
        return jdbc.query(
                "SELECT TRIM(question) AS q, COUNT(*) AS c, MAX(created_at) AS last_at "
                        + "FROM t_qa_record WHERE created_at >= ? AND created_at < ? "
                        + "GROUP BY TRIM(question) ORDER BY c DESC, last_at DESC LIMIT ?",
                (rs, i) -> {
                    Map<String, Object> row = new LinkedHashMap<>();
                    row.put("question", rs.getString("q"));
                    row.put("count", rs.getInt("c"));
                    row.put("lastAt", rs.getTimestamp("last_at").toLocalDateTime());
                    return row;
                },
                Timestamp.valueOf(from), Timestamp.valueOf(to), limit);
    }

    /** 按时间段统计总提问量。 */
    public int countBetween(LocalDateTime from, LocalDateTime to) {
        Integer n = jdbc.queryForObject(
                "SELECT COUNT(*) FROM t_qa_record WHERE created_at >= ? AND created_at < ?",
                Integer.class, Timestamp.valueOf(from), Timestamp.valueOf(to));
        return n == null ? 0 : n;
    }
}
