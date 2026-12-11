package com.school.rag.repository;

import com.school.rag.model.Chunk;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;

@Repository
public class ChunkRepository {

    private final JdbcTemplate jdbc;

    public ChunkRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    private static final RowMapper<Chunk> MAPPER = new RowMapper<Chunk>() {
        @Override
        public Chunk mapRow(ResultSet rs, int rowNum) throws SQLException {
            Chunk c = new Chunk();
            c.setId(rs.getLong("id"));
            c.setDocId(rs.getLong("doc_id"));
            c.setChunkIndex(rs.getInt("chunk_index"));
            c.setContent(rs.getString("content"));
            c.setSection(rs.getString("section"));
            int ls = rs.getInt("line_start");
            c.setLineStart(rs.wasNull() ? null : ls);
            int le = rs.getInt("line_end");
            c.setLineEnd(rs.wasNull() ? null : le);
            return c;
        }
    };

    public void save(Long docId, Integer index, Chunk chunk) {
        jdbc.update("INSERT INTO t_chunk(doc_id, chunk_index, content, section, line_start, line_end) VALUES (?, ?, ?, ?, ?, ?)",
                docId, index, chunk.getContent(), chunk.getSection(), chunk.getLineStart(), chunk.getLineEnd());
    }

    public List<Chunk> findByDocId(Long docId) {
        return jdbc.query("SELECT * FROM t_chunk WHERE doc_id = ? ORDER BY chunk_index", MAPPER, docId);
    }

    public void deleteByDocId(Long docId) {
        jdbc.update("DELETE FROM t_chunk WHERE doc_id = ?", docId);
    }

    public List<Chunk> findAll() {
        return jdbc.query("SELECT * FROM t_chunk ORDER BY id", MAPPER);
    }

    public int count() {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM t_chunk", Integer.class);
        return n == null ? 0 : n;
    }
}
