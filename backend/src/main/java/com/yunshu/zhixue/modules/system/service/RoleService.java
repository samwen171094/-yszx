package com.yunshu.zhixue.modules.system.service;

import com.yunshu.zhixue.modules.system.dto.PermissionGroup;
import com.yunshu.zhixue.modules.system.dto.RoleCreateRequest;
import com.yunshu.zhixue.modules.system.dto.RoleListItem;
import com.yunshu.zhixue.modules.system.dto.RolePermissionUpdateRequest;

import java.util.List;

public interface RoleService {

    List<RoleListItem> list();

    void create(RoleCreateRequest request);

    void delete(long id);

    List<PermissionGroup> permissionTree(Long roleId);

    void savePermissions(long roleId, RolePermissionUpdateRequest request);
}
