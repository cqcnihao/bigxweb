package com.cqcnihao.bigx.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDate;

/**
 * 节假日/调休上送 DTO。
 * <p>
 * 两种用法（holidayType 区分）：
 * <ul>
 *   <li>1 法定放假：startDate ~ endDate 全区间置为「节假日」（如春节 [2-10, 2-17]）；</li>
 *   <li>2 调休上班：startDate ~ endDate 置为「调休上班」（周末补班，如 [1-26, 1-26]）。</li>
 * </ul>
 * 长度约束与表列宽对齐，超长在参数校验层拒绝（而非数据库层 500）。
 */
@Data
public class HolidayDTO {

    /** 地区编码，为空取默认 CN；预留多地区日历扩展（格式校验在 service 层） */
    @Size(max = 32, message = "地区编码过长")
    private String region;

    /** 地区参考时区（IANA），为空取默认 Asia/Shanghai（合法性校验在 service 层） */
    @Size(max = 64, message = "时区过长")
    private String timezone;

    @NotBlank(message = "节假日名称不能为空")
    @Size(max = 64, message = "节假日名称不能超过 64 字符")
    private String holidayName;

    /** 1-法定放假 2-调休上班 */
    @NotNull(message = "节假日类型不能为空")
    private Integer holidayType;

    /** 节日类别 1-国家法定 2-部分公民 3-地方/企业，为空默认 1 */
    private Integer holidayKind;

    @NotNull(message = "起始日期不能为空")
    private LocalDate startDate;

    /** 结束日期，为空取 startDate（单日） */
    private LocalDate endDate;

    @Size(max = 256, message = "备注不能超过 256 字符")
    private String remark;
}
