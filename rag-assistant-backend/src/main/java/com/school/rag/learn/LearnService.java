package com.school.rag.learn;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.school.rag.common.BusinessException;
import com.school.rag.model.Chunk;
import com.school.rag.model.Doc;
import com.school.rag.model.Question;
import com.school.rag.model.Submission;
import com.school.rag.rag.EmbeddingClient;
import com.school.rag.rag.VectorStore;
import com.school.rag.rag.impl.MockKnowledgeBase;
import com.school.rag.repository.ChunkRepository;
import com.school.rag.repository.DocRepository;
import com.school.rag.repository.QaRecordRepository;
import com.school.rag.repository.QuestionRepository;
import com.school.rag.repository.SubmissionRepository;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * 学生学习中心：知识点分步拆解、适配练习推荐、自动批改、错题本、学习体检报告。
 * 全部基于本地课程资料与题库计算，不调用远程模型。
 */
@Service
public class LearnService {

    private final EmbeddingClient embeddingClient;
    private final VectorStore vectorStore;
    private final MockKnowledgeBase knowledgeBase;
    private final QuestionRepository questionRepository;
    private final SubmissionRepository submissionRepository;
    private final QaRecordRepository qaRecordRepository;
    private final DocRepository docRepository;
    private final ChunkRepository chunkRepository;
    private final Grader grader;
    private final ObjectMapper objectMapper;

    public LearnService(EmbeddingClient embeddingClient,
                        VectorStore vectorStore,
                        MockKnowledgeBase knowledgeBase,
                        QuestionRepository questionRepository,
                        SubmissionRepository submissionRepository,
                        QaRecordRepository qaRecordRepository,
                        DocRepository docRepository,
                        ChunkRepository chunkRepository,
                        Grader grader,
                        ObjectMapper objectMapper) {
        this.embeddingClient = embeddingClient;
        this.vectorStore = vectorStore;
        this.knowledgeBase = knowledgeBase;
        this.questionRepository = questionRepository;
        this.submissionRepository = submissionRepository;
        this.qaRecordRepository = qaRecordRepository;
        this.docRepository = docRepository;
        this.chunkRepository = chunkRepository;
        this.grader = grader;
        this.objectMapper = objectMapper;
    }

