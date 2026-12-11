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

        List<Chunk> chunks = splitChunks(text);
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

        List<Chunk> chunks = splitChunks(text);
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

    /** 按句子边界切片：每片在句末标点结束、下一片从完整句子开头，避免把句子切成半句。
     *  同时记录该片所属的小节标题与行号范围，供答案定位出处。 */
    private List<Chunk> splitChunks(String text) {
        List<Chunk> chunks = new ArrayList<>();
        String t = text.replaceAll("\r\n", "\n").trim();
        if (t.isEmpty()) {
            return chunks;
        }
        List<int[]> lineStarts = new ArrayList<>();
        lineStarts.add(new int[] { 0, 1 });
        for (int i = 0; i < t.length(); i++) {
            if (t.charAt(i) == '\n') {
                lineStarts.add(new int[] { i + 1, lineStarts.size() + 1 });
            }
        }
        List<int[]> headings = findHeadings(t, lineStarts);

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
            // 有段落空行时优先在段落边界切片：问答对、条目式资料不会被拦腰截断
            int para = t.indexOf("\n\n", start);
            if (para > start + 20 && para < end) {
                end = para;
            }
            String piece = t.substring(start, end).trim();
            if (!piece.isEmpty()) {
                Chunk chunk = new Chunk();
                chunk.setContent(piece);
                chunk.setSection(sectionAt(t, lineStarts, headings, start));
                chunk.setLineStart(lineOf(lineStarts, start));
                chunk.setLineEnd(lineOf(lineStarts, Math.max(start, end - 1)));
                chunks.add(chunk);
            }
            start = end;
            while (start < t.length() && Character.isWhitespace(t.charAt(start))) {
                start++;
            }
        }
        return chunks;
    }

    /** 找出可作为小节的标题行：Markdown # 标题、第 X 章/节、一、二、 编号行。 */
    private List<int[]> findHeadings(String t, List<int[]> lineStarts) {
        List<int[]> headings = new ArrayList<>();
        for (int[] ls : lineStarts) {
            int from = ls[0];
            int to = t.indexOf('\n', from);
            if (to < 0) {
                to = t.length();
            }
            String line = t.substring(from, to).trim();
            if (line.isEmpty() || line.length() > 40) {
                continue;
            }
            String clean = line.replaceAll("^#+\\s*", "").trim();
            boolean isHeading = line.startsWith("#")
                    || clean.matches("^第[一二三四五六七八九十百零\\d]+[章节讲篇部分].*")
                    || clean.matches("^[一二三四五六七八九十]{1,3}、.*")
                    || clean.matches("^[一-龥]{2,8}[：:]$");
            // 题干、选项等以阿拉伯数字编号的行不算小节标题
            if (isHeading && clean.matches("^\\d+\\s*[.、].*")) {
                isHeading = false;
            }
            if (isHeading) {
                headings.add(new int[] { from, clean.length() > 40 ? 40 : clean.length() });
            }
        }
        return headings;
    }

    /** 取起始位置之前最近的一个标题作为该片所属小节。 */
    private String sectionAt(String t, List<int[]> lineStarts, List<int[]> headings, int pos) {
        int[] best = null;
        for (int[] h : headings) {
            if (h[0] <= pos) {
                best = h;
            } else {
                break;
            }
        }
        if (best == null) {
            return "正文";
        }
        int to = t.indexOf('\n', best[0]);
        if (to < 0) {
            to = t.length();
        }
        return t.substring(best[0], to).replaceAll("^#+\\s*", "").trim();
    }

    /** 字符位置对应的行号（从 1 开始）。 */
    private int lineOf(List<int[]> lineStarts, int pos) {
        int line = 1;
        for (int[] ls : lineStarts) {
            if (ls[0] <= pos) {
                line = ls[1];
            } else {
                break;
            }
        }
        return line;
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
