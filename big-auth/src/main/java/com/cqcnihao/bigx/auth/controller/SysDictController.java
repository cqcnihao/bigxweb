package com.cqcnihao.bigx.auth.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import com.cqcnihao.bigx.auth.dto.DictDataDTO;
import com.cqcnihao.bigx.auth.dto.DictItemVO;
import com.cqcnihao.bigx.auth.dto.DictTypeDTO;
import com.cqcnihao.bigx.auth.dto.DictTypeVO;
import com.cqcnihao.bigx.auth.entity.SysDictData;
import com.cqcnihao.bigx.auth.entity.SysDictType;
import com.cqcnihao.bigx.auth.service.DictService;
import com.cqcnihao.bigx.common.Result;
import com.cqcnihao.bigx.encrypt.annotation.SmEncrypt;
import com.cqcnihao.bigx.web.common.annotation.OperationLog;
import com.cqcnihao.bigx.web.common.controller.BaseController;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Locale;
import java.util.Map;

@Tag(name = "字典管理", description = "字典类型 + 字典项 CRUD（含多语言翻译）")
@RestController
@RequestMapping("/auth/dict")
@RequiredArgsConstructor
@SaCheckLogin
@SmEncrypt
public class SysDictController extends BaseController {

    private final DictService dictService;
    private final com.cqcnihao.bigx.auth.mapper.SysDictDataMapper dataMapper;

    private Locale resolveLocale(HttpServletRequest request) {
        String explicit = request.getParameter("lang");
        if (explicit != null && !explicit.isBlank()) {
            return Locale.forLanguageTag(explicit);
        }
        return LocaleContextHolder.getLocale();
    }

    // ==================== 查询 ====================

    @SaCheckPermission("auth:dict:list")
    @Operation(summary = "按类型查询字典项", description = "前端下拉框/表格用；lang 参数可选")
    @GetMapping("/{dictCode}")
    public Result<List<DictItemVO>> items(@PathVariable String dictCode,
                                           HttpServletRequest request) {
        return Result.success(dictService.getItems(dictCode, resolveLocale(request)));
    }

    @SaCheckPermission("auth:dict:list")
    @Operation(summary = "查询全部字典（仅启用类型）", description = "前端启动预加载")
    @GetMapping("/all")
    public Result<Map<String, List<DictItemVO>>> all(HttpServletRequest request) {
        return Result.success(dictService.getAll(resolveLocale(request)));
    }

    @SaCheckPermission("auth:dict:list")
    @Operation(summary = "查询全部字典（含类型元数据 + 禁用类型）", description = "管理页用")
    @GetMapping("/all-with-type")
    public Result<List<DictTypeVO>> allWithType(HttpServletRequest request) {
        return Result.success(dictService.getAllWithType(resolveLocale(request)));
    }

    @SaCheckPermission("auth:dict:list")
    @Operation(summary = "查单个字典项的显示标签")
    @GetMapping("/{dictCode}/{itemCode}/label")
    public Result<String> label(@PathVariable String dictCode,
                                @PathVariable String itemCode,
                                HttpServletRequest request) {
        return Result.success(dictService.getLabel(dictCode, itemCode, resolveLocale(request)));
    }

    @SaCheckPermission("auth:dict:list")
    @Operation(summary = "字典类型分页查询", description = "keyword 模糊匹配 dictCode/dictName")
    @GetMapping("/type/page")
    public Result<IPage<SysDictType>> pageType(
            @RequestParam(value = "pageNum", defaultValue = "1") long pageNum,
            @RequestParam(value = "pageSize", defaultValue = "10") long pageSize,
            @RequestParam(required = false) String keyword) {
        return Result.success(dictService.pageType(pageNum, pageSize, keyword));
    }

    @SaCheckPermission("auth:dict:list")
    @Operation(summary = "字典项分页查询", description = "keyword 模糊匹配 itemCode/label；status 可选筛选")
    @GetMapping("/data/page")
    public Result<IPage<SysDictData>> pageData(
            @RequestParam String dictCode,
            @RequestParam(value = "pageNum", defaultValue = "1") long pageNum,
            @RequestParam(value = "pageSize", defaultValue = "10") long pageSize,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Integer status) {
        return Result.success(dictService.pageData(pageNum, pageSize, dictCode, keyword, status));
    }

