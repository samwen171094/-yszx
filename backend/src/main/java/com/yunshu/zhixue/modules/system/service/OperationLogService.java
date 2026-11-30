package com.yunshu.zhixue.modules.system.service;

import com.yunshu.zhixue.common.response.PageResult;
import com.yunshu.zhixue.modules.system.dto.LogQuery;
import com.yunshu.zhixue.modules.system.dto.OperationLogBrief;
import com.yunshu.zhixue.modules.system.dto.OperationLogItem;
import com.yunshu.zhixue.security.LoginUser;

import java.util.List;

public interface OperationLogService {

    /** 异步落库（AOP 切面与登录/登出使用），失败仅记日志不影响主流程。 */
    void recordAsync(long userId, String username, String action,
                     String targetType, String targetName, String ip);

    /** 同步落库（清空日志时写入留痕行，保证与清理同事务）。 */
    void recordNow(long userId, String username, String action,
                   String targetType, String targetName, String ip);

    PageResult<OperationLogItem> list(LogQuery query);

    OperationLogItem detail(long id);

    List<OperationLogItem> exportList(LogQuery query);

    void clear(LoginUser current, String ip);

    List<OperationLogBrief> recentByUser(long userId, int limit);
}
