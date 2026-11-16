package com.box.service;

import com.box.dto.NoticeCreateDTO;
import com.box.entity.Notice;
import com.box.vo.NoticeSummaryVO;

import java.util.List;

public interface NoticeService {
    List<NoticeSummaryVO> getNoticesByKeyWord(String keyWord);

    Notice getById(Long id);

    Long create(NoticeCreateDTO dto);
}
