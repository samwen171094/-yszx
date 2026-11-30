package com.yunshu.zhixue.modules.system.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SiteSettingsUpdateRequest(
        @NotBlank(message = "请输入平台名称")
        @Size(max = 50, message = "平台名称长度不能超过 50 位")
        String siteName,

        @Size(max = 255, message = "平台描述长度不能超过 255 位")
        String siteDescription,

        @Size(max = 500, message = "Logo 地址过长")
        String logoUrl,

        @Size(max = 500, message = "默认头像地址过长")
        String defaultAvatar
) {
}
