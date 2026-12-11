package com.school.rag.repository;

import com.school.rag.model.CampusFaq;
import com.school.rag.model.Ticket;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

@Repository
public class CampusRepository {

    private final JdbcTemplate jdbc;

    public CampusRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    private static final RowMapper<CampusFaq> FAQ_MAPPER = new RowMapper<CampusFaq>() {
        @Override
        public CampusFaq mapRow(ResultSet rs, int rowNum) throws SQLException {
            CampusFaq f = new CampusFaq();
            f.setId(rs.getLong("id"));
            f.setCategory(rs.getString("category"));
            f.setQuestion(rs.getString("question"));
            f.setAnswer(rs.getString("answer"));
            f.setKeywords(rs.getString("keywords"));
            return f;
        }
    };

    private static final RowMapper<Ticket> TICKET_MAPPER = new RowMapper<Ticket>() {
        @Override
        public Ticket mapRow(ResultSet rs, int rowNum) throws SQLException {
            Ticket t = new Ticket();
            t.setId(rs.getLong("id"));
            t.setUserId(rs.getLong("user_id"));
            t.setCategory(rs.getString("category"));
            t.setContent(rs.getString("content"));
            t.setStatus(rs.getString("status"));
            t.setReply(rs.getString("reply"));
            t.setCreatedAt(rs.getTimestamp("created_at").toLocalDateTime());
            t.setUpdatedAt(rs.getTimestamp("updated_at").toLocalDateTime());
            return t;
        }
    };

    public List<CampusFaq> findFaqs() {
        return jdbc.query("SELECT * FROM t_campus_faq ORDER BY category, id", FAQ_MAPPER);
    }

    public List<String> findCategories() {
        return jdbc.queryForList("SELECT DISTINCT category FROM t_campus_faq ORDER BY category", String.class);
    }

    public int faqCount() {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM t_campus_faq", Integer.class);
        return n == null ? 0 : n;
    }

    public void saveFaq(CampusFaq f) {
        jdbc.update("INSERT INTO t_campus_faq(category, question, answer, keywords) VALUES (?, ?, ?, ?)",
                f.getCategory(), f.getQuestion(), f.getAnswer(), f.getKeywords());
    }

    public Long saveTicket(Ticket t) {
        jdbc.update("INSERT INTO t_ticket(user_id, category, content, status) VALUES (?, ?, ?, ?)",
                t.getUserId(), t.getCategory(), t.getContent(), t.getStatus());
        return jdbc.queryForObject("SELECT id FROM t_ticket ORDER BY id DESC LIMIT 1", Long.class);
    }

    public List<Ticket> findTicketsByUser(Long userId) {
        return jdbc.query("SELECT * FROM t_ticket WHERE user_id = ? ORDER BY id DESC", TICKET_MAPPER, userId);
    }

    public List<Ticket> findAllTickets() {
        return jdbc.query("SELECT * FROM t_ticket ORDER BY id DESC", TICKET_MAPPER);
    }

    public Optional<Ticket> findTicket(Long id) {
        return jdbc.query("SELECT * FROM t_ticket WHERE id = ?", TICKET_MAPPER, id).stream().findFirst();
    }

    public void updateTicket(Long id, String status, String reply) {
        jdbc.update("UPDATE t_ticket SET status = ?, reply = ?, updated_at = CURRENT_TIMESTAMP WHERE id = ?",
                status, reply, id);
    }
}