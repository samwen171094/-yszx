package com.yunshu.zhixue.modules.system.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.yunshu.zhixue.common.constant.SecurityConstants;
import com.yunshu.zhixue.common.exception.BizException;
import com.yunshu.zhixue.common.exception.ErrorCode;
import com.yunshu.zhixue.modules.system.dto.PermissionGroup;
import com.yunshu.zhixue.modules.system.dto.PermissionNode;
import com.yunshu.zhixue.modules.system.dto.RoleCreateRequest;
import com.yunshu.zhixue.modules.system.dto.RoleListItem;
import com.yunshu.zhixue.modules.system.dto.RolePermissionUpdateRequest;
import com.yunshu.zhixue.modules.system.entity.AdminUser;
import com.yunshu.zhixue.modules.system.entity.Permission;
import com.yunshu.zhixue.modules.system.entity.Role;
import com.yunshu.zhixue.modules.system.entity.RolePermission;
import com.yunshu.zhixue.modules.system.mapper.AdminUserMapper;
import com.yunshu.zhixue.modules.system.mapper.PermissionMapper;
import com.yunshu.zhixue.modules.system.mapper.RoleMapper;
import com.yunshu.zhixue.modules.system.mapper.RolePermissionMapper;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class RoleServiceImpl implements RoleService {

    private final RoleMapper roleMapper;
    private final AdminUserMapper adminUserMapper;
    private final PermissionMapper permissionMapper;
    private final RolePermissionMapper rolePermissionMapper;

    public RoleServiceImpl(RoleMapper roleMapper,
                           AdminUserMapper adminUserMapper,
                           PermissionMapper permissionMapper,
                           RolePermissionMapper rolePermissionMapper) {
        this.roleMapper = roleMapper;
        this.adminUserMapper = adminUserMapper;
        this.permissionMapper = permissionMapper;
        this.rolePermissionMapper = rolePermissionMapper;
    }

    @Override
    public List<RoleListItem> list() {
        return roleMapper.selectList(Wrappers.<Role>lambdaQuery().orderByAsc(Role::getId))
                .stream()
                .map(role -> new RoleListItem(
                        role.getId(),
                        role.getName(),
                        role.getCode(),
                        role.getDescription(),
                        adminUserMapper.selectCount(Wrappers.<AdminUser>lambdaQuery()
                                .eq(AdminUser::getRoleId, role.getId())),
                        SecurityConstants.ROLE_SUPER_ADMIN.equals(role.getCode()),
                        permissionMapper.selectLeafCodesByRoleId(role.getId())
                ))
                .toList();
    }

    @Override
    @Transactional
    public void create(RoleCreateRequest request) {
        String code = request.code().trim();
        if (roleMapper.selectCount(Wrappers.<Role>lambdaQuery().eq(Role::getCode, code)) > 0) {
            throw new BizException(ErrorCode.ADMIN_NAME_EXISTS, "角色编码已存在");
        }
        Role role = new Role();
        role.setName(request.name().trim());
        role.setCode(code);
        role.setDescription(trimToNull(request.description()));
        try {
            roleMapper.insert(role);
        } catch (DuplicateKeyException ex) {
            throw new BizException(ErrorCode.ADMIN_NAME_EXISTS, "角色编码已存在");
        }
    }

    @Override
    @Transactional
    public void delete(long id) {
        Role role = requireRole(id);
        if (SecurityConstants.ROLE_SUPER_ADMIN.equals(role.getCode())) {
            throw new BizException(ErrorCode.ADMIN_BUILTIN_PROTECTED, "超级管理员角色不可删除");
        }
        long userCount = adminUserMapper.selectCount(Wrappers.<AdminUser>lambdaQuery()
                .eq(AdminUser::getRoleId, id));
        if (userCount > 0) {
            throw new BizException(ErrorCode.ROLE_IN_USE);
        }
        rolePermissionMapper.delete(Wrappers.<RolePermission>lambdaQuery()
                .eq(RolePermission::getRoleId, id));
        roleMapper.deleteById(id);
    }

    @Override
    public List<PermissionGroup> permissionTree(Long roleId) {
        List<Permission> permissions = permissionMapper.selectList(Wrappers.<Permission>lambdaQuery()
                .orderByAsc(Permission::getSortOrder)
                .orderByAsc(Permission::getId));

        Set<Long> checkedIds = new HashSet<>();
        if (roleId != null) {
            Role role = requireRole(roleId);
            if (SecurityConstants.ROLE_SUPER_ADMIN.equals(role.getCode())) {
                permissions.stream()
                        .filter(permission -> Integer.valueOf(2).equals(permission.getType()))
                        .forEach(permission -> checkedIds.add(permission.getId()));
            } else {
                checkedIds.addAll(permissionMapper.selectLeafIdsByRoleId(roleId));
            }
        }

        Map<Long, List<Permission>> leavesByGroup = new HashMap<>();
        List<Permission> groups = new ArrayList<>();
        for (Permission permission : permissions) {
            if (Integer.valueOf(1).equals(permission.getType())) {
                groups.add(permission);
            } else if (Integer.valueOf(2).equals(permission.getType()) && permission.getParentId() != null) {
                leavesByGroup.computeIfAbsent(permission.getParentId(), key -> new ArrayList<>()).add(permission);
            }
        }

        List<PermissionGroup> result = new ArrayList<>();
        for (Permission group : groups) {
            List<PermissionNode> nodes = leavesByGroup.getOrDefault(group.getId(), List.of())
                    .stream()
                    .map(leaf -> new PermissionNode(leaf.getId(), leaf.getName(), leaf.getCode(),
                            checkedIds.contains(leaf.getId())))
                    .toList();
            result.add(new PermissionGroup(group.getId(), group.getName(), group.getCode(), nodes));
        }
        return result;
    }

    @Override
    @Transactional
    public void savePermissions(long roleId, RolePermissionUpdateRequest request) {
        Role role = requireRole(roleId);
        if (SecurityConstants.ROLE_SUPER_ADMIN.equals(role.getCode())) {
            throw new BizException(ErrorCode.ADMIN_BUILTIN_PROTECTED, "超级管理员角色权限不可编辑");
        }

        List<Long> permissionIds = List.copyOf(new LinkedHashSet<>(request.permissionIds()));
        List<Permission> selected = permissionIds.isEmpty()
                ? List.of()
                : permissionMapper.selectBatchIds(permissionIds);
        if (selected.size() != permissionIds.size()
                || selected.stream().anyMatch(permission -> !Integer.valueOf(2).equals(permission.getType()))) {
            throw new BizException(ErrorCode.PERMISSION_SAVE_FAILED);
        }

        Set<Long> groupIds = new LinkedHashSet<>();
        for (Permission permission : selected) {
            if (permission.getParentId() != null) {
                groupIds.add(permission.getParentId());
            }
        }

        try {
            rolePermissionMapper.delete(Wrappers.<RolePermission>lambdaQuery()
                    .eq(RolePermission::getRoleId, roleId));
            for (Long permissionId : permissionIds) {
                insertRolePermission(roleId, permissionId);
            }
            for (Long groupId : groupIds) {
                insertRolePermission(roleId, groupId);
            }
        } catch (DataAccessException ex) {
            throw new BizException(ErrorCode.PERMISSION_SAVE_FAILED);
        }
    }

    private void insertRolePermission(long roleId, long permissionId) {
        RolePermission relation = new RolePermission();
        relation.setRoleId(roleId);
        relation.setPermissionId(permissionId);
        rolePermissionMapper.insert(relation);
    }

    private Role requireRole(long id) {
        Role role = roleMapper.selectById(id);
        if (role == null) {
            throw new BizException(ErrorCode.NOT_FOUND);
        }
        return role;
    }

    private static String trimToNull(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        return value.trim();
    }
}
