package com.yunshu.zhixue.modules.system.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.yunshu.zhixue.common.util.ShanghaiTime;
import com.yunshu.zhixue.modules.system.dto.SiteSettingsResponse;
import com.yunshu.zhixue.modules.system.dto.SiteSettingsUpdateRequest;
import com.yunshu.zhixue.modules.system.entity.SystemSetting;
import com.yunshu.zhixue.modules.system.mapper.SystemSettingMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class SystemSettingServiceImpl implements SystemSettingService {

    private static final String KEY_SITE_NAME = "site_name";
    private static final String KEY_SITE_DESCRIPTION = "site_description";
    private static final String KEY_LOGO_URL = "logo_url";
    private static final String KEY_DEFAULT_AVATAR = "default_avatar";

    private static final String DEFAULT_SITE_NAME = "云枢智学";

    private static final Map<String, String> REMARKS = Map.of(
            KEY_SITE_NAME, "平台名称（浏览器标题与 Logo 旁）",
            KEY_SITE_DESCRIPTION, "平台描述",
            KEY_LOGO_URL, "平台 Logo URL",
            KEY_DEFAULT_AVATAR, "默认头像 URL"
    );

    private final SystemSettingMapper systemSettingMapper;

    public SystemSettingServiceImpl(SystemSettingMapper systemSettingMapper) {
        this.systemSettingMapper = systemSettingMapper;
    }

    @Override
    public SiteSettingsResponse getSettings() {
        Map<String, String> values = loadValues();
        return new SiteSettingsResponse(
                fallbackSiteName(values.get(KEY_SITE_NAME)),
                blankToNull(values.get(KEY_SITE_DESCRIPTION)),
                blankToNull(values.get(KEY_LOGO_URL)),
                blankToNull(values.get(KEY_DEFAULT_AVATAR))
        );
    }

    @Override
    @Transactional
    public SiteSettingsResponse updateSettings(SiteSettingsUpdateRequest request) {
        upsert(KEY_SITE_NAME, blankToNull(request.siteName()));
        upsert(KEY_SITE_DESCRIPTION, blankToNull(request.siteDescription()));
        upsert(KEY_LOGO_URL, blankToNull(request.logoUrl()));
        upsert(KEY_DEFAULT_AVATAR, blankToNull(request.defaultAvatar()));
        return getSettings();
    }

    @Override
    @Transactional
    public SiteSettingsResponse resetSettings() {
        upsert(KEY_SITE_NAME, DEFAULT_SITE_NAME);
        upsert(KEY_SITE_DESCRIPTION, null);
        upsert(KEY_LOGO_URL, null);
        upsert(KEY_DEFAULT_AVATAR, null);
        return getSettings();
    }

    @Override
    public String getDefaultAvatarUrl() {
        return blankToNull(loadValues().get(KEY_DEFAULT_AVATAR));
    }

    private Map<String, String> loadValues() {
        List<SystemSetting> settings = systemSettingMapper.selectList(null);
        Map<String, String> values = new HashMap<>();
        for (SystemSetting setting : settings) {
            values.put(setting.getConfigKey(), setting.getConfigValue());
        }
        return values;
    }

    private void upsert(String key, String value) {
        SystemSetting existing = systemSettingMapper.selectOne(Wrappers.<SystemSetting>lambdaQuery()
                .eq(SystemSetting::getConfigKey, key)
                .last("LIMIT 1"));
        if (existing == null) {
            SystemSetting setting = new SystemSetting();
            setting.setConfigKey(key);
            setting.setConfigValue(value);
            setting.setRemark(REMARKS.get(key));
            systemSettingMapper.insert(setting);
            return;
        }
        // 显式 set 以便把空白值写为 NULL（清空语义）；updateById 会跳过 null 字段
        systemSettingMapper.update(null, Wrappers.<SystemSetting>lambdaUpdate()
                .eq(SystemSetting::getId, existing.getId())
                .set(SystemSetting::getConfigValue, value)
                .set(SystemSetting::getUpdatedAt, ShanghaiTime.nowUtc()));
    }

    private static String fallbackSiteName(String value) {
        String normalized = blankToNull(value);
        return normalized == null ? DEFAULT_SITE_NAME : normalized;
    }

    private static String blankToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
