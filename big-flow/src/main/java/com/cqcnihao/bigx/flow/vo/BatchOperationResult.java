package com.cqcnihao.bigx.flow.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

/**
 * 批量操作结果
 * 
 * @author bigweb
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "批量操作结果")
public class BatchOperationResult {

    @Schema(description = "总数量", example = "10")
    private Integer totalCount;

    @Schema(description = "成功数量", example = "8")
    private Integer successCount;

    @Schema(description = "失败数量", example = "2")
    private Integer failCount;

    @Schema(description = "成功的任务ID列表")
    @Builder.Default
    private List<String> successList = new ArrayList<>();

    @Schema(description = "失败的任务详情列表")
    @Builder.Default
    private List<FailDetail> failList = new ArrayList<>();

    /**
     * 失败详情
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @Schema(description = "失败详情")
    public static class FailDetail {
        
        @Schema(description = "任务ID", example = "12345")
        private String taskId;
        
        @Schema(description = "失败原因", example = "任务不存在")
        private String reason;
    }

    /**
     * 添加成功记录
     */
    public void addSuccess(String taskId) {
        this.successList.add(taskId);
        this.successCount++;
    }

    /**
     * 添加失败记录
     */
    public void addFail(String taskId, String reason) {
        this.failList.add(FailDetail.builder()
                .taskId(taskId)
                .reason(reason)
                .build());
        this.failCount++;
    }

    /**
     * 初始化
     */
    public static BatchOperationResult init(int totalCount) {
        return BatchOperationResult.builder()
                .totalCount(totalCount)
                .successCount(0)
                .failCount(0)
                .successList(new ArrayList<>())
                .failList(new ArrayList<>())
                .build();
    }
}
