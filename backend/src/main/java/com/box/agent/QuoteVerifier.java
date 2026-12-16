package com.box.agent;

import com.box.dto.FinalCardDTO;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.Builder;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.text.Normalizer;
import java.util.Map;

@Component
@RequiredArgsConstructor
public class QuoteVerifier {

    private final ObjectMapper objectMapper;

    @Data
    @Builder
    public static class VerifyResult {
        private boolean passed;
        private String rejectReason;
        private FinalCardDTO card;
    }

    public VerifyResult verify(Map<String, Object> finalCardMap, String rawText) {
        //判定是否为空
        if (finalCardMap == null || finalCardMap.isEmpty()) {
            return fail("finalCard 不能为空");
        }

        FinalCardDTO dto;
        try {
            //objectmapper弄成dto
            dto = objectMapper.convertValue(finalCardMap, FinalCardDTO.class);
        } catch (IllegalArgumentException e) {
            return fail("finalCard 结构解析失败: " + e.getMessage());
        }

        if (dto.getApplicable() == null) {
            return fail("applicable 不能为空，必须明确 true 或 false");
        }
        if (dto.getReason() == null || dto.getReason().isBlank()) {
            return fail("reason 不能为空");
        }
        if (dto.getEvidenceQuotes() == null || dto.getEvidenceQuotes().isEmpty()) {
            return fail("evidenceQuotes 至少需要 1 条原文引用");
        }

        String normRaw = normalize(rawText);
        for (String evidenceQuote : dto.getEvidenceQuotes()) {
            String s = normalize(evidenceQuote);
            //如果证据引用的长度小于4或raw不包含证据引用则fail
            if (s.length() < 4 || !normRaw.contains(s)) {
                return fail("引用「" + evidenceQuote + "」未在通知原文中逐字出现（或不足4个字），请从通知原文原样复制");
            }
        }
        return success(dto);
    }

    //把中文符号，大写字母等改成英文和小写字母
    public String normalize(String input) {
        if (input == null) {
            return "";
        }
        String s = Normalizer.normalize(input, Normalizer.Form.NFKC);
        s = s.replace("。", ".")
                .replace("“", "\"")
                .replace("”", "\"")
                .replace("’", "'")
                .replace("‘", "'");
        s = s.replaceAll("[\\s\\u3000]+", "");
        s = s.toLowerCase();
        return s;
    }

    private VerifyResult fail(String reason) {
        return VerifyResult.builder()
                .passed(false)
                .rejectReason(reason)
                .build();
    }

    private VerifyResult success(FinalCardDTO card) {
        return VerifyResult.builder()
                .passed(true)
                .card(card)
                .build();
    }
}
