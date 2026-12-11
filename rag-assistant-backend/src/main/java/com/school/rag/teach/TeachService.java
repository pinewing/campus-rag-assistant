package com.school.rag.teach;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.school.rag.common.BusinessException;
import com.school.rag.model.Chunk;
import com.school.rag.model.Doc;
import com.school.rag.model.Paper;
import com.school.rag.model.Question;
import com.school.rag.model.Submission;
import com.school.rag.model.User;
import com.school.rag.rag.EmbeddingClient;
import com.school.rag.rag.VectorStore;
import com.school.rag.repository.ChunkRepository;
import com.school.rag.repository.DocRepository;
import com.school.rag.repository.PaperRepository;
import com.school.rag.repository.QaRecordRepository;
import com.school.rag.repository.QuestionRepository;
import com.school.rag.repository.SubmissionRepository;
import com.school.rag.repository.UserRepository;
import org.springframework.stereotype.Service;

import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 教师工作台：教案/课件/大纲生成、题库管理、自动组卷、批阅与班级数据分析。
 * 生成结果为基于课程资料的结构化模板，离线可用；不调用远程模型。
 */
@Service
public class TeachService {

    private final QuestionRepository questionRepository;
    private final PaperRepository paperRepository;
    private final SubmissionRepository submissionRepository;
    private final QaRecordRepository qaRecordRepository;
    private final UserRepository userRepository;
    private final DocRepository docRepository;
    private final ChunkRepository chunkRepository;
    private final EmbeddingClient embeddingClient;
    private final VectorStore vectorStore;
    private final ObjectMapper objectMapper;

    public TeachService(QuestionRepository questionRepository,
                        PaperRepository paperRepository,
                        SubmissionRepository submissionRepository,
                        QaRecordRepository qaRecordRepository,
                        UserRepository userRepository,
                        DocRepository docRepository,
                        ChunkRepository chunkRepository,
                        EmbeddingClient embeddingClient,
                        VectorStore vectorStore,
                        ObjectMapper objectMapper) {
        this.questionRepository = questionRepository;
        this.paperRepository = paperRepository;
        this.submissionRepository = submissionRepository;
        this.qaRecordRepository = qaRecordRepository;
        this.userRepository = userRepository;
        this.docRepository = docRepository;
        this.chunkRepository = chunkRepository;
        this.embeddingClient = embeddingClient;
        this.vectorStore = vectorStore;
        this.objectMapper = objectMapper;
    }

    /** 生成教案：教学目标、重难点、教学过程、板书与作业。 */
    public Map<String, Object> lessonPlan(String subject, String topic, int minutes) {
        if (topic == null || topic.isBlank()) {
            throw new BusinessException("请填写课题");
        }
        int duration = minutes <= 0 ? 45 : minutes;
        List<String> material = relatedPoints(subject, topic);

        Map<String, Object> plan = new LinkedHashMap<>();
        plan.put("subject", subject);
        plan.put("topic", topic);
        plan.put("duration", duration);

        List<String> goals = new ArrayList<>();
        goals.add("能用自己的话说明「" + topic + "」的基本概念与作用");
        goals.add("能区分「" + topic + "」与相近知识点的差异，并说明适用场景");
        goals.add("能在题目情境中正确应用「" + topic + "」解决问题");
        plan.put("goals", goals);

        plan.put("keyPoints", material.isEmpty() ? List.of(topic + " 的核心定义与基本特征") : material.subList(0, Math.min(3, material.size())));
        plan.put("difficultPoints", List.of(
                "「" + topic + "」易混概念的辨析",
                "把定义迁移到具体题目情境中"));

        List<Map<String, Object>> process = new ArrayList<>();
        process.add(stage("导入（5 分钟）", "用 1 个生活或工程实例引出问题，让学生先说直觉答案，暴露前概念。"));
        process.add(stage("概念讲解（" + Math.round(duration * 0.3) + " 分钟）",
                material.isEmpty()
                        ? "板书「" + topic + "」定义，逐条讲解特征，强调限定条件。"
                        : "结合资料要点讲解：" + String.join("；", material.subList(0, Math.min(3, material.size())))));
        process.add(stage("例题精讲（" + Math.round(duration * 0.25) + " 分钟）", "选 1 道典型题，先让学生独立做 2 分钟，再对比讲解思路与常见错误。"));
        process.add(stage("分层练习（" + Math.round(duration * 0.2) + " 分钟）", "基础组做概念判断题，提高组做情境应用题；教师巡视记录典型错误。"));
        process.add(stage("小结与作业（5 分钟）", "请学生用一句话总结，教师补充易错点，布置分层作业。"));
        plan.put("process", process);

        plan.put("board", List.of(topic, "1. 定义与特征", "2. 与相近概念的区别", "3. 典型应用与易错点"));
        plan.put("homework", List.of(
                "基础：整理本节课概念图，标注 3 个易错点",
                "提高：完成 2 道情境应用题并写出解题依据"));
        plan.put("note", "本教案由课程资料与教学模板自动生成，可直接编辑后使用。");
        return plan;
    }

