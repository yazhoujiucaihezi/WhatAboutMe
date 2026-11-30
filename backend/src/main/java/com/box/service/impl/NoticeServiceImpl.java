package com.box.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.box.dto.NoticeCreateDTO;
import com.box.entity.Notice;
import com.box.mapper.NoticeMapper;
import com.box.service.NoticeService;
import com.box.vo.NoticeSummaryVO;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class NoticeServiceImpl implements NoticeService {

    private final NoticeMapper noticeMapper;

    @Override
    public List<NoticeSummaryVO> getNoticesByKeyWord(String keyWord) {
        List<NoticeSummaryVO> vos = new ArrayList<>();
        List<Notice> notices;
        if (keyWord != null) {
            notices = noticeMapper.selectList(
                    new LambdaQueryWrapper<Notice>()
                            .like(Notice::getTitle, keyWord)
                            .or()
                            .like(Notice::getDept, keyWord)
                            .orderByDesc(Notice::getId)
            );
        }
        else {
            notices = noticeMapper.selectList(
                    new LambdaQueryWrapper<Notice>()
                            .orderByDesc(Notice::getId)
            );
        }
        for (Notice notice : notices) {
            vos.add(NoticeSummaryVO.from(notice));
        }
        return vos;
    }

    @Override
    public Notice getById(Long id) {
        return noticeMapper.selectById(id);
    }

    @Override
    public Long create(NoticeCreateDTO dto) {
        Notice notice = new Notice();
        notice.setTitle(dto.getTitle().trim());
        notice.setDept(dto.getDept() != null ? dto.getDept().trim() : null);
        notice.setRawText(dto.getRawText().trim());
        notice.setSourceUrl(dto.getSourceUrl() != null ? dto.getSourceUrl().trim() : null);
        if (dto.getDeadline() != null && !dto.getDeadline().isBlank()) {
            notice.setDeadline(java.time.LocalDate.parse(dto.getDeadline().trim()));
        }
        notice.setCreatedAt(java.time.LocalDateTime.now());
        notice.setPublishedAt(java.time.LocalDateTime.now());
        noticeMapper.insert(notice);
        return notice.getId();
    }
}
