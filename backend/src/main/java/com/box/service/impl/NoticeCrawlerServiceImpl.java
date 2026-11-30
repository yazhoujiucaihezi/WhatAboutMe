package com.box.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.box.entity.Notice;
import com.box.mapper.NoticeMapper;
import com.box.service.NoticeCrawlerService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.select.Elements;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Slf4j
@Service
@RequiredArgsConstructor
public class NoticeCrawlerServiceImpl implements NoticeCrawlerService {

    private final NoticeMapper noticeMapper;

    private static final String DEFAULT_USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36";

    private static final Pattern DATE_PATTERN = Pattern.compile("(\\d{4})[年/-](\\d{1,2})[月/-](\\d{1,2})");
    private static final Pattern DEADLINE_PATTERN = Pattern.compile("截止(?:时间|日期)?(?:为|：|:)?\\s*(\\d{4}[年/-]\\d{1,2}[月/-]\\d{1,2}日?)");

    @Override
    public int crawlNotices(String url, int maxLimit) {
        int added = 0;
        try {
            log.info("开始抓取高校通知列表: {}", url);
            Document listDoc = Jsoup.connect(url)
                    .userAgent(DEFAULT_USER_AGENT)
                    .timeout(15000)
                    .get();

            // 1. 精准匹配详情文章链接（排除导航菜单栏等非文章链接）
            Elements items = listDoc.select("a[href*='info/'][href$='.htm'], .ycnr2 a");
            java.util.Set<String> visited = new java.util.HashSet<>();

            for (Element item : items) {
                if (added >= maxLimit) {
                    break;
                }

                String detailUrl = item.absUrl("href");
                if (detailUrl.isBlank() || !detailUrl.contains("/info/") || !visited.add(detailUrl)) {
                    continue;
                }

                String title = item.attr("title");
                if (title == null || title.isBlank()) {
                    Element titleEl = item.selectFirst(".title");
                    title = titleEl != null ? titleEl.text().trim() : item.text().trim();
                }

                // 过滤过短标题
                if (title.isBlank() || title.length() < 4) {
                    continue;
                }

                // 2. 增量查重：根据 source_url 判重
                Long exists = noticeMapper.selectCount(new LambdaQueryWrapper<Notice>().eq(Notice::getSourceUrl, detailUrl));
                if (exists != null && exists > 0) {
                    log.info("通知已存在，跳过: {} [{}]", title, detailUrl);
                    continue;
                }

                // 3. 抓取并解析详情页
                try {
                    Notice notice = parseDetailPage(detailUrl, title);
                    if (notice != null && notice.getRawText() != null && !notice.getRawText().isBlank()) {
                        noticeMapper.insert(notice);
                        added++;
                        log.info("成功抓取入库新通知: {} [{}]", notice.getTitle(), detailUrl);
                    }
                } catch (Exception e) {
                    log.warn("解析通知详情失败: {} - {}", detailUrl, e.getMessage());
                }
            }
        } catch (Exception e) {
            log.error("抓取列表页异常: {}", e.getMessage(), e);
        }
        return added;
    }

    private Notice parseDetailPage(String detailUrl, String fallbackTitle) throws Exception {
        Document doc = Jsoup.connect(detailUrl)
                .userAgent(DEFAULT_USER_AGENT)
                .timeout(15000)
                .get();

        Notice notice = new Notice();
        notice.setSourceUrl(detailUrl);

        // 标题提取
        Element titleEl = doc.selectFirst(".title, h1, .article-title, .c_head");
        String title = titleEl != null ? titleEl.text().trim() : fallbackTitle;
        notice.setTitle(title);

        // 正文提取（严格保真，按自然段落分行）
        Element contentEl = doc.selectFirst(".v_news_content, #vsb_content, .contents, .contentstyle, article");
        if (contentEl == null) {
            return null;
        }

        StringBuilder rawBuilder = new StringBuilder();
        Elements paragraphs = contentEl.select("p");
        if (!paragraphs.isEmpty()) {
            for (Element p : paragraphs) {
                String pText = p.text().trim();
                if (!pText.isEmpty()) {
                    rawBuilder.append(pText).append("\n\n");
                }
            }
        } else {
            rawBuilder.append(contentEl.text());
        }

        String rawText = rawBuilder.toString().trim();
        notice.setRawText(rawText);

        // 发布时间提取
        LocalDateTime publishedAt = extractPublishDate(doc);
        notice.setPublishedAt(publishedAt != null ? publishedAt : LocalDateTime.now());

        // 部门提取
        String dept = extractDept(doc, rawText);
        notice.setDept(dept);

        // 截止日期提取
        LocalDate deadline = extractDeadline(rawText);
        notice.setDeadline(deadline);

        return notice;
    }

    private LocalDateTime extractPublishDate(Document doc) {
        String allText = doc.text();
        Elements itemEls = doc.select(".item, .time, .date, .c_time");
        for (Element el : itemEls) {
            String t = el.text();
            Matcher m = DATE_PATTERN.matcher(t);
            if (m.find()) {
                try {
                    int year = Integer.parseInt(m.group(1));
                    int month = Integer.parseInt(m.group(2));
                    int day = Integer.parseInt(m.group(3));
                    return LocalDateTime.of(year, month, day, 0, 0);
                } catch (Exception ignored) {}
            }
        }
        Matcher m = DATE_PATTERN.matcher(allText);
        if (m.find()) {
            try {
                int year = Integer.parseInt(m.group(1));
                int month = Integer.parseInt(m.group(2));
                int day = Integer.parseInt(m.group(3));
                return LocalDateTime.of(year, month, day, 0, 0);
            } catch (Exception ignored) {}
        }
        return null;
    }

    private String extractDept(Document doc, String rawText) {
        Elements metaEls = doc.select(".item, .source, .author");
        for (Element el : metaEls) {
            String text = el.text();
            if (text.contains("来源：") || text.contains("部门：")) {
                String dept = text.replace("来源：", "").replace("部门：", "").trim();
                if (!dept.isBlank() && dept.length() <= 32) {
                    return dept;
                }
            }
        }
        if (rawText.contains("外国语学院")) return "外国语学院";
        if (rawText.contains("信息工程学院")) return "信息工程学院";
        if (rawText.contains("教务处")) return "教务处";
        if (rawText.contains("学工部") || rawText.contains("学生工作处")) return "学生工作处";
        return "贺州学院";
    }

    private LocalDate extractDeadline(String rawText) {
        Matcher m = DEADLINE_PATTERN.matcher(rawText);
        if (m.find()) {
            String dateStr = m.group(1).replace("年", "-").replace("月", "-").replace("日", "");
            try {
                String[] parts = dateStr.split("[-/]");
                if (parts.length >= 3) {
                    int year = Integer.parseInt(parts[0]);
                    int month = Integer.parseInt(parts[1]);
                    int day = Integer.parseInt(parts[2]);
                    return LocalDate.of(year, month, day);
                }
            } catch (Exception ignored) {}
        }
        return null;
    }
}
