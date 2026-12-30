package util;

/**
 * 成绩录入的校验规则（G4：非法成绩不再静默跳过，统一返回可读原因）
 * 规则集中在一处，录入页、Excel 导入、测试用例共用同一套口径。
 */
public final class ScoreRules {

    /** 允许的考试类型 */
    public static final String[] EXAM_TYPES = {"期中", "期末"};

    /** 默认学期 */
    public static final String DEFAULT_TERM = "2025-2026-1";

    /** 合法分数区间 */
    public static final double MIN_SCORE = 0;
    public static final double MAX_SCORE = 100;

    private ScoreRules() {
    }

    /** 学期格式：yyyy-yyyy-1 或 yyyy-yyyy-2，如 2025-2026-1 */
    public static boolean isValidTerm(String term) {
        return term != null && term.matches("\\d{4}-\\d{4}-[12]");
    }

    /** 学期：空则取默认值，格式不合法返回 null */
    public static String normalizeTerm(String term) {
        if (term == null || term.trim().isEmpty()) {
            return DEFAULT_TERM;
        }
        String t = term.trim();
        return isValidTerm(t) ? t : null;
    }

    /** 考试类型：空则默认期末，不在白名单内返回 null */
    public static String normalizeExamType(String examType) {
        if (examType == null || examType.trim().isEmpty()) {
            return "期末";
        }
        String t = examType.trim();
        for (String allowed : EXAM_TYPES) {
            if (allowed.equals(t)) {
                return t;
            }
        }
        return null;
    }

    /**
     * 解析分数文本
     *
     * @return null 表示留空（缺考/清空）
     * @throws NumberFormatException 非数字
     */
    public static Double parseScore(String raw) {
        if (raw == null || raw.trim().isEmpty()) {
            return null;
        }
        return Double.parseDouble(raw.trim());
    }

    /** 分数是否在 0~100 之间（保留小数也接受） */
    public static boolean inRange(Double score) {
        return score != null && score >= MIN_SCORE && score <= MAX_SCORE;
    }

    /** 小数位是否合法：数据库列为 DECIMAL(5,1)，最多 1 位小数 */
    public static boolean hasValidPrecision(double score) {
        return Math.abs(score * 10 - Math.rint(score * 10)) < 1e-9;
    }
}
