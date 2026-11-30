package com.yunshu.zhixue.modules.system.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.yunshu.zhixue.modules.system.entity.AdminUser;
import com.yunshu.zhixue.modules.system.mapper.AdminUserMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.util.regex.Pattern;

/**
 * 内置管理员密码初始化。
 *
 * <p>schema.sql 中的占位哈希不可用于登录；首次启动时按 {@code APP_DEFAULT_PASSWORD}
 * （配置项 {@code yszx.admin.default-password}）生成 BCrypt 哈希写回，明文不入库。
 * 仅当库中哈希不是合法 BCrypt 时执行，不会覆盖后续修改过的密码。</p>
 */
@Component
public class BuiltinAdminInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(BuiltinAdminInitializer.class);
    private static final Pattern BCRYPT_PATTERN = Pattern.compile("^\\$2[aby]\\$\\d{2}\\$.{53}$");

    private final AdminUserMapper adminUserMapper;
    private final PasswordEncoder passwordEncoder;
    private final String defaultPassword;

    public BuiltinAdminInitializer(AdminUserMapper adminUserMapper,
                                   PasswordEncoder passwordEncoder,
                                   @Value("${app.default-password:}") String defaultPassword) {
        this.adminUserMapper = adminUserMapper;
        this.passwordEncoder = passwordEncoder;
        this.defaultPassword = defaultPassword;
    }

    @Override
    public void run(ApplicationArguments args) {
        try {
            AdminUser builtin = adminUserMapper.selectOne(Wrappers.<AdminUser>lambdaQuery()
                    .eq(AdminUser::getIsBuiltin, 1)
                    .last("LIMIT 1"));
            if (builtin == null) {
                log.warn("未找到内置管理员（admin_user.is_builtin = 1），跳过密码初始化");
                return;
            }
            if (isValidBcrypt(builtin.getPasswordHash())) {
                return;
            }
            if (defaultPassword == null || defaultPassword.isBlank()) {
                log.warn("内置管理员密码尚未初始化，且未配置 app.default-password / APP_DEFAULT_PASSWORD");
                return;
            }

            AdminUser update = new AdminUser();
            update.setId(builtin.getId());
            update.setPasswordHash(passwordEncoder.encode(defaultPassword));
            adminUserMapper.updateById(update);
            log.info("已为内置管理员 {} 初始化登录密码", builtin.getUsername());
        } catch (RuntimeException ex) {
            log.warn("内置管理员密码初始化失败，请确认数据库可用：{}", ex.getMessage());
        }
    }

    private static boolean isValidBcrypt(String hash) {
        return hash != null && BCRYPT_PATTERN.matcher(hash).matches();
    }
}
