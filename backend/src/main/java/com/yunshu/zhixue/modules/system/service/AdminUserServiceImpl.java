package com.yunshu.zhixue.modules.system.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.yunshu.zhixue.common.constant.SecurityConstants;
import com.yunshu.zhixue.common.exception.BizException;
import com.yunshu.zhixue.common.exception.ErrorCode;
import com.yunshu.zhixue.common.response.PageResult;
import com.yunshu.zhixue.common.util.ShanghaiTime;
import com.yunshu.zhixue.modules.system.dto.BatchIdsRequest;
import com.yunshu.zhixue.modules.system.dto.BatchStatusRequest;
import com.yunshu.zhixue.modules.system.dto.ResetPasswordResponse;
import com.yunshu.zhixue.modules.system.dto.RoleOption;
import com.yunshu.zhixue.modules.system.dto.UserCreateRequest;
import com.yunshu.zhixue.modules.system.dto.UserDetailResponse;
import com.yunshu.zhixue.modules.system.dto.UserListItem;
import com.yunshu.zhixue.modules.system.dto.UserUpdateRequest;
import com.yunshu.zhixue.modules.system.entity.AdminUser;
import com.yunshu.zhixue.modules.system.entity.Role;
import com.yunshu.zhixue.modules.system.mapper.AdminUserMapper;
import com.yunshu.zhixue.modules.system.mapper.RoleMapper;
import com.yunshu.zhixue.security.LoginUser;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@Service
public class AdminUserServiceImpl implements AdminUserService {

    private final AdminUserMapper adminUserMapper;
    private final RoleMapper roleMapper;
    private final PasswordEncoder passwordEncoder;
    private final SystemSettingService systemSettingService;
    private final OperationLogService operationLogService;
    private final String defaultPassword;

    public AdminUserServiceImpl(AdminUserMapper adminUserMapper,
                                RoleMapper roleMapper,
                                PasswordEncoder passwordEncoder,
                                SystemSettingService systemSettingService,
                                OperationLogService operationLogService,
                                @Value("${app.default-password:}") String defaultPassword) {
        this.adminUserMapper = adminUserMapper;
        this.roleMapper = roleMapper;
        this.passwordEncoder = passwordEncoder;
        this.systemSettingService = systemSettingService;
        this.operationLogService = operationLogService;
        this.defaultPassword = defaultPassword;
    }

    @Override
    public PageResult<UserListItem> list(String keyword, Long roleId, Integer status, int page, int pageSize) {
        int safePage = Math.max(page, 1);
        int safeSize = pageSize <= 0 ? 10 : Math.min(pageSize, 100);

        var wrapper = Wrappers.<AdminUser>lambdaQuery();
        String normalizedKeyword = trimToNull(keyword);
        if (normalizedKeyword != null) {
            wrapper.and(w -> w.like(AdminUser::getUsername, normalizedKeyword)
                    .or().like(AdminUser::getMobile, normalizedKeyword));
        }
        if (roleId != null) {
            wrapper.eq(AdminUser::getRoleId, roleId);
        }
        if (status != null) {
            wrapper.eq(AdminUser::getStatus, status);
        }
        wrapper.orderByDesc(AdminUser::getCreatedAt).orderByDesc(AdminUser::getId);

        Page<AdminUser> result = adminUserMapper.selectPage(new Page<>(safePage, safeSize), wrapper);
        Map<Long, Role> roles = loadRoleMap();
        String avatarUrl = systemSettingService.getDefaultAvatarUrl();

        return PageResult.of(result, user -> toListItem(user, roles.get(user.getRoleId()), avatarUrl));
    }

    @Override
    @Transactional
    public void create(UserCreateRequest request) {
        Role role = requireAssignableRole(request.roleId());
        String username = request.username().trim();
        String mobile = request.mobile().trim();
        ensureUsernameAvailable(username, null);
        ensureMobileAvailable(mobile, null);

        AdminUser user = new AdminUser();
        user.setUsername(username);
        user.setMobile(mobile);
        user.setEmail(trimToNull(request.email()));
        user.setRoleId(role.getId());
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setStatus(request.status());
        user.setIsBuiltin(0);
        try {
            adminUserMapper.insert(user);
        } catch (DataIntegrityViolationException ex) {
            throw mapDuplicateKey(ex);
        }
    }

