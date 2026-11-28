package com.cqcnihao.bigx.auth.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * 权限码 ↔ 菜单 一致性巡检报告（方案C：双轨维护下的强关联校验）
 * 四类问题：悬空 perms / 孤儿权限码 / 重复绑定 / 角色双轨不匹配
 */
@Data
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ConsistencyReportVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 悬空 perms：菜单绑定的权限码在 sys_permission 中不存在 */
    private List<DanglingPerm> danglingPerms = new ArrayList<>();

    /** 孤儿权限码：sys_permission 中无任何菜单引用（仅统计按钮/菜单类用途的码） */
    private List<OrphanCode> orphanCodes = new ArrayList<>();

    /** 重复绑定：同一权限码被多个菜单节点绑定 */
    private List<DuplicateBinding> duplicateBindings = new ArrayList<>();

    /** 角色双轨不匹配：sys_role_menu 与 sys_role_permission 不一致 */
    private List<RoleMismatch> roleMismatches = new ArrayList<>();

    @Data
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class DanglingPerm implements Serializable {
        @Serial
        private static final long serialVersionUID = 1L;
        private Long menuId;
        private String menuName;
        private String perms;
    }

    @Data
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class OrphanCode implements Serializable {
        @Serial
        private static final long serialVersionUID = 1L;
        private String permCode;
        private String permName;
    }

    @Data
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class DuplicateBinding implements Serializable {
        @Serial
        private static final long serialVersionUID = 1L;
        private String perms;
        /** 绑定该权限码的所有菜单节点 "id:名称" */
        private List<String> menuRefs = new ArrayList<>();
    }

    @Data
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class RoleMismatch implements Serializable {
        @Serial
        private static final long serialVersionUID = 1L;
        private String roleCode;
        /** MENU_WITHOUT_PERM-有菜单缺权限码 / PERM_WITHOUT_MENU-有权限码缺菜单 */
        private String type;
        private String detail;
    }
}
