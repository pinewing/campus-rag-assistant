package com.school.rag.learn;

import com.school.rag.model.Question;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 自动批改：客观题精确匹配，简答题按参考关键词命中率给分。
 * 简答题只做机器初评，界面提示教师可人工复核。
 */
@Component
public class Grader {

    public Map<String, Object> grade(Question q, String answer, int maxScore) {
        String userAnswer = answer == null ? "" : answer.trim();
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("questionId", q.getId());
        item.put("subject", q.getSubject());
        item.put("knowledge", q.getKnowledge());
        item.put("type", q.getType());
        item.put("stem", q.getStem());
        item.put("yourAnswer", userAnswer);
        item.put("correctAnswer", q.getAnswer());
        item.put("analysis", q.getAnalysis());
        item.put("maxScore", maxScore);

        boolean correct;
        double ratio;
        boolean needManual = false;

        switch (q.getType()) {
            case "judge":
                boolean truth = normalizeJudge(userAnswer);
                boolean expect = normalizeJudge(q.getAnswer());
                correct = truth == expect;
                ratio = correct ? 1.0 : 0.0;
                break;
            case "short":
                ratio = keywordRatio(q.getKeywords(), userAnswer);
                correct = ratio >= 0.6;
                needManual = true;
                break;
            case "single":
            default:
                correct = userAnswer.replaceAll("\\s", "")
                        .equalsIgnoreCase(q.getAnswer().replaceAll("\\s", ""));
                ratio = correct ? 1.0 : 0.0;
                break;
        }

        int score = (int) Math.round(maxScore * ratio);
        item.put("score", score);
        item.put("correct", correct);
        item.put("needManual", needManual);
        return item;
    }

    /** 判断题答案归一化：正确/对/T/true 视为真。 */
    private boolean normalizeJudge(String v) {
        if (v == null) {
            return false;
        }
        String t = v.trim().toLowerCase();
        if (t.isEmpty()) {
            return false;
        }
        return t.startsWith("正确") || t.equals("对") || t.equals("t") || t.equals("true")
                || t.equals("√") || t.equals("yes") || t.startsWith("是");
    }

    /** 简答题按参考关键词命中比例给分。 */
    private double keywordRatio(String keywords, String answer) {
        if (keywords == null || keywords.isBlank() || answer.isBlank()) {
            return 0;
        }
        String[] parts = keywords.split("[,，;；]");
        int total = 0;
        int hit = 0;
        for (String p : parts) {
            String kw = p.trim();
            if (kw.isEmpty()) {
                continue;
            }
            total++;
            if (answer.contains(kw)) {
                hit++;
            }
        }
        return total == 0 ? 0 : (double) hit / total;
    }

    /** 供外部统计使用的空结果。 */
    public Map<String, Object> emptyItem() {
        return new HashMap<>();
    }
}