    @Override
    @Transactional
    public void update(long id, UserUpdateRequest request, LoginUser current) {
        AdminUser existing = requireUser(id);
        Role role = requireAssignableRole(request.roleId());

        if (Integer.valueOf(1).equals(existing.getIsBuiltin())
                && !Objects.equals(existing.getRoleId(), request.roleId())) {
            throw new BizException(ErrorCode.ADMIN_BUILTIN_PROTECTED, "内置账号的角色不可修改");
        }
        if (current != null && current.getUserId() == id && request.status() == 0) {
            throw new BizException(ErrorCode.ADMIN_BUILTIN_PROTECTED, "不能禁用当前登录账号");
        }

        String username = request.username().trim();
        String mobile = request.mobile().trim();
        ensureUsernameAvailable(username, id);
        ensureMobileAvailable(mobile, id);

        var update = Wrappers.<AdminUser>lambdaUpdate()
                .eq(AdminUser::getId, id)
                .set(AdminUser::getUsername, username)
                .set(AdminUser::getMobile, mobile)
                .set(AdminUser::getEmail, trimToNull(request.email()))
                .set(AdminUser::getRoleId, role.getId())
                .set(AdminUser::getStatus, request.status())
                .set(AdminUser::getUpdatedAt, ShanghaiTime.nowUtc());
        if (StringUtils.hasText(request.newPassword())) {
            update.set(AdminUser::getPasswordHash, passwordEncoder.encode(request.newPassword()));
        }
        try {
            adminUserMapper.update(null, update);
        } catch (DataIntegrityViolationException ex) {
            throw mapDuplicateKey(ex);
        }
    }

    @Override
    @Transactional
    public void batchStatus(BatchStatusRequest request, LoginUser current) {
        List<Long> ids = distinctIds(request.ids());
        if (current != null && ids.contains(current.getUserId())) {
            throw new BizException(ErrorCode.ADMIN_BUILTIN_PROTECTED, "不能对当前登录账号执行该操作");
        }
        long count = adminUserMapper.selectCount(Wrappers.<AdminUser>lambdaQuery().in(AdminUser::getId, ids));
        if (count != ids.size()) {
            throw new BizException(ErrorCode.NOT_FOUND, "部分用户不存在或已被删除");
        }
        adminUserMapper.update(null, Wrappers.<AdminUser>lambdaUpdate()
                .in(AdminUser::getId, ids)
                .set(AdminUser::getStatus, request.status())
                .set(AdminUser::getUpdatedAt, ShanghaiTime.nowUtc()));
    }

    @Override
    @Transactional
    public void delete(long id, LoginUser current) {
        AdminUser existing = requireUser(id);
        if (current != null && current.getUserId() == id) {
            throw new BizException(ErrorCode.ADMIN_BUILTIN_PROTECTED, "不能删除当前登录账号");
        }
        if (Integer.valueOf(1).equals(existing.getIsBuiltin())) {
            throw new BizException(ErrorCode.ADMIN_BUILTIN_PROTECTED, "内置账号不可删除");
        }
        adminUserMapper.deleteById(id);
    }

    @Override
    @Transactional
    public void batchDelete(BatchIdsRequest request, LoginUser current) {
        List<Long> ids = distinctIds(request.ids());
        if (current != null && ids.contains(current.getUserId())) {
            throw new BizException(ErrorCode.ADMIN_BUILTIN_PROTECTED, "不能删除当前登录账号");
        }
        List<AdminUser> users = adminUserMapper.selectList(Wrappers.<AdminUser>lambdaQuery()
                .in(AdminUser::getId, ids));
        if (users.size() != ids.size()) {
            throw new BizException(ErrorCode.NOT_FOUND, "部分用户不存在或已被删除");
        }
        if (users.stream().anyMatch(user -> Integer.valueOf(1).equals(user.getIsBuiltin()))) {
            throw new BizException(ErrorCode.ADMIN_BUILTIN_PROTECTED, "内置账号不可删除");
        }
        for (Long id : ids) {
            adminUserMapper.deleteById(id);
        }
    }