    /** 生成课程教学大纲：按周次展开。 */
    public Map<String, Object> syllabus(String course, int weeks) {
        if (course == null || course.isBlank()) {
            throw new BusinessException("请填写课程名称");
        }
        int n = weeks <= 0 ? 16 : weeks;
        List<String> headings = courseHeadings(course);
        if (headings.isEmpty()) {
            headings = List.of("课程导论", "核心概念", "基本原理", "典型方法", "综合应用", "复习与考核");
        }
        List<Map<String, Object>> rows = new ArrayList<>();
        for (int i = 1; i <= n; i++) {
            String topic = headings.get((i - 1) % headings.size());
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("week", i);
            row.put("topic", topic);
            row.put("content", i % 4 == 0 ? topic + " 综合练习与阶段测验" : topic + " 概念、原理与例题");
            row.put("homework", i % 2 == 0 ? "配套习题 " + (i / 2 + 2) + " 题" : "课堂笔记整理 + 概念图");
            rows.add(row);
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("course", course);
        result.put("weeks", n);
        result.put("assessment", "平时 30%（作业与课堂表现）+ 阶段测验 20% + 期末 50%");
        result.put("rows", rows);
        return result;
    }

    /** 生成课件大纲（每页标题 + 要点）。 */
    public Map<String, Object> courseware(String subject, String topic) {
        if (topic == null || topic.isBlank()) {
            throw new BusinessException("请填写课件主题");
        }
        List<String> points = relatedPoints(subject, topic);
        List<Map<String, Object>> slides = new ArrayList<>();
        slides.add(slide(topic, List.of("课程：" + (subject == null ? "" : subject), "主讲：教师", "课时：1 学时")));
        slides.add(slide("学习目标", List.of("理解核心概念", "掌握关键区别", "能完成典型题目")));
        slides.add(slide("概念引入", List.of("从一个真实问题出发", "先猜后讲，暴露前概念")));
        slides.add(slide("核心内容", points.isEmpty() ? List.of("定义与特征", "原理与流程") : points));
        slides.add(slide("例题演示", List.of("例题 1：概念辨析", "例题 2：情境应用", "讲解易错选项")));
        slides.add(slide("课堂练习", List.of("基础题 2 道", "提高题 1 道", "当堂订正")));
        slides.add(slide("小结", List.of("回扣学习目标", "强调 3 个易错点", "布置分层作业")));

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("subject", subject);
        result.put("topic", topic);
        result.put("slides", slides);
        result.put("note", "课件大纲由课程资料自动组织，可导出后套用模板美化。");
        return result;
    }

    /** 自动组卷：按学科、难度与题型数量抽题，总分 100。 */
    public Map<String, Object> createPaper(String title, String subject, String difficulty,
                                           int singleCount, int judgeCount, int shortCount, String createdBy) {
        List<Question> all = subject == null || subject.isBlank()
                ? questionRepository.findAll()
                : questionRepository.findBySubject(subject);
        List<Question> pool = all;
        if (difficulty != null && !difficulty.isBlank() && !"mixed".equals(difficulty)) {
            List<Question> matched = all.stream()
                    .filter(q -> difficulty.equals(q.getDifficulty()))
                    .collect(Collectors.toList());
            // 指定难度的题不够时，用同学科的其它题目补齐，避免组卷过短
            List<Question> rest = new ArrayList<>(all);
            rest.removeAll(matched);
            matched.addAll(rest);
            pool = matched;
        }
        if (pool.isEmpty()) {
            throw new BusinessException("题库中没有符合条件的题目，请先在题库中补充");
        }
        List<Question> picked = new ArrayList<>();
        picked.addAll(pick(pool, "single", singleCount));
        picked.addAll(pick(pool, "judge", judgeCount));
        picked.addAll(pick(pool, "short", shortCount));
        if (picked.isEmpty()) {
            throw new BusinessException("组卷数量为 0，请至少选择一种题型");
        }
        if (picked.size() < singleCount + judgeCount + shortCount) {
            // 题量不足时按实际可得题目组卷
        }

        Paper paper = new Paper();
        paper.setTitle(title == null || title.isBlank() ? "自动组卷-" + System.currentTimeMillis() : title);
        paper.setSubject(subject);
        paper.setTotalScore(100);
        paper.setQuestionIds(picked.stream().map(q -> String.valueOf(q.getId())).collect(Collectors.joining(",")));
        paper.setCreatedBy(createdBy);
        Long id = paperRepository.save(paper);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("paperId", id);
        result.put("title", paper.getTitle());
        result.put("totalScore", 100);
        result.put("questionCount", picked.size());
        result.put("questions", picked);
        return result;
    }

    public List<Paper> listPapers() {
        return paperRepository.findAll();
    }

    public Map<String, Object> paperDetail(Long id) {
        Paper paper = paperRepository.findById(id).orElseThrow(() -> new BusinessException("试卷不存在"));
        List<Long> ids = new ArrayList<>();
        for (String s : paper.getQuestionIds().split(",")) {
            if (!s.isBlank()) {
                ids.add(Long.valueOf(s.trim()));
            }
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("paper", paper);
        result.put("questions", questionRepository.findByIds(ids));
        return result;
    }

    public List<Question> listQuestions(String subject) {
        return subject == null || subject.isBlank() ? questionRepository.findAll() : questionRepository.findBySubject(subject);
    }

    public Question addQuestion(Question q) {
        if (q.getStem() == null || q.getStem().isBlank() || q.getAnswer() == null || q.getAnswer().isBlank()) {
            throw new BusinessException("题干与答案不能为空");
        }
        if (q.getType() == null || q.getType().isBlank()) {
            q.setType("single");
        }
        if (q.getDifficulty() == null || q.getDifficulty().isBlank()) {
            q.setDifficulty("easy");
        }
        Long id = questionRepository.save(q);
        q.setId(id);
        return q;
    }

    public List<Map<String, Object>> paperSubmissions(Long paperId) {
        List<Submission> list = submissionRepository.findByPaperId(paperId);
        List<Map<String, Object>> result = new ArrayList<>();
        for (Submission s : list) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", s.getId());
            m.put("userId", s.getUserId());
            m.put("username", userRepository.findById(s.getUserId()).map(User::getUsername).orElse("-"));
            m.put("score", s.getScore());
            m.put("needManual", s.getNeedManual());
            m.put("createdAt", s.getCreatedAt() == null ? "" : s.getCreatedAt().toString());
            result.add(m);
        }
        return result;
    }

    /** 教师确认/調整分数：可传 {questionId: score} 覆盖机器评分。 */
    public Map<String, Object> confirmGrade(Long submissionId, Map<String, Integer> overrides) {
        Submission s = submissionRepository.findById(submissionId)
                .orElseThrow(() -> new BusinessException("作答记录不存在"));
        List<Map<String, Object>> detail = parseDetail(s.getDetail());
        int total = 0;
        for (Map<String, Object> item : detail) {
            String qid = String.valueOf(item.get("questionId"));
            int score = item.get("score") == null ? 0 : ((Number) item.get("score")).intValue();
            int max = item.get("maxScore") == null ? 0 : ((Number) item.get("maxScore")).intValue();
            if (overrides != null && overrides.containsKey(qid)) {
                score = Math.max(0, Math.min(max, overrides.get(qid)));
                item.put("score", score);
                item.put("teacherAdjusted", true);
            }
            total += score;
        }
        submissionRepository.updateScore(submissionId, total, writeJson(detail), 0);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("submissionId", submissionId);
        result.put("score", total);
        result.put("detail", detail);
        return result;
    }

    /** 班级/平台学习数据：提问量、练习量、正确率、薄弱知识点。 */
    public Map<String, Object> classStats() {
        List<User> users = userRepository.findAll();
        long studentCount = users.stream().filter(u -> "student".equals(u.getRole())).count();
        int qaCount = qaRecordRepository.count();
        List<Submission> submissions = submissionRepository.findAll();

        int totalQuestions = 0;
        int totalCorrect = 0;
        int manualPending = 0;
        Map<String, int[]> subjectStat = new LinkedHashMap<>();
        Map<String, int[]> knowledgeStat = new LinkedHashMap<>();

        for (Submission s : submissions) {
            if (s.getNeedManual() != null && s.getNeedManual() > 0) {
                manualPending++;
            }
            for (Map<String, Object> item : parseDetail(s.getDetail())) {
                totalQuestions++;
                boolean correct = Boolean.TRUE.equals(item.get("correct"));
                if (correct) {
                    totalCorrect++;
                }
                String subject = String.valueOf(item.getOrDefault("subject", "未分类"));
                String knowledge = String.valueOf(item.getOrDefault("knowledge", "未分类"));
                subjectStat.computeIfAbsent(subject, k -> new int[2]);
                subjectStat.get(subject)[0]++;
                if (correct) {
                    subjectStat.get(subject)[1]++;
                }
                knowledgeStat.computeIfAbsent(knowledge, k -> new int[2]);
                knowledgeStat.get(knowledge)[0]++;
                if (correct) {
                    knowledgeStat.get(knowledge)[1]++;
                }
            }
        }

        List<Map<String, Object>> weak = new ArrayList<>();
        for (Map.Entry<String, int[]> e : knowledgeStat.entrySet()) {
            double acc = e.getValue()[0] == 0 ? 0 : (double) e.getValue()[1] / e.getValue()[0];
            if (acc < 0.8) {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("knowledge", e.getKey());
                m.put("total", e.getValue()[0]);
                m.put("accuracy", Math.round(acc * 1000) / 10.0);
                weak.add(m);
            }
        }
        weak.sort((a, b) -> Double.compare((Double) a.get("accuracy"), (Double) b.get("accuracy")));

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("studentCount", studentCount);
        result.put("qaCount", qaCount);
        result.put("submissionCount", submissions.size());
        result.put("questionCount", totalQuestions);
        result.put("accuracy", totalQuestions == 0 ? 0 : Math.round(totalCorrect * 1000.0 / totalQuestions) / 10.0);
        result.put("avgScore", submissions.isEmpty() ? 0 : Math.round(submissionRepository.averageScore() * 10) / 10.0);
        result.put("manualPending", manualPending);
        result.put("weakPoints", weak.size() > 5 ? weak.subList(0, 5) : weak);
        result.put("note", "统计来自平台内提问与练习数据，不含摄像头或人脸行为识别，符合个人信息保护要求。");
        return result;
    }

    // ---------- 内部工具 ----------

    private List<Question> pick(List<Question> pool, String type, int count) {
        if (count <= 0) {
            return new ArrayList<>();
        }
        List<Question> candidates = pool.stream().filter(q -> type.equals(q.getType())).collect(Collectors.toList());
        Collections.shuffle(candidates);
        return candidates.subList(0, Math.min(count, candidates.size()));
    }

    private List<String> relatedPoints(String subject, String topic) {
        String key = topic == null ? "" : topic.replaceAll("[\\s?？。，,；;:：]", "");
        List<String> points = new ArrayList<>();
        Set<String> seen = new HashSet<>();

        // 先在同学科的课程资料里逐句筛出与课题相关的句子
        if (key.length() >= 2 && subject != null && !subject.isBlank()) {
            for (Doc doc : docRepository.findAll()) {
                if (doc.getTitle() == null || !doc.getTitle().contains(subject)) {
                    continue;
                }
                for (Chunk c : chunkRepository.findByDocId(doc.getId())) {
                    for (String raw : c.getContent().split("[。；\\n]")) {
                        String p = raw.trim().replaceAll("^[、，。；：\\s]+", "");
                        String cut = p.length() > 80 ? p.substring(0, 80) + "…" : p;
                        if (p.length() >= 10 && sharesBigram(p, key) && seen.add(p) && !isFragmentOf(cut, points)) {
                            points.add(cut);
                        }
                        if (points.size() >= 5) {
                            break;
                        }
                    }
                    if (points.size() >= 5) {
                        break;
                    }
                }
                if (points.size() >= 5) {
                    break;
                }
            }
        }

        // 资料里没有直接命中时，退回向量检索的候选句子
        if (points.isEmpty()) {
            String query = (subject == null ? "" : subject) + " " + topic;
            List<Chunk> chunks = vectorStore.search(embeddingClient.embed(query), query, 2);
            for (Chunk c : chunks) {
                for (String raw : c.getContent().split("[。；\\n]")) {
                    String p = raw.trim().replaceAll("^[、，。；：\\s]+", "");
                    if (p.length() >= 8 && seen.add(p)) {
                        points.add(p.length() > 80 ? p.substring(0, 80) + "…" : p);
                    }
                    if (points.size() >= 5) {
                        break;
                    }
                }
                if (points.size() >= 5) {
                    break;
                }
            }
        }
        return points;
    }

    /** 片段是否已被更长的句子覆盖（同一句被切片截断后重复出现）。 */
    private boolean isFragmentOf(String candidate, List<String> existing) {
        String head = candidate.length() >= 12 ? candidate.substring(0, 12) : candidate;
        for (String e : existing) {
            if (e.contains(head)) {
                return true;
            }
        }
        return false;
    }

    /** 判断句子与关键词是否共享至少一个二元词片。 */
    private boolean sharesBigram(String text, String key) {
        for (int i = 0; i + 2 <= key.length(); i++) {
            if (text.contains(key.substring(i, i + 2))) {
                return true;
            }
        }
        return false;
    }

    private List<String> courseHeadings(String course) {
        List<String> headings = new ArrayList<>();
        for (Doc doc : docRepository.findAll()) {
            if (doc.getTitle() != null && doc.getTitle().contains(course)) {
                for (Chunk c : chunkRepository.findByDocId(doc.getId())) {
                    for (String line : c.getContent().split("\n")) {
                        String t = line.trim();
                        if (t.matches("^[一二三四五六七八九十]+、.*")) {
                            headings.add(t.replaceAll("^[一二三四五六七八九十]+、", ""));
                        }
                    }
                }
            }
        }
        return headings;
    }

    private Map<String, Object> stage(String name, String content) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("stage", name);
        m.put("content", content);
        return m;
    }

