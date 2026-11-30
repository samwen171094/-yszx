package com.yunshu.zhixue.modules.system.service;

import com.yunshu.zhixue.modules.system.dto.SiteSettingsResponse;
import com.yunshu.zhixue.modules.system.dto.SiteSettingsUpdateRequest;

public interface SystemSettingService {

    SiteSettingsResponse getSettings();

    SiteSettingsResponse updateSettings(SiteSettingsUpdateRequest request);

    SiteSettingsResponse resetSettings();

    /** 用户未设置头像时使用的默认头像 URL，可为 null。 */
    String getDefaultAvatarUrl();
}
