<script setup lang="ts">
import { computed } from 'vue'
import { useRoute } from 'vue-router'

const route = useRoute()
const title = computed(() => String(route.meta.title ?? '功能模块'))
const moduleName = computed(() => String(route.meta.module ?? '该模块'))
</script>

<template>
  <div class="placeholder-page">
    <el-card shadow="never" class="placeholder-card">
      <el-empty :description="`${title}将在「${moduleName}」开发阶段实现`">
        <el-button type="primary" round @click="$router.push('/')">返回首页</el-button>
      </el-empty>
    </el-card>
  </div>
</template>

<style scoped lang="scss">
.placeholder-page {
  max-width: 980px;
  margin: 0 auto;
  padding: 48px 24px;
}

.placeholder-card {
  border-radius: var(--radius-lg);
  padding: 48px 0;
}
</style>