    // ==================== 字典类型 CRUD ====================

    @SaCheckPermission("auth:dict:create")
    @Operation(summary = "新增字典类型")
    @PostMapping("/type")
    @OperationLog(module = "字典管理", operationType = "create", description = "新增字典类型")
    public Result<DictTypeVO> createType(@Valid @RequestBody DictTypeDTO dto) {
        return Result.success(dictService.createType(dto));
    }

    @SaCheckPermission("auth:dict:update")
    @Operation(summary = "编辑字典类型")
    @PutMapping("/type")
    @OperationLog(module = "字典管理", operationType = "update", description = "编辑字典类型")
    public Result<DictTypeVO> updateType(@Valid @RequestBody DictTypeDTO dto) {
        return Result.success(dictService.updateType(dto));
    }

    @SaCheckPermission("auth:dict:delete")
    @Operation(summary = "删除字典类型", description = "同时删除该类型下所有字典项及其多语言翻译")
    @DeleteMapping("/type/{dictCode}")
    @OperationLog(module = "字典管理", operationType = "delete", description = "删除字典类型")
    public Result<Void> deleteType(@PathVariable String dictCode) {
        dictService.deleteType(dictCode);
        return Result.success();
    }

    // ==================== 字典项 CRUD ====================

    @SaCheckPermission("auth:dict:create")
    @Operation(summary = "新增字典项", description = "可带 translations 数组一次写入多语言翻译")
    @PostMapping("/data")
    @OperationLog(module = "字典管理", operationType = "create", description = "新增字典项")
    public Result<Long> createData(@Valid @RequestBody DictDataDTO dto) {
        return Result.success(dictService.createData(dto));
    }

    @SaCheckPermission("auth:dict:list")
    @Operation(summary = "查询某类型下全部字典项（含翻译）", description = "编辑页回显用")
    @GetMapping("/data")
    public Result<List<SysDictData>> listData(@RequestParam String dictCode) {
        return Result.success(dataMapper.selectList(Wrappers.<SysDictData>lambdaQuery()
                .eq(SysDictData::getDictCode, dictCode)
                .orderByAsc(SysDictData::getSort)));
    }

    @SaCheckPermission("auth:dict:update")
    @Operation(summary = "编辑字典项")
    @PutMapping("/data")
    @OperationLog(module = "字典管理", operationType = "update", description = "编辑字典项")
    public Result<Void> updateData(@Valid @RequestBody DictDataDTO dto) {
        dictService.updateData(dto);
        return Result.success();
    }

    @SaCheckPermission("auth:dict:delete")
    @Operation(summary = "删除字典项", description = "同时删除其多语言翻译")
    @DeleteMapping("/data/{id}")
    @OperationLog(module = "字典管理", operationType = "delete", description = "删除字典项")
    public Result<Void> deleteData(@PathVariable Long id) {
        dictService.deleteData(id);
        return Result.success();
    }

    // ==================== 缓存 ====================

    @SaCheckPermission("auth:dict:list")
    @Operation(summary = "查询字典项的多语言翻译", description = "打开翻译对话框时调用")
    @GetMapping("/data/{id}/translations")
    public Result<List<DictDataDTO.LangEntry>> getTranslations(@PathVariable Long id) {
        return Result.success(dictService.getTranslations(id));
    }

    @SaCheckPermission("auth:dict:refresh")
    @Operation(summary = "手动刷新字典缓存")
    @GetMapping("/cache/refresh")
    @OperationLog(module = "字典管理", operationType = "other", description = "刷新字典缓存")
    public Result<Void> refreshCache(@RequestParam(required = false) String dictCode) {
        if (dictCode != null && !dictCode.isBlank()) {
            dictService.refreshCache(dictCode);
        } else {
            dictService.refreshCache();
        }
        return Result.success();
    }
}