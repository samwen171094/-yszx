package com.yunshu.zhixue.modules.system.service;

import com.yunshu.zhixue.common.response.PageResult;
import com.yunshu.zhixue.modules.system.dto.BatchIdsRequest;
import com.yunshu.zhixue.modules.system.dto.BatchStatusRequest;
import com.yunshu.zhixue.modules.system.dto.ResetPasswordResponse;
import com.yunshu.zhixue.modules.system.dto.RoleOption;
import com.yunshu.zhixue.modules.system.dto.UserCreateRequest;
import com.yunshu.zhixue.modules.system.dto.UserDetailResponse;
import com.yunshu.zhixue.modules.system.dto.UserListItem;
import com.yunshu.zhixue.modules.system.dto.UserUpdateRequest;
import com.yunshu.zhixue.security.LoginUser;

import java.util.List;

public interface AdminUserService {

    PageResult<UserListItem> list(String keyword, Long roleId, Integer status, int page, int pageSize);

    void create(UserCreateRequest request);

    void update(long id, UserUpdateRequest request, LoginUser current);

    void batchStatus(BatchStatusRequest request, LoginUser current);

    void delete(long id, LoginUser current);

    void batchDelete(BatchIdsRequest request, LoginUser current);

    ResetPasswordResponse resetPassword(long id);

    UserDetailResponse detail(long id);

    List<RoleOption> roleOptions();
}