    @Override
    @Transactional
    public ResetPasswordResponse resetPassword(long id) {
        requireUser(id);
        if (!StringUtils.hasText(defaultPassword)) {
            throw new BizException(ErrorCode.INTERNAL_ERROR, "未配置默认密码");
        }
        adminUserMapper.update(null, Wrappers.<AdminUser>lambdaUpdate()
                .eq(AdminUser::getId, id)
                .set(AdminUser::getPasswordHash, passwordEncoder.encode(defaultPassword))
                .set(AdminUser::getUpdatedAt, ShanghaiTime.nowUtc()));
        return new ResetPasswordResponse(defaultPassword);
    }

    @Override
    public UserDetailResponse detail(long id) {
        AdminUser user = requireUser(id);
        Role role = roleMapper.selectById(user.getRoleId());
        String avatarUrl = systemSettingService.getDefaultAvatarUrl();
        return new UserDetailResponse(
                user.getId(),
                user.getUsername(),
                avatarUrl,
                user.getMobile(),
                user.getEmail(),
                user.getRoleId(),
                role == null ? null : role.getName(),
                role == null ? null : role.getCode(),
                user.getStatus(),
                user.getIsBuiltin(),
                user.getCreatedAt(),
                user.getLastLoginAt(),
                operationLogService.recentByUser(id, 10)
        );
    }

    @Override
    public List<RoleOption> roleOptions() {
        return roleMapper.selectList(Wrappers.<Role>lambdaQuery()
                        .ne(Role::getCode, SecurityConstants.ROLE_SUPER_ADMIN)
                        .orderByAsc(Role::getId))
                .stream()
                .map(role -> new RoleOption(role.getId(), role.getName(), role.getCode()))
                .toList();
    }

    private AdminUser requireUser(long id) {
        AdminUser user = adminUserMapper.selectById(id);
        if (user == null) {
            throw new BizException(ErrorCode.NOT_FOUND);
        }
        return user;
    }

    private Role requireAssignableRole(Long roleId) {
        Role role = roleMapper.selectById(roleId);
        if (role == null) {
            throw new BizException(ErrorCode.PARAM_INVALID, "角色不存在");
        }
        if (SecurityConstants.ROLE_SUPER_ADMIN.equals(role.getCode())) {
            throw new BizException(ErrorCode.ADMIN_BUILTIN_PROTECTED, "不能使用超级管理员角色");
        }
        return role;
    }

    private void ensureUsernameAvailable(String username, Long excludeId) {
        var wrapper = Wrappers.<AdminUser>lambdaQuery().eq(AdminUser::getUsername, username);
        if (excludeId != null) {
            wrapper.ne(AdminUser::getId, excludeId);
        }
        if (adminUserMapper.selectCount(wrapper) > 0) {
            throw new BizException(ErrorCode.ADMIN_NAME_EXISTS, "用户名已存在");
        }
    }

    private void ensureMobileAvailable(String mobile, Long excludeId) {
        var wrapper = Wrappers.<AdminUser>lambdaQuery().eq(AdminUser::getMobile, mobile);
        if (excludeId != null) {
            wrapper.ne(AdminUser::getId, excludeId);
        }
        if (adminUserMapper.selectCount(wrapper) > 0) {
            throw new BizException(ErrorCode.ADMIN_MOBILE_EXISTS, "手机号已存在");
        }
    }

    private Map<Long, Role> loadRoleMap() {
        Map<Long, Role> roles = new HashMap<>();
        for (Role role : roleMapper.selectList(null)) {
            roles.put(role.getId(), role);
        }
        return roles;
    }

    private static UserListItem toListItem(AdminUser user, Role role, String avatarUrl) {
        return new UserListItem(
                user.getId(),
                user.getUsername(),
                user.getMobile(),
                user.getEmail(),
                user.getRoleId(),
                role == null ? null : role.getName(),
                role == null ? null : role.getCode(),
                user.getStatus(),
                user.getIsBuiltin(),
                avatarUrl,
                user.getLastLoginAt(),
                user.getCreatedAt()
        );
    }

    private static BizException mapDuplicateKey(DataIntegrityViolationException ex) {
        String message = ex.getMostSpecificCause() == null ? "" : ex.getMostSpecificCause().getMessage();
        if (message != null && message.contains("uk_admin_user_mobile")) {
            return new BizException(ErrorCode.ADMIN_MOBILE_EXISTS, "手机号已存在");
        }
        return new BizException(ErrorCode.ADMIN_NAME_EXISTS, "用户名已存在");
    }

    private static List<Long> distinctIds(List<Long> ids) {
        return List.copyOf(new LinkedHashSet<>(ids));
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
