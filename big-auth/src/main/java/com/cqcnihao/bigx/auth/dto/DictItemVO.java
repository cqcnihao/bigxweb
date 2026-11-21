package com.cqcnihao.bigx.auth.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DictItemVO {

    private String dictCode;

    private String itemCode;

    private String itemValue;

    private String label;

    private String color;

    private String icon;

    private Integer sort;
}