package com.box.agent;

import com.box.dto.FinalCardDTO;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.Builder;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

/**
 * 结案自检与归一化门禁（QuoteVerifier）。
 * 严格按照 WORKFLOW.md 第 4.3 节的六项短路规则执行自检，防止模型幻觉虚构条款。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class QuoteVerifier {

    private final ObjectMapper objectMapper;
    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    /**
     * 校验结果封装
     */
    @Data
    @Builder
    public static class VerifyResult {
        private boolean passed;
        private String rejectReason;
        private FinalCardDTO card;
    }

    /**
     * 对模型输出的 finalCard 执行六步防伪短路自检
     *
     * @param finalCardMap 模型输出的 finalCard Map
     * @param rawText      通知原文
     * @return 校验结果
     */
    public VerifyResult verify(Map<String, Object> finalCardMap, String rawText) {
        if (finalCardMap == null || finalCardMap.isEmpty()) {
            return fail("【规则 1 未通过】finalCard 不能为空，结案必须提供结论卡片。");
        }

        FinalCardDTO card;
        try {
            card = objectMapper.convertValue(finalCardMap, FinalCardDTO.class);
        } catch (Exception e) {
            return fail("【格式错误】finalCard 无法转换为标准结构: " + e.getMessage());
        }

        // 规则 2：applicable 必须为明确的布尔值
        if (card.getApplicable() == null) {
            return fail("【规则 2 未通过】applicable 判定字段缺失，必须明确为 true 或 false。");
        }

        // 规则 3：evidenceQuotes 至少包含 1 条记录
        List<String> quotes = card.getEvidenceQuotes();
        if (quotes == null || quotes.isEmpty()) {
            return fail("【规则 3 未通过】evidenceQuotes 原文引用不能为空，必须至少提供 1 条出自通知原文的依据。");
        }

        // 归一化通知原文
        String normRaw = normalize(rawText);

        // 规则 4 & 5：检查每条引用
        for (int i = 0; i < quotes.size(); i++) {
            String q = quotes.get(i);
            if (q == null) {
                return fail("【规则 4 未通过】第 " + (i + 1) + " 条引用为 null。");
            }
            String normQ = normalize(q);

            // 规则 4：每条引用有效字符长度不少于 10 个字
            if (normQ.length() < 10) {
                return fail("【规则 4 未通过】第 " + (i + 1) + " 条引用过短（有效字符不足 10 字）：\"" + q + "\"，禁止截取碎片词汇，请摘录完整句。");
            }

            // 规则 5：每条引用归一化后必须完整包含于通知原文中
            if (!normRaw.contains(normQ)) {
                return fail("【规则 5 未通过】第 " + (i + 1) + " 条引用未能精确匹配通知原文：\"" + q + "\"。严禁擅自概括或篡改原文，请一字不差复制通知中的句子！");
            }
        }

        // 规则 6：deadline 若非空，必须符合 yyyy-MM-dd 合法日期格式
        if (card.getDeadline() != null && !card.getDeadline().isBlank()) {
            String dl = card.getDeadline().trim();
            try {
                LocalDate.parse(dl, DATE_FMT);
            } catch (Exception e) {
                return fail("【规则 6 未通过】deadline 格式非法（当前值：\"" + dl + "\"），必须严格为 yyyy-MM-dd 格式（如 2026-11-25）。");
            }
        }

        return VerifyResult.builder()
                .passed(true)
                .card(card)
                .build();
    }

    private VerifyResult fail(String reason) {
        return VerifyResult.builder()
                .passed(false)
                .rejectReason(reason)
                .build();
    }

    /**
     * 双侧文本归一化：
     * 全角转半角、去除所有空白符与换行、统一中英文标点、转小写。
     */
    public String normalize(String input) {
        if (input == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        for (char c : input.toCharArray()) {
            // 全角空格转半角
            if (c == 12288) {
                continue;
            }
            // 全角字符转半角
            if (c > 65280 && c < 65375) {
                c = (char) (c - 65248);
            }
            // 忽略所有空白字符（空格、换行、制表符等）
            if (Character.isWhitespace(c)) {
                continue;
            }
            // 统一中文引号为英文单引号
            if (c == '“' || c == '”' || c == '‘' || c == '’' || c == '"') {
                continue;
            }
            // 统一破折号与连字符
            if (c == '—' || c == '–') {
                c = '-';
            }
            sb.append(Character.toLowerCase(c));
        }
        return sb.toString();
    }
}
