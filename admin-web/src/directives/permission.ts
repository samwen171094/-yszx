import type { Directive, DirectiveBinding } from 'vue'
import { usePermissionStore } from '@/store/permission'

/**
 * v-permission 按钮级权限控制：
 *   <el-button v-permission="'question:edit'">编辑</el-button>
 *   <el-button v-permission="['question:edit', 'question:audit']">操作</el-button>
 * 无权限时移除元素；后端 @RequirePermission 仍是最终校验。
 */
export const permissionDirective: Directive<HTMLElement, string | string[]> = {
  mounted(el: HTMLElement, binding: DirectiveBinding<string | string[]>) {
    const permissionStore = usePermissionStore()
    const codes = Array.isArray(binding.value) ? binding.value : [binding.value]
    if (!permissionStore.hasAnyPermission(codes)) {
      el.parentNode?.removeChild(el)
    }
  }
}