    private Map<String, Object> slide(String title, List<String> bullets) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("title", title);
        m.put("bullets", bullets);
        return m;
    }

    private String writeJson(Object o) {
        try {
            return objectMapper.writeValueAsString(o);
        } catch (Exception e) {
            return "{}";
        }
    }

    private List<Map<String, Object>> parseDetail(String json) {
        if (json == null || json.isBlank()) {
            return new ArrayList<>();
        }
        try {
            return objectMapper.readValue(json, new TypeReference<List<Map<String, Object>>>() { });
        } catch (Exception e) {
            return new ArrayList<>();
        }
    }

    /** 教师看板：近 N 天高频问题，附命中情况与出处；未命中资料的单独计数，提示补资料。 */
    public Map<String, Object> hotQuestions(int days) {
        int d = days <= 0 ? 1 : Math.min(days, 90);
        LocalDateTime to = LocalDate.now().plusDays(1).atStartOfDay();
        LocalDateTime from = to.minusDays(d);
        List<Map<String, Object>> logs = qaRecordRepository.findLog(from, to);
        // 同一问法取最近一条的命中文档作为出处
        Map<String, String> locatorOf = new LinkedHashMap<>();
        Map<String, Boolean> hitOf = new LinkedHashMap<>();
        for (Map<String, Object> log : logs) {
            String q = String.valueOf(log.get("question")).trim();
            if (locatorOf.containsKey(q)) {
                continue;
            }
            String loc = firstLocator(log.get("sources"));
            locatorOf.put(q, loc);
            hitOf.put(q, !loc.isEmpty());
        }
        List<Map<String, Object>> items = new ArrayList<>();
        int miss = 0;
        for (Map<String, Object> row : qaRecordRepository.hotBetween(from, to, 30)) {
            String q = String.valueOf(row.get("question")).trim();
            boolean hit = hitOf.getOrDefault(q, false);
            if (!hit) {
                miss++;
            }
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("question", q);
            item.put("count", row.get("count"));
            item.put("lastAt", row.get("lastAt"));
            item.put("hit", hit);
            item.put("locator", locatorOf.getOrDefault(q, ""));
            items.add(item);
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("from", from.toLocalDate().toString());
        result.put("to", LocalDate.now().toString());
        result.put("days", d);
        result.put("total", logs.size());
        result.put("distinct", items.size());
        result.put("missCount", miss);
        result.put("items", items);
        return result;
    }

    /** 导出提问日志 CSV：时间、账号、问题、是否命中资料、出处。 */
    public String questionLogCsv(int days) {
        int d = days <= 0 ? 7 : Math.min(days, 365);
        LocalDateTime to = LocalDate.now().plusDays(1).atStartOfDay();
        LocalDateTime from = to.minusDays(d);
        StringBuilder sb = new StringBuilder();
        sb.append("提问时间,提问账号,问题,是否命中课程资料,出处\n");
        for (Map<String, Object> log : qaRecordRepository.findLog(from, to)) {
            String loc = firstLocator(log.get("sources"));
            sb.append(csv(String.valueOf(log.get("time")).replace('T', ' '))).append(',')
                    .append(csv(String.valueOf(log.get("username")))).append(',')
                    .append(csv(String.valueOf(log.get("question")))).append(',')
                    .append(loc.isEmpty() ? "否（未命中资料）" : "是").append(',')
                    .append(csv(loc)).append('\n');
        }
        return sb.toString();
    }

    /** 答疑入口地址：本机地址 + 局域网地址，老师据此做二维码发给学生。 */
    public Map<String, Object> entryInfo(String appPort) {
        Map<String, Object> info = new LinkedHashMap<>();
        String port = appPort == null || appPort.isBlank() ? "5173" : appPort;
        info.put("localUrl", "http://localhost:" + port + "/");
        info.put("lanUrl", "http://" + lanIp() + ":" + port + "/");
        info.put("tip", "手机与电脑连同一校园网，扫码即可进入；学生用学号账号登录。");
        return info;
    }

    /** 答疑核心指标：提问数、重复提问数、转人工数、差评数，以及准确率、转人工率、满意度。 */
    public Map<String, Object> metrics(int days) {
        int d = days <= 0 ? 7 : Math.min(days, 365);
        LocalDateTime to = LocalDate.now().plusDays(1).atStartOfDay();
        LocalDateTime from = to.minusDays(d);
        Map<String, Object> raw = qaRecordRepository.metrics(from, to);
        int total = ((Number) raw.get("total")).intValue();
        int distinct = ((Number) raw.get("distinct")).intValue();
        int handoff = ((Number) raw.get("handoff")).intValue();
        int bad = ((Number) raw.get("bad")).intValue();
        int good = ((Number) raw.get("good")).intValue();
        Map<String, Object> rev = qaRecordRepository.reviewStats(from, to);
        int sampled = ((Number) rev.get("total")).intValue();
        int accurate = ((Number) rev.get("accurate")).intValue();

        Map<String, Object> m = new LinkedHashMap<>();
        m.put("from", from.toLocalDate().toString());
        m.put("to", LocalDate.now().toString());
        m.put("days", d);
        m.put("total", total);
        m.put("repeat", Math.max(0, total - distinct));
        m.put("handoff", handoff);
        m.put("bad", bad);
        m.put("good", good);
        m.put("handoffRate", total == 0 ? 0.0 : round1(handoff * 100.0 / total));
        m.put("satisfaction", good + bad == 0 ? null : round1(good * 100.0 / (good + bad)));
        m.put("sampled", sampled);
        m.put("accurate", accurate);
        m.put("accuracy", sampled == 0 ? null : round1(accurate * 100.0 / sampled));
        m.put("baseline", baseline());
        return m;
    }

    /** 三个指标的基线阈值（百分比），周报里按它判断达标。 */
    public Map<String, Object> baseline() {
        Map<String, Object> b = new LinkedHashMap<>();
        b.put("accuracy", 85);
        b.put("handoffRate", 10);
        b.put("satisfaction", 80);
        return b;
    }

    /** 待抽检对话：默认 10 条，优先差评与转人工。 */
    public List<Map<String, Object>> reviewSamples(int days, int limit) {
        int d = days <= 0 ? 30 : Math.min(days, 365);
        LocalDateTime to = LocalDate.now().plusDays(1).atStartOfDay();
        LocalDateTime from = to.minusDays(d);
        List<Map<String, Object>> list = qaRecordRepository.sampleCandidates(from, to, limit <= 0 ? 10 : limit);
        for (Map<String, Object> row : list) {
            row.put("locator", firstLocator(row.get("sources")));
            row.remove("sources");
            row.put("answer", shorten(String.valueOf(row.get("answer")), 160));
        }
        return list;
    }

    /** 提交人工抽检结果：verdict = accurate / inaccurate。 */
    public Map<String, Object> submitReview(Long qaId, String verdict, String note, String reviewer) {
        if (qaId == null) {
            throw new BusinessException("缺少对话 id");
        }
        String v = "inaccurate".equalsIgnoreCase(verdict) ? "inaccurate" : "accurate";
        qaRecordRepository.saveReview(qaId, reviewer, v, note);
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("qaId", qaId);
        res.put("verdict", v);
        res.put("message", "已记录抽检结果");
        return res;
    }

    /** 生成 1 页周报（Markdown），可直接粘进飞书文档或 Word。 */
    public Map<String, Object> weeklyReport(int days) {
        int d = days <= 0 ? 7 : Math.min(days, 30);
        Map<String, Object> m = metrics(d);
        Map<String, Object> hot = hotQuestions(d);
        List<Map<String, Object>> items = castList(hot.get("items"));

        List<Map<String, Object>> misses = new ArrayList<>();
        List<Map<String, Object>> top = new ArrayList<>();
        for (int i = 0; i < items.size() && i < 10; i++) {
            Map<String, Object> it = items.get(i);
            if (Boolean.TRUE.equals(it.get("hit"))) {
                if (top.size() < 5) {
                    top.add(it);
                }
            } else {
                misses.add(it);
            }
        }

        Integer acc = m.get("accuracy") == null ? null : ((Number) m.get("accuracy")).intValue();
        Number handoffRate = (Number) m.get("handoffRate");
        Integer sat = m.get("satisfaction") == null ? null : ((Number) m.get("satisfaction")).intValue();
        Map<String, Object> base = baseline();
        int baselineAcc = ((Number) base.get("accuracy")).intValue();
        int baselineHandoff = ((Number) base.get("handoffRate")).intValue();
        int baselineSat = ((Number) base.get("satisfaction")).intValue();

        StringBuilder sb = new StringBuilder();
        sb.append("# 答疑周报（").append(m.get("from")).append(" 至 ").append(m.get("to")).append("）\n\n");
        sb.append("## 一、核心数据\n\n");
        sb.append("| 指标 | 本周 | 基线 | 结论 |\n| --- | --- | --- | --- |\n");
        sb.append("| 提问数 | ").append(m.get("total")).append(" 次 | — | — |\n");
        sb.append("| 重复提问数 | ").append(m.get("repeat")).append(" 次 | — | 同一问法被重复提问 |\n");
        sb.append("| 转人工数 | ").append(m.get("handoff")).append(" 次（转人工率 ")
                .append(handoffRate).append("%） | ≤ ").append(baselineHandoff).append("% | ")
                .append(handoffRate.doubleValue() <= baselineHandoff ? "达标" : "偏高").append(" |\n");
        sb.append("| 差评数 | ").append(m.get("bad")).append(" 条（满意度 ")
                .append(sat == null ? "暂无评价" : sat + "%").append("） | ≥ ").append(baselineSat).append("% | ")
                .append(sat == null ? "数据不足" : (sat >= baselineSat ? "达标" : "低于基线")).append(" |\n");
        sb.append("| 答疑准确率 | ").append(acc == null ? "本周未抽检" : acc + "%（抽检 " + m.get("sampled") + " 条）")
                .append(" | ≥ ").append(baselineAcc).append("% | ")
                .append(acc == null ? "待抽检" : (acc >= baselineAcc ? "达标" : "低于基线")).append(" |\n\n");

        sb.append("## 二、高频问题 Top 5\n\n");
        if (top.isEmpty()) {
            sb.append("本周暂无命中课程的提问记录。\n\n");
        } else {
            sb.append("| 问题 | 次数 | 出处 |\n| --- | --- | --- |\n");
            for (Map<String, Object> it : top) {
                sb.append("| ").append(it.get("question")).append(" | ").append(it.get("count"))
                        .append(" | ").append(it.get("locator")).append(" |\n");
            }
            sb.append("\n");
        }

        sb.append("## 三、需要补资料的问题\n\n");
        if (misses.isEmpty()) {
            sb.append("本周没有未命中的提问。\n\n");
        } else {
            sb.append("| 问题 | 次数 |\n| --- | --- |\n");
            for (Map<String, Object> it : misses) {
                sb.append("| ").append(it.get("question")).append(" | ").append(it.get("count")).append(" |\n");
            }
            sb.append("\n");
        }

        sb.append("## 四、下周优化点\n\n");
        List<String> todo = new ArrayList<>();
        if (acc == null) {
            todo.add("补做本周人工抽检：从「数据与评价」页抽 10 条对话，逐条标记准确/不准确，形成准确率基线。");
        } else if (acc < baselineAcc) {
            todo.add("答疑准确率 " + acc + "% 低于基线 " + baselineAcc + "%，优先复核抽检中的不准确样本，修正对应资料表述或切片。");
        }
        if (!misses.isEmpty()) {
            StringBuilder qs = new StringBuilder();
            for (int i = 0; i < misses.size() && i < 3; i++) {
                if (i > 0) {
                    qs.append("、");
                }
                qs.append(misses.get(i).get("question"));
            }
            todo.add("补充问答对：" + qs + "（按「问 / 答 / 出处」三段写入知识库）。");
        }
        if (m.get("bad") != null && ((Number) m.get("bad")).intValue() > 0) {
            todo.add("复核 " + m.get("bad") + " 条差评回答，检查答案是否答偏、出处是否对得上。");
        }
        if (handoffRate.doubleValue() > baselineHandoff) {
            todo.add("转人工率 " + handoffRate + "% 超过基线 " + baselineHandoff + "%，把转人工的问题整理成问答对补进知识库。");
        }
        if (todo.isEmpty()) {
            todo.add("本周数据平稳，维持现有资料与答疑口径，继续抽检 10 条跟踪质量。");
        }
        for (int i = 0; i < todo.size(); i++) {
            sb.append(i + 1).append(". ").append(todo.get(i)).append("\n");
        }
        sb.append("\n---\n数据来源：系统提问日志（近 ").append(d).append(" 天）+ 人工抽检记录；准确率仅统计已抽检样本。\n");

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("metrics", m);
        result.put("top", top);
        result.put("misses", misses);
        result.put("markdown", sb.toString());
        return result;
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> castList(Object o) {
        return o instanceof List ? (List<Map<String, Object>>) o : new ArrayList<>();
    }

    private double round1(double v) {
        return Math.round(v * 10) / 10.0;
    }

    private String shorten(String s, int limit) {
        if (s == null) {
            return "";
        }
        String flat = s.replaceAll("\\s+", " ").trim();
        return flat.length() <= limit ? flat : flat.substring(0, limit) + "…";
    }

    private String firstLocator(Object sourcesJson) {
        if (sourcesJson == null) {
            return "";
        }
        String json = String.valueOf(sourcesJson);
        if (json.isBlank() || "[]".equals(json.trim())) {
            return "";
        }
        try {
            List<Map<String, Object>> list = objectMapper.readValue(json, new TypeReference<List<Map<String, Object>>>() { });
            if (list.isEmpty()) {
                return "";
            }
            Object loc = list.get(0).get("locator");
            if (loc != null) {
                return String.valueOf(loc);
            }
            Object title = list.get(0).get("title");
            return title == null ? "" : String.valueOf(title);
        } catch (Exception e) {
            // 兼容早期按 Java Map 的 toString 存库的记录：locator=xxx, title=yyy
            java.util.regex.Matcher m = java.util.regex.Pattern
                    .compile("locator=([^,}\\]]+)")
                    .matcher(json);
            if (m.find()) {
                return m.group(1).trim();
            }
            return "";
        }
    }

    private String csv(String v) {
        String s = v == null ? "" : v;
        if (s.contains(",") || s.contains("\"") || s.contains("\n")) {
            return "\"" + s.replace("\"", "\"\"") + "\"";
        }
        return s;
    }

    /** 取本机第一个非回环 IPv4 地址，用于生成局域网访问链接。 */
    private String lanIp() {
        try {
            for (NetworkInterface nif : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                if (nif.isLoopback() || !nif.isUp()) {
                    continue;
                }
                for (InetAddress addr : Collections.list(nif.getInetAddresses())) {
                    if (addr instanceof Inet4Address && addr.isSiteLocalAddress()) {
                        return addr.getHostAddress();
                    }
                }
            }
        } catch (Exception ignored) {
            // 取不到就用回环地址
        }
        return "localhost";
    }
}