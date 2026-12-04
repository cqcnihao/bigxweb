package com.cqcnihao.bigx.auth.dto;

import lombok.Data;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * 日历一致性巡检报告。
 * <p>
 * 检测两类外部漂移（绕过 Service 直接改库 / 历史缺陷遗留）：
 * <ul>
 *   <li>悬挂引用：日历行 holiday_id 指向已不存在的定义——判定不受影响（看 day_type），
 *       但名称反查与追溯断链；</li>
 *   <li>类型不符：定义区间内日历行 day_type 与定义期望不一致（定义放假但行是工作日）——
 *       直接影响业务判定正确性，属严重漂移。</li>
 * </ul>
 * 自愈方式：对漂移定义执行「编辑保存」（旧区间重置+新区间标注）即可重建物化。
 */
@Data
public class CalendarConsistencyVO {

    private List<DanglingRef> danglingRefs = new ArrayList<>();
    private List<TypeMismatch> typeMismatches = new ArrayList<>();

    @Data
    public static class DanglingRef {
        /** 日历行引用的定义 id（已不存在） */
        private Long holidayId;
        /** 引用该 id 的日历行数 */
        private Long refCount;
    }

    @Data
    public static class TypeMismatch {
        private String region;
        private LocalDate calendarDate;
        /** 实际 day_type：1-工作日 2-周末 3-节假日 4-调休上班 */
        private Integer dayType;
        /** 期望类型：3（放假定义）或 4（调休定义） */
        private Integer expectedType;
        /** 该日归属的定义（按区间匹配到的定义 id） */
        private Long holidayId;
        private String holidayName;
    }
}
