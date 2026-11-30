package com.yunshu.zhixue.modules.system.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.yunshu.zhixue.modules.system.entity.Permission;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 权限点查询。仅叶子权限码（type = 2）参与接口鉴权，组节点用于权限树展示。
 */
@Mapper
public interface PermissionMapper extends BaseMapper<Permission> {

    @Select("""
            SELECT p.code
            FROM permission p
            JOIN role_permission rp ON rp.permission_id = p.id
            WHERE rp.role_id = #{roleId}
              AND p.type = 2
              AND p.delete_flag = 0
            ORDER BY p.sort_order, p.id
            """)
    List<String> selectLeafCodesByRoleId(@Param("roleId") Long roleId);

    @Select("""
            SELECT p.id
            FROM permission p
            JOIN role_permission rp ON rp.permission_id = p.id
            WHERE rp.role_id = #{roleId}
              AND p.type = 2
              AND p.delete_flag = 0
            """)
    List<Long> selectLeafIdsByRoleId(@Param("roleId") Long roleId);

    @Select("""
            SELECT code
            FROM permission
            WHERE type = 2
              AND delete_flag = 0
            ORDER BY sort_order, id
            """)
    List<String> selectAllLeafCodes();
}
