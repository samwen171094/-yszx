/**
 * 业务模块包（02 整体架构 §3、§4.3）。
 *
 * <p>按领域分包：auth / system / student / subject / course / question /
 * interviewbank / route / study / interview / stats / ai。</p>
 *
 * <p>模块内标准结构：</p>
 * <pre>
 * modules/&lt;domain&gt;/
 * ├── controller/admin    管理端接口（/api/admin/v1/**）
 * ├── controller/portal   学员端接口（/api/portal/v1/**）
 * ├── service              业务接口与实现，事务边界在此
 * ├── mapper               MyBatis-Plus Mapper（仅本模块表）
 * ├── entity               数据库实体
 * ├── dto                  入参 DTO 与出参 VO（不直接暴露实体）
 * └── convert              实体与 DTO 转换
 * </pre>
 *
 * <p>硬约束：模块间单向依赖、跨模块只经 Service 接口与 DTO、不得访问对方 Mapper/实体。</p>
 */
package com.yunshu.zhixue.modules;
