export interface AdminMenuItem {
  path: string
  title: string
  icon: string
  /** 菜单可见所需权限码（任一即可）；不配置表示登录即可见。 */
  permission?: string
  /** 仅超级管理员可见。 */
  superAdminOnly?: boolean
}

export interface AdminMenuGroup {
  title: string
  items: AdminMenuItem[]
}

/**
 * 后台侧边栏菜单（与 prototype/admin 及 02 整体架构 §4.5 对齐）。
 * 后续接入 RBAC 时，由权限码过滤菜单项。
 */
export const adminMenu: AdminMenuGroup[] = [
  {
    title: '概览',
    items: [{ path: '/dashboard', title: '数据看板', icon: 'DataLine', permission: 'dashboard:view' }]
  },
  {
    title: '内容管理',
    items: [
      { path: '/content/subjects', title: '学科管理', icon: 'School', permission: 'subject:view' },
      { path: '/content/courses', title: 'B站课程库', icon: 'VideoPlay', permission: 'course:view' },
      { path: '/content/questions', title: '题库管理', icon: 'Document', permission: 'question:view' },
      {
        path: '/content/interview-bank',
        title: '面试题库管理',
        icon: 'Collection',
        permission: 'interviewbank:view'
      },
      { path: '/content/routes', title: '学习路线', icon: 'Guide', permission: 'route:view' }
    ]
  },
  {
    title: '学员管理',
    items: [{ path: '/students', title: '学员管理', icon: 'User', permission: 'student:view' }]
  },
  {
    title: '系统管理',
    items: [
      { path: '/system/users', title: '用户管理', icon: 'UserFilled', permission: 'user:view' },
      { path: '/system/roles', title: '角色管理', icon: 'Lock', superAdminOnly: true },
      { path: '/system/logs', title: '操作日志', icon: 'Tickets', permission: 'system:log_view' },
      { path: '/system/settings', title: '系统设置', icon: 'Setting', permission: 'system:setting' }
    ]
  }
]
