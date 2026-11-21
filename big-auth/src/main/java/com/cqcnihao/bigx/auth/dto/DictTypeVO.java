package com.cqcnihao.bigx.auth.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DictTypeVO {

    private String dictCode;

    private String dictName;

    private String remark;

    private Integer sort;

    private Integer status;

    private List<DictItemVO> items;
}