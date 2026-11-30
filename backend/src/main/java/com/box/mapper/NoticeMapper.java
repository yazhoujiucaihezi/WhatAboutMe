package com.box.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.box.entity.Notice;

/**
 * 通知 Mapper。
 *
 * <p>只有基础 CRUD。注意 {@code raw_text} 是引用校验的唯一比对源，
 * 查询后<b>不要做任何清洗</b>（不要 trim、不要合并换行），
 * 归一化统一在 {@code QuoteVerifier} 里做。
 */
public interface NoticeMapper extends BaseMapper<Notice> {
}
