package com.school.rag.doc;

import com.school.rag.common.BusinessException;
import com.school.rag.model.Chunk;
import com.school.rag.model.Doc;
import com.school.rag.repository.ChunkRepository;
import com.school.rag.repository.DocRepository;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

@Service
public class DocService {

    private final DocRepository docRepository;
    private final ChunkRepository chunkRepository;

    @Value("${rag.chunk-size:300}")
    private int chunkSize;

    @Value("${rag.chunk-overlap:50}")
    private int chunkOverlap;

    public DocService(DocRepository docRepository, ChunkRepository chunkRepository) {
        this.docRepository = docRepository;
        this.chunkRepository = chunkRepository;
    }

    /** 上传文档：解析文本 → 切片 → 入库。 */
    public Doc upload(MultipartFile file, String title, String username) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException("请选择要上传的文件");
        }
        String fileName = file.getOriginalFilename();
        String text = extractText(file, fileName);
        if (text.isBlank()) {
            throw new BusinessException("未能从文件中提取到文本内容");
        }

        Doc doc = new Doc();
        doc.setTitle(title == null || title.isBlank() ? fileName : title);
        doc.setFileName(fileName);
        doc.setUploadUser(username);
        doc.setStatus("pending");
        Long docId = docRepository.save(doc);

        List<String> chunks = splitChunks(text);
        for (int i = 0; i < chunks.size(); i++) {
            chunkRepository.save(docId, i, chunks.get(i));
        }
        return docRepository.findById(docId).orElseThrow(() -> new BusinessException("文档保存失败"));
    }

    public List<Doc> listDocs() {
        return docRepository.findAll();
    }

    public List<Chunk> listChunks(Long docId) {
        return chunkRepository.findByDocId(docId);
    }

    /** 导入系统预置课程资料：直接置为已审核通过（approved），不进入待审核队列。 */
    public Doc importPreset(String title, String fileName, String text) {
        if (text == null || text.isBlank()) {
            throw new BusinessException("预置资料内容为空：" + fileName);
        }
        Doc doc = new Doc();
        doc.setTitle(title == null || title.isBlank() ? fileName : title);
        doc.setFileName(fileName);
        doc.setUploadUser("system");
        doc.setStatus("approved");
        Long docId = docRepository.save(doc);

        List<String> chunks = splitChunks(text);
        for (int i = 0; i < chunks.size(); i++) {
            chunkRepository.save(docId, i, chunks.get(i));
        }
        return docRepository.findById(docId).orElseThrow(() -> new BusinessException("预置资料保存失败"));
    }

    /** 按扩展名抽取文本；核心版支持 txt/md/pdf。 */
    private String extractText(MultipartFile file, String fileName) {
        String ext = extension(fileName).toLowerCase(Locale.ROOT);
        try (InputStream in = file.getInputStream()) {
            if ("pdf".equals(ext)) {
                try (PDDocument pdf = PDDocument.load(in)) {
                    return new PDFTextStripper().getText(pdf);
                }
            } else if ("txt".equals(ext) || "md".equals(ext) || "csv".equals(ext)) {
                return new String(in.readAllBytes(), StandardCharsets.UTF_8);
            } else {
                throw new BusinessException("暂不支持该文件格式（支持 txt、md、pdf）");
            }
        } catch (BusinessException e) {
            throw e;
        } catch (IOException e) {
            throw new BusinessException("文件读取失败：" + e.getMessage());
        }
    }

    /** 按句子边界切片：每片在句末标点结束、下一片从完整句子开头，避免把句子切成半句。 */
    private List<String> splitChunks(String text) {
        List<String> chunks = new ArrayList<>();
        String t = text.replaceAll("\r\n", "\n").trim();
        if (t.isEmpty()) {
            return chunks;
        }
        int start = 0;
        while (start < t.length()) {
            int end = Math.min(start + chunkSize, t.length());
            if (end < t.length()) {
                int cut = lastSentenceEnd(t, start + Math.max(1, chunkSize / 2), end);
                if (cut > start) {
                    end = cut;
                } else {
                    int next = nextSentenceEnd(t, end);
                    if (next > end) {
                        end = next;
                    }
                }
            }
            if (end <= start) {
                end = Math.min(start + chunkSize, t.length());
            }
            String piece = t.substring(start, end).trim();
            if (!piece.isEmpty()) {
                chunks.add(piece);
            }
            start = end;
            while (start < t.length() && Character.isWhitespace(t.charAt(start))) {
                start++;
            }
        }
        return chunks;
    }

    /** 在 [from, to) 内从后往前找最后一个句末标点，返回其后的位置；找不到返回 -1。 */
    private int lastSentenceEnd(String t, int from, int to) {
        int stop = Math.min(to, t.length());
        for (int i = stop - 1; i >= Math.max(from, 0); i--) {
            if (isSentenceEnd(t.charAt(i))) {
                return i + 1;
            }
        }
        return -1;
    }

    /** 从 from 起往后找第一个句末标点，返回其后的位置；找不到返回 -1。 */
    private int nextSentenceEnd(String t, int from) {
        for (int i = Math.max(from, 0); i < t.length(); i++) {
            if (isSentenceEnd(t.charAt(i))) {
                return i + 1;
            }
        }
        return -1;
    }

    private boolean isSentenceEnd(char c) {
        // 分号常用于句内列举，不作为切片边界，避免把一句话拆成两片
        return c == '。' || c == '！' || c == '？' || c == '\n';
    }

    private String extension(String fileName) {
        if (fileName == null || !fileName.contains(".")) {
            return "";
        }
        return fileName.substring(fileName.lastIndexOf('.') + 1);
    }
}
