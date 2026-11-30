package com.yunshu.zhixue.modules.system.dto;

public record SiteSettingsResponse(
        String siteName,
        String siteDescription,
        String logoUrl,
        String defaultAvatar
) {
}
