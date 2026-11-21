package com.cqcnihao.bigx.auth.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.cqcnihao.bigx.auth.dto.DictDataDTO;
import com.cqcnihao.bigx.auth.dto.DictDataDTO.LangEntry;
import com.cqcnihao.bigx.auth.dto.DictItemVO;
import com.cqcnihao.bigx.auth.dto.DictTypeDTO;
import com.cqcnihao.bigx.auth.dto.DictTypeVO;
import com.cqcnihao.bigx.auth.entity.SysDictData;
import com.cqcnihao.bigx.auth.entity.SysDictType;

import java.util.List;
import java.util.Locale;
import java.util.Map;

public interface DictService {

    String DEFAULT_LANG = "zh-CN";

    List<DictItemVO> getItems(String dictCode, String langCode);
    List<DictItemVO> getItems(String dictCode, Locale locale);

    Map<String, List<DictItemVO>> getAll(String langCode);
    Map<String, List<DictItemVO>> getAll(Locale locale);

    List<DictTypeVO> getAllWithType(String langCode);
    List<DictTypeVO> getAllWithType(Locale locale);

    String getLabel(String dictCode, String itemCode, Locale locale);
    String getLabel(String dictCode, String itemCode, String langCode);

    void refreshCache();
    void refreshCache(String dictCode);

    IPage<SysDictType> pageType(long current, long size, String keyword);

    IPage<SysDictData> pageData(long current, long size, String dictCode, String keyword, Integer status);

    DictTypeVO createType(DictTypeDTO dto);
    DictTypeVO updateType(DictTypeDTO dto);
    void deleteType(String dictCode);

    Long createData(DictDataDTO dto);
    void updateData(DictDataDTO dto);
    void deleteData(Long id);

    void saveTranslations(Long dataId, List<LangEntry> entries);

    List<LangEntry> getTranslations(Long dataId);
}