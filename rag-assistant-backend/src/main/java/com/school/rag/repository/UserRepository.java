package com.school.rag.repository;

import com.school.rag.model.User;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

@Repository
public class UserRepository {

    private final JdbcTemplate jdbc;

    public UserRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    private static final RowMapper<User> MAPPER = new RowMapper<User>() {
        @Override
        public User mapRow(ResultSet rs, int rowNum) throws SQLException {
            User u = new User();
            u.setId(rs.getLong("id"));
            u.setUsername(rs.getString("username"));
            u.setPassword(rs.getString("password"));
            u.setRole(rs.getString("role"));
            int enabled = rs.getInt("enabled");
            u.setEnabled(rs.wasNull() ? 1 : enabled);
            u.setCreatedAt(rs.getTimestamp("created_at").toLocalDateTime());
            return u;
        }
    };

    public Optional<User> findByUsername(String username) {
        return jdbc.query("SELECT * FROM t_user WHERE username = ?", MAPPER, username)
                .stream().findFirst();
    }

    public Optional<User> findById(Long id) {
        return jdbc.query("SELECT * FROM t_user WHERE id = ?", MAPPER, id)
                .stream().findFirst();
    }

    public List<User> findAll() {
        return jdbc.query("SELECT * FROM t_user ORDER BY id", MAPPER);
    }

    public void updateRole(Long id, String role) {
        jdbc.update("UPDATE t_user SET role = ? WHERE id = ?", role, id);
    }

    public void updatePassword(Long id, String password) {
        jdbc.update("UPDATE t_user SET password = ? WHERE id = ?", password, id);
    }

    public void updateEnabled(Long id, int enabled) {
        jdbc.update("UPDATE t_user SET enabled = ? WHERE id = ?", enabled, id);
    }

    public void deleteById(Long id) {
        jdbc.update("DELETE FROM t_user WHERE id = ?", id);
    }

    public int countByRole(String role) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM t_user WHERE role = ?", Integer.class, role);
        return n == null ? 0 : n;
    }

    /** 管理端用户列表：支持按用户名模糊搜索与角色筛选。 */
    public List<User> search(String keyword, String role) {
        StringBuilder sql = new StringBuilder("SELECT * FROM t_user WHERE 1 = 1");
        List<Object> args = new java.util.ArrayList<>();
        if (keyword != null && !keyword.isBlank()) {
            sql.append(" AND username LIKE ?");
            args.add("%" + keyword.trim() + "%");
        }
        if (role != null && !role.isBlank()) {
            sql.append(" AND role = ?");
            args.add(role);
        }
        sql.append(" ORDER BY id");
        return jdbc.query(sql.toString(), MAPPER, args.toArray());
    }

    public Long save(User user) {
        jdbc.update("INSERT INTO t_user(username, password, role) VALUES (?, ?, ?)",
                user.getUsername(), user.getPassword(), user.getRole());
        return jdbc.queryForObject("SELECT id FROM t_user WHERE username = ?", Long.class, user.getUsername());
    }
}
