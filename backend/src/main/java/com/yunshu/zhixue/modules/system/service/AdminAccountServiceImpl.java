package com.yunshu.zhixue.modules.system.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.yunshu.zhixue.common.constant.SecurityConstants;
import com.yunshu.zhixue.common.util.ShanghaiTime;
import com.yunshu.zhixue.modules.system.dto.AdminAccountDto;
import com.yunshu.zhixue.modules.system.entity.AdminUser;
import com.yunshu.zhixue.modules.system.entity.Role;
import com.yunshu.zhixue.modules.system.mapper.AdminUserMapper;
import com.yunshu.zhixue.modules.system.mapper.PermissionMapper;
import com.yunshu.zhixue.modules.system.mapper.RoleMapper;
import com.yunshu.zhixue.security.LoginUser;
import com.yunshu.zhixue.security.TokenAudience;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
public class AdminAccountServiceImpl implements AdminAccountService {

    private final AdminUserMapper adminUserMapper;
    private final RoleMapper roleMapper;
    private final PermissionMapper permissionMapper;

    public AdminAccountServiceImpl(AdminUserMapper adminUserMapper,
                                   RoleMapper roleMapper,
                                   PermissionMapper permissionMapper) {
        this.adminUserMapper = adminUserMapper;
        this.roleMapper = roleMapper;
        this.permissionMapper = permissionMapper;
    }

    @Override
    public AdminAccountDto findLoginAccount(String account) {
        AdminUser user = adminUserMapper.selectOne(Wrappers.<AdminUser>lambdaQuery()
                .eq(AdminUser::getUsername, account)
                .last("LIMIT 1"));
        if (user == null) {
            user = adminUserMapper.selectOne(Wrappers.<AdminUser>lambdaQuery()
                    .eq(AdminUser::getMobile, account)
                    .last("LIMIT 1"));
        }
        if (user == null) {
            return null;
        }
        return new AdminAccountDto(
                user.getId(),
                user.getUsername(),
                user.getPasswordHash(),
                user.getRoleId(),
                user.getStatus(),
                user.getIsBuiltin()
        );
    }

    @Override
    @Transactional
    public void updateLastLogin(long adminId) {
        LocalDateTime now = ShanghaiTime.nowUtc();
        adminUserMapper.update(null, Wrappers.<AdminUser>lambdaUpdate()
                .eq(AdminUser::getId, adminId)
                .set(AdminUser::getLastLoginAt, now)
                .set(AdminUser::getUpdatedAt, now));
    }

    @Override
    public LoginUser loadLoginUser(long adminId) {
        AdminUser user = adminUserMapper.selectById(adminId);
        if (user == null) {
            return null;
        }
        Role role = roleMapper.selectById(user.getRoleId());
        if (role == null) {
            return null;
        }

        Set<String> permissions = loadPermissions(role);
        boolean enabled = Integer.valueOf(1).equals(user.getStatus());
        return new LoginUser(
                user.getId(),
                user.getUsername(),
                TokenAudience.ADMIN,
                role.getId(),
                role.getName(),
                role.getCode(),
                permissions,
                enabled
        );
    }

    private Set<String> loadPermissions(Role role) {
        List<String> codes = SecurityConstants.ROLE_SUPER_ADMIN.equals(role.getCode())
                ? permissionMapper.selectAllLeafCodes()
                : permissionMapper.selectLeafCodesByRoleId(role.getId());
        return new HashSet<>(codes);
    }
}
