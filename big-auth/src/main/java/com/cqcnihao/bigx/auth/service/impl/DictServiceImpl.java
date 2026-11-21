package com.cqcnihao.bigx.auth.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cqcnihao.bigx.auth.dto.DictDataDTO;
import com.cqcnihao.bigx.auth.dto.DictDataDTO.LangEntry;
import com.cqcnihao.bigx.auth.dto.DictItemVO;
import com.cqcnihao.bigx.auth.dto.DictTypeDTO;
import com.cqcnihao.bigx.auth.dto.DictTypeVO;
import com.cqcnihao.bigx.auth.entity.SysDictData;
import com.cqcnihao.bigx.auth.entity.SysDictDataLang;
import com.cqcnihao.bigx.auth.entity.SysDictType;
import com.cqcnihao.bigx.auth.mapper.SysDictDataLangMapper;
import com.cqcnihao.bigx.auth.mapper.SysDictDataMapper;
import com.cqcnihao.bigx.auth.mapper.SysDictTypeMapper;
import com.cqcnihao.bigx.auth.service.DictService;
import com.cqcnihao.bigx.core.exception.BusinessException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class DictServiceImpl implements DictService {

    private final SysDictTypeMapper typeMapper;
    private final SysDictDataMapper dataMapper;
    private final SysDictDataLangMapper langMapper;
    private final CacheManager cacheManager;

    private String normalizeLang(Locale locale) {
        return locale == null ? DEFAULT_LANG : locale.toLanguageTag();
    }

    @Override
    public List<DictItemVO> getItems(String dictCode, Locale locale) {
        return getItems(dictCode, normalizeLang(locale));
    }

    @Override
    @Cacheable(cacheNames = "dict", key = "'item:' + #dictCode + ':' + #langCode")
    public List<DictItemVO> getItems(String dictCode, String langCode) {
        List<SysDictData> list = dataMapper.selectLocalized(dictCode, langCode);
        if (list.isEmpty()) {
            return Collections.emptyList();
        }
        return list.stream()
                .map(d -> DictItemVO.builder()
                        .dictCode(d.getDictCode())
                        .itemCode(d.getItemCode())
                        .itemValue(d.getItemValue())
                        .label(d.getLocalizedLabel() != null ? d.getLocalizedLabel() : d.getLabel())
                        .color(d.getColor())
                        .icon(d.getIcon())
                        .sort(d.getSort())
                        .build())
                .collect(Collectors.toList());
    }

    @Override
    public Map<String, List<DictItemVO>> getAll(Locale locale) {
        return getAll(normalizeLang(locale));
    }

    @Override
    @Cacheable(cacheNames = "dict", key = "'all:' + #langCode")
    public Map<String, List<DictItemVO>> getAll(String langCode) {
        List<SysDictType> types = typeMapper.selectList(
                new LambdaQueryWrapper<SysDictType>().eq(SysDictType::getStatus, 1));
        Map<String, List<DictItemVO>> result = new LinkedHashMap<>();
        for (SysDictType t : types) {
            result.put(t.getDictCode(), getItems(t.getDictCode(), langCode));
        }
        return result;
    }

    @Override
    public List<DictTypeVO> getAllWithType(Locale locale) {
        return getAllWithType(normalizeLang(locale));
    }

    @Override
    public List<DictTypeVO> getAllWithType(String langCode) {
        List<SysDictType> types = typeMapper.selectList(null);
        List<DictTypeVO> result = new ArrayList<>();
        for (SysDictType t : types) {
            result.add(DictTypeVO.builder()
                    .dictCode(t.getDictCode())
                    .dictName(t.getDictName())
                    .remark(t.getRemark())
                    .sort(t.getSort())
                    .status(t.getStatus())
                    .items(getItems(t.getDictCode(), langCode))
                    .build());
        }
        return result;
    }

    @Override
    public String getLabel(String dictCode, String itemCode, Locale locale) {
        return getLabel(dictCode, itemCode, normalizeLang(locale));
    }

    @Override
    public String getLabel(String dictCode, String itemCode, String langCode) {
        List<DictItemVO> items = getItems(dictCode, langCode);
        return items.stream()
                .filter(i -> i.getItemCode().equals(itemCode))
                .map(DictItemVO::getLabel)
                .findFirst()
                .orElse(null);
    }

    @Override
    public void refreshCache() {
        Cache cache = cacheManager.getCache("dict");
        if (cache != null) {
            cache.clear();
            log.info("dict cache evicted: all entries");
        }
    }

    @Override
    public void refreshCache(String dictCode) {
        Cache cache = cacheManager.getCache("dict");
        if (cache == null) return;
        cache.clear();
        log.info("dict cache evicted (bulk): dictCode={}", dictCode);
    }

    @Override
    public IPage<SysDictType> pageType(long current, long size, String keyword) {
        Page<SysDictType> page = new Page<>(current, size);
        LambdaQueryWrapper<SysDictType> wrapper = new LambdaQueryWrapper<>();
        if (keyword != null && !keyword.isBlank()) {
            wrapper.and(w -> w.like(SysDictType::getDictCode, keyword)
                    .or().like(SysDictType::getDictName, keyword));
        }
        wrapper.orderByAsc(SysDictType::getSort).orderByAsc(SysDictType::getId);
        return typeMapper.selectPage(page, wrapper);
    }

    @Override
    public IPage<SysDictData> pageData(long current, long size, String dictCode, String keyword, Integer status) {
        Page<SysDictData> page = new Page<>(current, size);
        LambdaQueryWrapper<SysDictData> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SysDictData::getDictCode, dictCode);
        if (keyword != null && !keyword.isBlank()) {
            wrapper.and(w -> w.like(SysDictData::getItemCode, keyword)
                    .or().like(SysDictData::getLabel, keyword));
        }
        if (status != null) {
            wrapper.eq(SysDictData::getStatus, status);
        }
        wrapper.orderByAsc(SysDictData::getSort).orderByAsc(SysDictData::getId);
        return dataMapper.selectPage(page, wrapper);
    }

    @Override
    @Transactional
    public DictTypeVO createType(DictTypeDTO dto) {
        Long exists = typeMapper.selectCount(
                new LambdaQueryWrapper<SysDictType>().eq(SysDictType::getDictCode, dto.getDictCode()));
        if (exists > 0) {
            throw new BusinessException("DICT_CODE_EXISTS", "�ֵ�����Ѵ���: " + dto.getDictCode());
        }
        SysDictType t = new SysDictType();
        t.setDictCode(dto.getDictCode());
        t.setDictName(dto.getDictName());
        t.setRemark(dto.getRemark());
        t.setSort(dto.getSort() != null ? dto.getSort() : 0);
        t.setStatus(dto.getStatus() != null ? dto.getStatus() : 1);
        t.setCreateTime(LocalDateTime.now());
        t.setUpdateTime(LocalDateTime.now());
        typeMapper.insert(t);

        DictTypeVO vo = new DictTypeVO();
        vo.setDictCode(t.getDictCode());
        vo.setDictName(t.getDictName());
        vo.setRemark(t.getRemark());
        vo.setSort(t.getSort());
        vo.setStatus(t.getStatus());
        vo.setItems(Collections.emptyList());
        return vo;
    }

    @Override
    @Transactional
    public DictTypeVO updateType(DictTypeDTO dto) {
        if (dto.getId() == null) {
            throw new BusinessException("DICT_ID_REQUIRED", "�༭�ֵ�����ʱ id ����Ϊ��");
        }
        SysDictType t = typeMapper.selectById(dto.getId());
        if (t == null) {
            throw new BusinessException("DICT_NOT_FOUND", "�ֵ����Ͳ�����");
        }
        t.setDictName(dto.getDictName());
        t.setRemark(dto.getRemark());
        t.setSort(dto.getSort() != null ? dto.getSort() : 0);
        t.setStatus(dto.getStatus() != null ? dto.getStatus() : 1);
        t.setUpdateTime(LocalDateTime.now());
        typeMapper.updateById(t);
        refreshCache(t.getDictCode());

        DictTypeVO vo = new DictTypeVO();
        vo.setDictCode(t.getDictCode());
        vo.setDictName(t.getDictName());
        vo.setRemark(t.getRemark());
        vo.setSort(t.getSort());
        vo.setStatus(t.getStatus());
        vo.setItems(getItems(t.getDictCode(), DEFAULT_LANG));
        return vo;
    }

    @Override
    @Transactional
    public void deleteType(String dictCode) {
        Long exists = typeMapper.selectCount(
                new LambdaQueryWrapper<SysDictType>().eq(SysDictType::getDictCode, dictCode));
        if (exists == 0) {
            throw new BusinessException("DICT_NOT_FOUND", "�ֵ����Ͳ�����: " + dictCode);
        }
        List<SysDictData> dataList = dataMapper.selectList(
                new LambdaQueryWrapper<SysDictData>().eq(SysDictData::getDictCode, dictCode));
        for (SysDictData d : dataList) {
            langMapper.delete(new LambdaQueryWrapper<SysDictDataLang>()
                    .eq(SysDictDataLang::getDataId, d.getId()));
        }
        dataMapper.delete(new LambdaQueryWrapper<SysDictData>().eq(SysDictData::getDictCode, dictCode));
        typeMapper.delete(new LambdaQueryWrapper<SysDictType>().eq(SysDictType::getDictCode, dictCode));
        refreshCache(dictCode);
    }

    @Override
    @Transactional
    public Long createData(DictDataDTO dto) {
        Long typeCount = typeMapper.selectCount(
                new LambdaQueryWrapper<SysDictType>().eq(SysDictType::getDictCode, dto.getDictCode()));
        if (typeCount == 0) {
            throw new BusinessException("DICT_TYPE_NOT_FOUND", "�ֵ����Ͳ�����: " + dto.getDictCode());
        }
        SysDictData d = new SysDictData();
        d.setDictCode(dto.getDictCode());
        d.setItemCode(dto.getItemCode());
        d.setItemValue(dto.getItemValue());
        d.setLabel(dto.getLabel());
        d.setColor(dto.getColor());
        d.setIcon(dto.getIcon());
        d.setRemark(dto.getRemark());
        d.setSort(dto.getSort() != null ? dto.getSort() : 0);
        d.setStatus(dto.getStatus() != null ? dto.getStatus() : 1);
        d.setCreateTime(LocalDateTime.now());
        d.setUpdateTime(LocalDateTime.now());
        dataMapper.insert(d);

        if (dto.getTranslations() != null && !dto.getTranslations().isEmpty()) {
            saveTranslations(d.getId(), dto.getTranslations());
        }
        refreshCache(dto.getDictCode());
        return d.getId();
    }

    @Override
    @Transactional
    public void updateData(DictDataDTO dto) {
        if (dto.getId() == null) {
            throw new BusinessException("DATA_ID_REQUIRED", "�༭�ֵ���ʱ id ����Ϊ��");
        }
        SysDictData d = dataMapper.selectById(dto.getId());
        if (d == null) {
            throw new BusinessException("DATA_NOT_FOUND", "�ֵ������");
        }
        d.setItemCode(dto.getItemCode());
        d.setItemValue(dto.getItemValue());
        d.setLabel(dto.getLabel());
        d.setColor(dto.getColor());
        d.setIcon(dto.getIcon());
        d.setRemark(dto.getRemark());
        d.setSort(dto.getSort() != null ? dto.getSort() : 0);
        d.setStatus(dto.getStatus() != null ? dto.getStatus() : 1);
        d.setUpdateTime(LocalDateTime.now());
        dataMapper.updateById(d);

        if (dto.getTranslations() != null) {
            saveTranslations(d.getId(), dto.getTranslations());
        }
        refreshCache(d.getDictCode());
    }

    @Override
    @Transactional
    public void deleteData(Long id) {
        SysDictData d = dataMapper.selectById(id);
        if (d == null) {
            throw new BusinessException("DATA_NOT_FOUND", "�ֵ������");
        }
        langMapper.delete(new LambdaQueryWrapper<SysDictDataLang>()
                .eq(SysDictDataLang::getDataId, id));
        dataMapper.deleteById(id);
        refreshCache(d.getDictCode());
    }

    @Override
    @Transactional
    public void saveTranslations(Long dataId, List<LangEntry> entries) {
        langMapper.delete(new LambdaQueryWrapper<SysDictDataLang>()
                .eq(SysDictDataLang::getDataId, dataId));
        if (entries == null || entries.isEmpty()) return;
        for (LangEntry e : entries) {
            SysDictDataLang t = new SysDictDataLang();
            t.setDataId(dataId);
            t.setLangCode(e.getLangCode());
            t.setLabel(e.getLabel());
            t.setCreateTime(LocalDateTime.now());
            t.setUpdateTime(LocalDateTime.now());
            langMapper.insert(t);
        }
    }

    @Override
    public List<LangEntry> getTranslations(Long dataId) {
        List<SysDictDataLang> langs = langMapper.selectList(
                new LambdaQueryWrapper<SysDictDataLang>()
                        .eq(SysDictDataLang::getDataId, dataId)
                        .orderByAsc(SysDictDataLang::getLangCode));
        return langs.stream().map(l -> {
            LangEntry e = new LangEntry();
            e.setLangCode(l.getLangCode());
            e.setLabel(l.getLabel());
            return e;
        }).toList();
    }
}