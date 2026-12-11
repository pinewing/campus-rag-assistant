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

    /** 保存并返回生成的记录 id，供前端对这条回答打好评/差评、转人工。 */
    public Long saveReturningId(QaRecord record) {
        org.springframework.jdbc.support.KeyHolder keys =
                new org.springframework.jdbc.support.GeneratedKeyHolder();
        jdbc.update(connection -> {
            java.sql.PreparedStatement ps = connection.prepareStatement(
                    "INSERT INTO t_qa_record(user_id, question, answer, sources) VALUES (?, ?, ?, ?)",
                    new String[] { "id" });
            ps.setObject(1, record.getUserId());
            ps.setString(2, record.getQuestion());
            ps.setString(3, record.getAnswer());
            ps.setString(4, record.getSources());
            return ps;
        }, keys);
        Number key = keys.getKey();
        return key == null ? null : key.longValue();
    }

    /** 学生评价：rating 1 = 有用，-1 = 没用。 */
    public boolean updateFeedback(Long id, Long userId, int rating, String comment) {
        return jdbc.update("UPDATE t_qa_record SET rating = ?, feedback = ? WHERE id = ? AND user_id = ?",
                rating, comment, id, userId) > 0;
    }

    /** 转人工：标记该条回答需要老师接手。 */
    public boolean markHandoff(Long id, Long userId, String reason) {
        return jdbc.update("UPDATE t_qa_record SET handoff = 1, handoff_reason = ? WHERE id = ? AND user_id = ?",
                reason, id, userId) > 0;
    }

    /** 数据看板四项基础指标 + 满意度。 */
    public Map<String, Object> metrics(LocalDateTime from, LocalDateTime to) {
        return jdbc.queryForObject(
                "SELECT COUNT(*) AS total, COUNT(DISTINCT TRIM(question)) AS distinct_q, "
                        + "COALESCE(SUM(CASE WHEN handoff = 1 THEN 1 ELSE 0 END), 0) AS handoff, "
                        + "COALESCE(SUM(CASE WHEN rating = -1 THEN 1 ELSE 0 END), 0) AS bad, "
                        + "COALESCE(SUM(CASE WHEN rating = 1 THEN 1 ELSE 0 END), 0) AS good "
                        + "FROM t_qa_record WHERE created_at >= ? AND created_at < ?",
                (rs, i) -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("total", rs.getInt("total"));
                    m.put("distinct", rs.getInt("distinct_q"));
                    m.put("handoff", rs.getInt("handoff"));
                    m.put("bad", rs.getInt("bad"));
                    m.put("good", rs.getInt("good"));
                    return m;
                },
                Timestamp.valueOf(from), Timestamp.valueOf(to));
    }

    /** 待抽检对话：优先差评与转人工，其次随机，已抽过的不再出现。 */
    public List<Map<String, Object>> sampleCandidates(LocalDateTime from, LocalDateTime to, int limit) {
        return jdbc.query(
                "SELECT r.id, r.question, r.answer, r.sources, r.rating, r.handoff, r.created_at, "
                        + "COALESCE(u.username, '匿名') AS username "
                        + "FROM t_qa_record r LEFT JOIN t_user u ON u.id = r.user_id "
                        + "WHERE r.created_at >= ? AND r.created_at < ? "
                        + "AND r.id NOT IN (SELECT qa_id FROM t_review_sample) "
                        + "ORDER BY CASE WHEN r.rating = -1 THEN 0 WHEN r.handoff = 1 THEN 1 ELSE 2 END, RAND() "
                        + "LIMIT ?",
                (rs, i) -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("qaId", rs.getLong("id"));
                    m.put("question", rs.getString("question"));
                    m.put("answer", rs.getString("answer"));
                    m.put("sources", rs.getString("sources"));
                    m.put("rating", rs.getInt("rating"));
                    m.put("handoff", rs.getInt("handoff"));
                    m.put("username", rs.getString("username"));
                    m.put("time", rs.getTimestamp("created_at").toLocalDateTime());
                    return m;
                },
                Timestamp.valueOf(from), Timestamp.valueOf(to), limit);
    }

    public void saveReview(Long qaId, String reviewer, String verdict, String note) {
        jdbc.update("INSERT INTO t_review_sample(qa_id, reviewer, verdict, note) VALUES (?, ?, ?, ?)",
                qaId, reviewer, verdict, note);
    }

    /** 抽检统计：total 抽检条数，accurate 判定准确的条数。 */
    public Map<String, Object> reviewStats(LocalDateTime from, LocalDateTime to) {
        return jdbc.queryForObject(
                "SELECT COUNT(*) AS total, "
                        + "COALESCE(SUM(CASE WHEN verdict = 'accurate' THEN 1 ELSE 0 END), 0) AS accurate "
                        + "FROM t_review_sample WHERE created_at >= ? AND created_at < ?",
                (rs, i) -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("total", rs.getInt("total"));
                    m.put("accurate", rs.getInt("accurate"));
                    return m;
                },
                Timestamp.valueOf(from), Timestamp.valueOf(to));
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

    /** 管理端问答审计：关键词模糊匹配问题或回答，带提问人与评价状态。 */
    public List<Map<String, Object>> searchForAdmin(String keyword, int limit) {
        StringBuilder sql = new StringBuilder(
                "SELECT r.id, r.question, r.answer, r.sources, r.rating, r.feedback, r.handoff, r.created_at, "
                        + "COALESCE(u.username, '匿名') AS username "
                        + "FROM t_qa_record r LEFT JOIN t_user u ON u.id = r.user_id WHERE 1 = 1");
        java.util.List<Object> args = new java.util.ArrayList<>();
        if (keyword != null && !keyword.isBlank()) {
            sql.append(" AND (r.question LIKE ? OR r.answer LIKE ?)");
            String like = "%" + keyword.trim() + "%";
            args.add(like);
            args.add(like);
        }
        sql.append(" ORDER BY r.id DESC LIMIT ?");
        args.add(limit);
        return jdbc.query(sql.toString(), (rs, i) -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", rs.getLong("id"));
            m.put("username", rs.getString("username"));
            m.put("question", rs.getString("question"));
            m.put("answer", rs.getString("answer"));
            m.put("sources", rs.getString("sources"));
            m.put("rating", rs.getInt("rating"));
            m.put("feedback", rs.getString("feedback"));
            m.put("handoff", rs.getInt("handoff"));
            m.put("createdAt", rs.getTimestamp("created_at").toLocalDateTime());
            return m;
        }, args.toArray());
    }

    /** 按时间段统计总提问量。 */
    public int countBetween(LocalDateTime from, LocalDateTime to) {
        Integer n = jdbc.queryForObject(
                "SELECT COUNT(*) FROM t_qa_record WHERE created_at >= ? AND created_at < ?",
                Integer.class, Timestamp.valueOf(from), Timestamp.valueOf(to));
        return n == null ? 0 : n;
    }
}