    /** 知识点分步骤拆解：定义 → 要点 → 易错 → 练习。 */
    public Map<String, Object> explain(String question) {
        if (question == null || question.isBlank()) {
            throw new BusinessException("请输入要拆解的知识点或问题");
        }
        List<Chunk> contexts = vectorStore.search(embeddingClient.embed(question), question, 3);
        Optional<String> base = knowledgeBase.answer(question);

        String body = null;
        if (!contexts.isEmpty()) {
            body = contexts.get(0).getContent();
        } else if (base.isPresent()) {
            body = base.get();
        }

        List<Map<String, Object>> steps = new ArrayList<>();
        if (body != null) {
            String clean = body.replaceAll("\\s+", " ").trim();
            String segment = relevantSegment(question, clean);
            String def = firstSentence(question, segment)
                    .replaceAll("^[一二三四五六七八九十]{1,3}、[^\\s，。；]{1,12}\\s*", "");
            // 若取到的仍是“插入类：甲、乙；交换类：丙…”这种分类罗列，换一句真正的说明句
            if (countOf(def, "类：") + countOf(def, "类:") >= 2) {
                String qkey = question == null ? "" : question.replaceAll("[\\s?？。，,；;:：]", "");
                String alt = null;
                int bestHits = 0;
                List<String> pool = new ArrayList<>();
                pool.add(segment);
                for (Chunk c : contexts) {
                    pool.add(c.getContent());
                }
                for (String txt : pool) {
                    for (String raw : txt.split("(?<=[。；])")) {
                        String s = raw.trim();
                        if (s.length() < 8 || isListItem(s) || countOf(s, "类：") >= 2) {
                            continue;
                        }
                        int hits = sharedBigrams(s, qkey);
                        if (hits > bestHits) {
                            bestHits = hits;
                            alt = s;
                        }
                    }
                }
                if (alt != null) {
                    def = shorten(alt, 160);
                }
            }
            steps.add(step("① 先看定义", Collections.singletonList(def)));

            List<String> points = splitPoints(question, def, segment);
            // 当前切片句子偏少时，把同一份资料其它切片里的相关句子补进来
            if (points.size() < 3 && !contexts.isEmpty()) {
                expandPoints(question, contexts.get(0).getDocId(), def, points);
            }
            // 已有其它要点时，去掉“只有分类列举”这句提示
            if (points.size() > 1) {
                List<String> filtered = new ArrayList<>();
                for (String p : points) {
                    if (!p.contains("只给了分类列举")) {
                        filtered.add(p);
                    }
                }
                if (!filtered.isEmpty()) {
                    points = filtered;
                }
            }
            // 统一清理小节编号前缀（如“四、死锁”），拆开误合并的句子，并去掉与定义重复的要点
            List<String> stripped = new ArrayList<>();
            for (String p : points) {
                String t = p.replaceAll("^[一二三四五六七八九十]{1,3}、[^\\s，。；]{1,12}\\s*", "");
                for (String piece : t.split("。")) {
                    String s = piece.trim();
                    if (s.length() >= 6 && !isHalfStart(s) && !isListItem(s) && countOf(s, "类：") < 2 && !stripped.contains(s)) {
                        stripped.add(s);
                    }
                }
            }
            String defPrefix = def.length() >= 10 ? def.substring(0, 10) : def;
            List<String> cleaned = new ArrayList<>();
            for (String t : stripped) {
                if (!t.startsWith(defPrefix)) {
                    cleaned.add(t);
                }
            }
            if (!cleaned.isEmpty()) {
                points = cleaned;
            } else if (!stripped.isEmpty()) {
                points = stripped;
            }
            // 只剩一句且与定义重复时，如实提示资料不足，而不是把定义再抄一遍
            if (points.size() <= 1 && !points.isEmpty() && def.contains(points.get(0))) {
                points = Collections.singletonList("现有资料对该知识点只给了一句定义，暂无可拆的要点；可以继续追问它的典型应用、和相近概念的区别，或直接做下面的练习题。");
            }
            steps.add(step("② 拆成要点", points));

            steps.add(step("③ 想清易错点", easyToMiss(segment)));

            List<Question> practice = recommend(question, null, 2);
            List<String> items = new ArrayList<>();
            for (Question q : practice) {
                items.add("[" + typeText(q.getType()) + "] " + q.getStem());
            }
            if (items.isEmpty()) {
                items.add("题库暂未覆盖该知识点，可在教师端补充题目。");
            }
            steps.add(step("④ 动手练一练", items));
        } else {
            steps.add(step("① 当前资料未覆盖", Collections.singletonList(
                    "课程资料与内置知识库中都没有直接对应的内容，建议换一个更具体的知识点名称，或上传相关课程资料后再试。")));
        }

        List<Map<String, Object>> sources = new ArrayList<>();
        for (Chunk c : contexts) {
            Map<String, Object> s = new LinkedHashMap<>();
            String title = docRepository.findById(c.getDocId()).map(Doc::getTitle).orElse("课程资料");
            s.put("title", title);
            s.put("chunkIndex", c.getChunkIndex());
            s.put("section", c.getSection());
            s.put("lineStart", c.getLineStart());
            s.put("lineEnd", c.getLineEnd());
            StringBuilder loc = new StringBuilder(title);
            if (c.getSection() != null && !c.getSection().isBlank()) {
                loc.append(" · ").append(c.getSection());
            }
            if (c.getLineStart() != null) {
                loc.append(" · 第 ").append(c.getLineStart());
                if (c.getLineEnd() != null && !c.getLineEnd().equals(c.getLineStart())) {
                    loc.append("-").append(c.getLineEnd());
                }
                loc.append(" 行");
            }
            s.put("locator", loc.toString());
            s.put("content", shorten(c.getContent(), 120));
            sources.add(s);
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("question", question);
        result.put("steps", steps);
        result.put("sources", sources);
        result.put("matched", body != null);
        return result;
    }

    /** 按知识点或学科推荐练习。 */
    public List<Question> recommend(String knowledge, String subject, int count) {
        List<Question> pool;
        if (knowledge != null && !knowledge.isBlank()) {
            pool = questionRepository.findByKnowledge(knowledge);
            if (pool.isEmpty() && subject != null && !subject.isBlank()) {
                pool = questionRepository.findBySubject(subject);
            }
            if (pool.isEmpty()) {
                // 知识点名称与题库标签不完全一致时，用二元词片做一次模糊匹配
                List<Question> fuzzy = new ArrayList<>();
                for (Question q : questionRepository.findAll()) {
                    String bag = (q.getStem() == null ? "" : q.getStem())
                            + (q.getKnowledge() == null ? "" : q.getKnowledge());
                    if (sharedBigrams(bag, knowledge.replaceAll("[\\s?？。，,；;:：]", "")) >= 1) {
                        fuzzy.add(q);
                    }
                }
                pool = fuzzy;
            }
        } else if (subject != null && !subject.isBlank()) {
            pool = questionRepository.findBySubject(subject);
        } else {
            pool = questionRepository.findAll();
        }
        List<Question> copy = new ArrayList<>(pool);
        Collections.shuffle(copy);
        int n = Math.max(1, Math.min(count <= 0 ? 5 : count, copy.size()));
        return copy.subList(0, Math.min(n, copy.size()));
    }

    /** 提交作答并自动批改，保存成绩与逐题明细。 */
    public Map<String, Object> submit(Long userId, Long paperId, List<Long> questionIds, Map<String, String> answers) {
        List<Question> questions = questionRepository.findByIds(questionIds);
        if (questions.isEmpty()) {
            throw new BusinessException("题目为空，无法批改");
        }
        int n = questions.size();
        int base = 100 / n;
        int total = 0;
        int needManual = 0;
        List<Map<String, Object>> detail = new ArrayList<>();
        Map<String, String> safeAnswers = answers == null ? Collections.emptyMap() : answers;

        for (int i = 0; i < n; i++) {
            Question q = questions.get(i);
            int maxScore = (i == n - 1) ? 100 - base * (n - 1) : base;
            Map<String, Object> item = grader.grade(q, safeAnswers.get(String.valueOf(q.getId())), maxScore);
            total += (Integer) item.get("score");
            if (Boolean.TRUE.equals(item.get("needManual"))) {
                needManual++;
            }
            detail.add(item);
        }

        Submission s = new Submission();
        s.setPaperId(paperId);
        s.setUserId(userId);
        s.setAnswers(writeJson(safeAnswers));
        s.setScore(total);
        s.setDetail(writeJson(detail));
        s.setNeedManual(needManual);
        Long id = submissionRepository.save(s);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("submissionId", id);
        result.put("score", total);
        result.put("needManual", needManual);
        result.put("detail", detail);
        result.put("tip", needManual > 0 ? "简答题为关键词机器初评，建议教师复核后确认最终分数。" : "全部为客观题，已自动完成批改。");
        return result;
    }

    /** 错题本：汇总历次作答中的错题，并按知识点归类。 */
    public Map<String, Object> wrongBook(Long userId) {
        List<Submission> submissions = submissionRepository.findByUserId(userId);
        List<Map<String, Object>> items = new ArrayList<>();
        Map<String, Integer> byKnowledge = new LinkedHashMap<>();

        for (Submission s : submissions) {
            for (Map<String, Object> item : parseDetail(s.getDetail())) {
                if (!Boolean.TRUE.equals(item.get("correct"))) {
                    item.put("submissionId", s.getId());
                    item.put("createdAt", s.getCreatedAt() == null ? "" : s.getCreatedAt().toString());
                    items.add(item);
                    String k = String.valueOf(item.get("knowledge"));
                    byKnowledge.merge(k, 1, Integer::sum);
                }
            }
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("count", items.size());
        result.put("items", items);
        result.put("byKnowledge", byKnowledge);
        return result;
    }

    /** 学习体检报告：提问量、练习量、正确率、学科分布、薄弱知识点与建议。 */
    public Map<String, Object> report(Long userId) {
        int qaCount = qaRecordRepository.findByUserId(userId).size();
        List<Submission> submissions = submissionRepository.findByUserId(userId);

        int totalQuestions = 0;
        int totalCorrect = 0;
        int totalScore = 0;
        Map<String, int[]> subjectStat = new LinkedHashMap<>();
        Map<String, int[]> knowledgeStat = new LinkedHashMap<>();

        for (Submission s : submissions) {
            totalScore += s.getScore() == null ? 0 : s.getScore();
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

        double accuracy = totalQuestions == 0 ? 0 : (double) totalCorrect / totalQuestions;
        double avgScore = submissions.isEmpty() ? 0 : (double) totalScore / submissions.size();

        List<Map<String, Object>> subjects = new ArrayList<>();
        for (Map.Entry<String, int[]> e : subjectStat.entrySet()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("subject", e.getKey());
            m.put("total", e.getValue()[0]);
            m.put("correct", e.getValue()[1]);
            m.put("accuracy", round(e.getValue()[1] * 100.0 / e.getValue()[0]));
            subjects.add(m);
        }

        List<Map<String, Object>> weak = new ArrayList<>();
        for (Map.Entry<String, int[]> e : knowledgeStat.entrySet()) {
            int total = e.getValue()[0];
            int correct = e.getValue()[1];
            double acc = total == 0 ? 0 : (double) correct / total;
            if (acc < 0.8) {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("knowledge", e.getKey());
                m.put("total", total);
                m.put("accuracy", round(acc * 100));
                weak.add(m);
            }
        }
        weak.sort((a, b) -> Double.compare((Double) a.get("accuracy"), (Double) b.get("accuracy")));

        List<String> suggestions = new ArrayList<>();
        if (qaCount == 0 && submissions.isEmpty()) {
            suggestions.add("还没有学习记录：先到「智能问答」提出 1—2 个问题，再做一组练习，报告才会有数据。");
        }
        if (accuracy < 0.6 && totalQuestions > 0) {
            suggestions.add("整体正确率偏低（" + round(accuracy * 100) + "%），建议回到知识点拆解，按“定义—要点—易错点”顺序重看一遍。");
        }
        if (!weak.isEmpty()) {
            suggestions.add("薄弱知识点集中在「" + weak.get(0).get("knowledge") + "」，建议针对性练习 5 题并整理错题原因。");
        }
        if (totalQuestions >= 10 && accuracy >= 0.8) {
            suggestions.add("正确率已达 " + round(accuracy * 100) + "%，可以尝试提高难度或换学科交叉练习。");
        }
        if (qaCount > 0 && submissions.isEmpty()) {
            suggestions.add("提问了 " + qaCount + " 次但还没做过练习，建议用「练习与作业」检验掌握程度。");
        }
        if (suggestions.isEmpty()) {
            suggestions.add("保持当前节奏：每天 1 组练习 + 遇到疑问即时提问。");
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("qaCount", qaCount);
        result.put("submissionCount", submissions.size());
        result.put("questionCount", totalQuestions);
        result.put("correctCount", totalCorrect);
        result.put("accuracy", round(accuracy * 100));
        result.put("avgScore", round(avgScore));
        result.put("subjects", subjects);
        result.put("weakPoints", weak);
        result.put("suggestions", suggestions);
        return result;
    }

    public List<Submission> mySubmissions(Long userId) {
        return submissionRepository.findByUserId(userId);
    }

    // ---------- 内部工具 ----------

    private Map<String, Object> step(String title, List<String> items) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("title", title);
        m.put("items", items);
        return m;
    }

    private String relevantSegment(String question, String text) {
        String q = question == null ? "" : question.replaceAll("[\\s?？。，,；;:：]", "");
        if (q.length() < 2) {
            return text;
        }
        // 按“一、二、三、”小节切分，选与提问词片重合度最高的一段，避免跨小节串内容
        String[] sections = text.split("(?=[一二三四五六七八九十]{1,3}、)");
        String best = null;
        int bestScore = 0;
        for (String s : sections) {
            int score = sharedBigrams(s, q);
            if (score > bestScore) {
                bestScore = score;
                best = s;
            }
        }
        return (best != null && bestScore >= 1) ? best.trim() : text;
    }

private String firstSentence(String question, String text) {
        String q = question == null ? "" : question.replaceAll("[\\s?？。，,；;:：]", "");
        String head = q.length() >= 2 ? q.substring(0, 2) : q;

        String best = null;
        int bestScore = Integer.MIN_VALUE;
        String longest = null;
        for (String raw : text.split("(?<=[。；])")) {
            String s = raw.trim();
            if (s.length() < 8) {
                continue;
            }
            // 列举行（如“交换类：冒泡排序、快速排序；”）不是定义，跳过
            if (isListItem(s)) {
                continue;
            }
            if (longest == null || s.length() > longest.length()) {
                longest = s;
            }
            int score = 0;
            if (!head.isEmpty() && s.contains(head)) {
                score += 4;
            }
            if (hasDefinitionCue(s)) {
                score += 2;
            }
            if (s.endsWith("。")) {
                score += 1;
            }
            if (s.length() >= 20) {
                score += 1;
            }
            if (s.length() > 150) {
                score -= 2;
            }
            if (score > bestScore) {
                bestScore = score;
                best = s;
            }
        }
        if (best != null && bestScore > 0) {
            return shorten(best, 160);
        }
        if (longest != null) {
            return shorten(longest, 160);
        }
        // 全部是罗列行时，剔除罗列后再取第一句，避免把“A 类：甲、乙”当定义
        StringBuilder rest = new StringBuilder();
        for (String raw : text.split("(?<=[。；])")) {
            String s = raw.trim();
            if (s.length() >= 8 && !isListItem(s)) {
                rest.append(s);
            }
        }
        String r = rest.length() >= 8 ? rest.toString() : text;
        int idx = r.indexOf('。');
        String s = idx > 0 ? r.substring(0, idx + 1) : r;
        return shorten(s, 160);
    }

    /** 是否是“XX 类：A、B、C”这类罗列行，而不是一句定义。 */
    private boolean isListItem(String s) {
        int colon = s.indexOf('：');
        if (colon < 0) {
            colon = s.indexOf(':');
        }
        if (colon >= 0 && colon <= 8) {
            String before = s.substring(0, colon);
            String after = s.substring(colon + 1);
            if (s.indexOf('、') > colon || before.endsWith("类") || before.endsWith("如下")
                    || before.endsWith("包括") || (after.length() <= 8 && after.indexOf('，') < 0)) {
                return true;
            }
        }
        int dun = 0;
        for (int i = 0; i < s.length(); i++) {
            if (s.charAt(i) == '、') {
                dun++;
            }
        }
        return dun >= 2 && !hasDefinitionCue(s) && s.length() < 60;
    }

    /** 句子是否带“是 / 指 / 称为 / 通过”等定义性表述。 */
    private boolean hasDefinitionCue(String s) {
        String[] cues = { "是指", "称为", "指的是", "是一种", "是", "表示", "用于", "通过", "把", "让", "使得", "包括", "需要", "属于" };
        for (String c : cues) {
            if (s.contains(c)) {
                return true;
            }
        }
        return false;
    }

    private int countOf(String text, String sub) {
        int n = 0;
        int from = 0;
        while (true) {
            int i = text.indexOf(sub, from);
            if (i < 0) {
                return n;
            }
            n++;
            from = i + sub.length();
        }
    }

    /** 从同一段里挑一句真正的说明句（跳过分类罗列行），作为定义兜底。 */
    private String firstNonListSentence(String question, String text) {
        String q = question == null ? "" : question.replaceAll("[\\s?？。，,；;:：]", "");
        String best = null;
        int bestHits = -1;
        for (String raw : text.split("(?<=[。；])")) {
            String s = raw.trim();
            if (s.length() < 8 || isListItem(s) || countOf(s, "类：") >= 2) {
                continue;
            }
            int hits = q.isEmpty() ? 0 : sharedBigrams(s, q);
            if (hits > bestHits) {
                bestHits = hits;
                best = s;
            }
        }
        return best == null ? null : shorten(best, 160);
    }

    private List<String> splitPoints(String question, String definition, String text) {
        String q = question == null ? "" : question.replaceAll("[\\s?？。，,；;:：]", "");

        List<String> all = new ArrayList<>();
        Set<String> seen = new LinkedHashSet<>();
        for (String raw : text.split("。")) {
            String p = raw.trim()
                    .replaceAll("^[、，。；：\"'（）\\s]+", "")
                    .replaceAll("^[一二三四五六七八九十]{1,3}、[^\\s，。；]{1,12}\\s*", "");
            if (p.length() < 6) {
                continue;
            }
            String s = shorten(p, 110);
            if (seen.add(s) && isComplete(p) && !isHalfStart(p) && !isListItem(p) && countOf(p, "类：") < 2) {
                all.add(s);
            }
            if (all.size() >= 10) {
                break;
            }
        }

        // 用二元词片重合度挑出与提问真正相关的要点
        List<String> related = new ArrayList<>();
        if (q.length() >= 2) {
            int need = q.length() <= 3 ? 1 : 2;
            for (String p : all) {
                if (sharedBigrams(p, q) >= need) {
                    related.add(p);
                }
                if (related.size() >= 5) {
                    break;
                }
            }
        }
        List<String> candidates = new ArrayList<>();
        for (String p : all) {
            if (sharedBigrams(p, q) >= 1) {
                candidates.add(p);
            }
        }
        if (candidates.isEmpty()) {
            candidates = new ArrayList<>(all.subList(0, Math.min(3, all.size())));
        }
        List<String> points = related.isEmpty() ? candidates : related;

        // 相关资料句太少时，补同小节的其它要点，避免“要点”只有一句话（仍须与提问相关）
        if (points.size() < 3) {
            for (String p : all) {
                if (points.size() >= 3) {
                    break;
                }
                if (!points.contains(p) && sharedBigrams(p, q) >= 1) {
                    points.add(p);
                }
            }
        }

        // 与定义句重复的要点去掉（仅当还有其它要点时）
        String definitionPrefix = definition.length() >= 10 ? definition.substring(0, 10) : definition;
        if (points.size() > 1) {
            List<String> filtered = new ArrayList<>();
            for (String p : points) {
                if (!p.startsWith(definitionPrefix)) {
                    filtered.add(p);
                }
            }
            if (!filtered.isEmpty()) {
                points = filtered;
            }
        }
        if (points.isEmpty()) {
            points.add("资料对该知识点只给了分类列举，没有展开说明；可以继续追问其中一个具体对象（时间复杂度、适用场景或与相邻概念的区别）。");
        }
        return points;
    }

    /** 句子是否完整（以句末标点结尾或长度足够），用于过滤切片截断产生的半句。 */
    private boolean isComplete(String text) {
        String t = text.trim();
        if (t.length() >= 60) {
            return true;
        }
        return t.endsWith("。") || t.endsWith("？") || t.endsWith("！") || t.endsWith("；");
    }

    /** 是否以承接上文的连接词开头（说明是从长句里切出来的半句）。 */
    private boolean isHalfStart(String text) {
        String t = text.trim();
        String[] heads = { "条件", "其中", "这", "那", "它", "因此", "所以", "但是", "而", "并", "且", "包括", "例如", "同时", "另外", "就", "即" };
        for (String h : heads) {
            if (t.startsWith(h)) {
                return true;
            }
        }
        return false;
    }

    /** 从同一份资料的其它切片补充相关要点。 */
    private void expandPoints(String question, Long docId, String definition, List<String> points) {
        String q = question == null ? "" : question.replaceAll("[\\s?？。，,；;:：]", "");
        if (q.length() < 2 || docId == null) {
            return;
        }
        String defPrefix = definition.length() >= 10 ? definition.substring(0, 10) : definition;
        for (Chunk c : chunkRepository.findByDocId(docId)) {
            for (String raw : c.getContent().split("。")) {
                String p = raw.trim()
                        .replaceAll("^[、，。；：\"'（）\\s]+", "")
                        .replaceAll("^[一二三四五六七八九十]{1,3}、[^\\s，。；]{1,12}\\s*", "");
                if (p.length() < 8 || p.startsWith(defPrefix) || sharedBigrams(p, q) < 1 || countOf(p, "类：") >= 2) {
                    continue;
                }
                String cut = shorten(p, 110);
                if (!isComplete(p) || isHalfStart(p)) {
                    continue;
                }
                boolean dup = false;
                for (String e : points) {
                    if (e.contains(cut.substring(0, Math.min(12, cut.length())))) {
                        dup = true;
                        break;
                    }
                }
                if (!dup) {
                    points.add(cut);
                }
                if (points.size() >= 4) {
                    return;
                }
            }
        }
    }

    /** 用二元词片重合度挑选要点相关度。 */
    private int sharedBigrams(String text, String query) {
        Set<String> grams = new LinkedHashSet<>();
        for (int i = 0; i + 2 <= query.length(); i++) {
            grams.add(query.substring(i, i + 2));
        }
        int hit = 0;
        for (String g : grams) {
            if (text.contains(g)) {
                hit++;
            }
        }
        return hit;
    }

    private List<String> easyToMiss(String text) {
        List<String> tips = new ArrayList<>();
        if (text.contains("必须") || text.contains("只有")) {
            tips.add("注意“必须/只有”这类限定词，选择题常在此设置干扰项。");
        }
        if (text.contains("区别") || text.contains("不同")) {
            tips.add("对比类知识点要能分别说出两者的定义、适用场景与开销差异。");
        }
        if (text.contains("算法") || text.contains("复杂度")) {
            tips.add("涉及复杂度时，要区分平均、最坏与空间复杂度，不要混用。");
        }
        if (tips.isEmpty()) {
            tips.add("先用自己的话复述一遍定义，再举一个反例，能同时检验理解与边界。");
        }
        tips.add("考试中先判断考点属于“概念/流程/对比”哪一类，再决定答题结构。");
        return tips;
    }

    private String typeText(String type) {
        return "single".equals(type) ? "单选" : "judge".equals(type) ? "判断" : "简答";
    }

    private String shorten(String text, int max) {
        String t = text == null ? "" : text.replaceAll("\\s+", " ").trim();
        if (t.length() <= max) {
            return t;
        }
        String head = t.substring(0, max);
        int cut = Math.max(head.lastIndexOf('，'), head.lastIndexOf('；'));
        if (cut >= max * 0.6) {
            return head.substring(0, cut) + "…";
        }
        return head + "…";
    }

    private double round(double v) {
        return Math.round(v * 10) / 10.0;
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
}