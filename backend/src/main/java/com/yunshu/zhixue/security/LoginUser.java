package com.yunshu.zhixue.security;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Set;

/**
 * 当前登录用户上下文。
 *
 * <p>管理端每次请求由 {@link LoginUserLoader} 从数据库装载账号状态、角色编码与权限码集合
 * （04 §2.8 X9），因此禁用与权限变更可立即生效。</p>
 */
public class LoginUser implements UserDetails {

    private final long userId;
    private final String account;
    private final TokenAudience audience;
    private final Long roleId;
    private final String roleName;
    private final String roleCode;
    private final Set<String> permissions;
    private final boolean enabled;
    private final List<GrantedAuthority> authorities;

    public LoginUser(long userId,
                     String account,
                     TokenAudience audience,
                     Long roleId,
                     String roleName,
                     String roleCode,
                     Set<String> permissions,
                     boolean enabled) {
        this.userId = userId;
        this.account = account;
        this.audience = audience;
        this.roleId = roleId;
        this.roleName = roleName;
        this.roleCode = roleCode;
        this.permissions = permissions == null ? Set.of() : Set.copyOf(permissions);
        this.enabled = enabled;

        List<GrantedAuthority> granted = new ArrayList<>();
        if (roleCode != null && !roleCode.isBlank()) {
            granted.add(new SimpleGrantedAuthority("ROLE_" + roleCode));
        }
        this.permissions.forEach(code -> granted.add(new SimpleGrantedAuthority(code)));
        this.authorities = List.copyOf(granted);
    }

    /** 未接入账号模块时的最小上下文：仅含身份，无角色/权限。 */
    public static LoginUser basic(TokenAudience audience, long userId, String account) {
        return new LoginUser(userId, account, audience, null, null, null, Set.of(), true);
    }

    public long getUserId() {
        return userId;
    }

    public String getAccount() {
        return account;
    }

    public TokenAudience getAudience() {
        return audience;
    }

    public Long getRoleId() {
        return roleId;
    }

    public String getRoleName() {
        return roleName;
    }

    public String getRoleCode() {
        return roleCode;
    }

    public Set<String> getPermissions() {
        return permissions;
    }

    public boolean isSuperAdmin() {
        return com.yunshu.zhixue.common.constant.SecurityConstants.ROLE_SUPER_ADMIN.equals(roleCode);
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return authorities;
    }

    @Override
    public String getPassword() {
        return "";
    }

    @Override
    public String getUsername() {
        return account;
    }

    @Override
    public boolean isAccountNonExpired() {
        return true;
    }

    @Override
    public boolean isAccountNonLocked() {
        return true;
    }

    @Override
    public boolean isCredentialsNonExpired() {
        return true;
    }

    @Override
    public boolean isEnabled() {
        return enabled;
    }
}
