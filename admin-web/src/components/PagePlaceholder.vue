<script setup lang="ts">
import PageContainer from './PageContainer.vue'

const props = defineProps<{
  title: string
  description?: string
  module?: string
}>()
</script>

<template>
  <PageContainer :title="props.title" :description="props.description">
    <el-empty
      :description="`${props.title}页面将在「${props.module ?? '后续'}」开发阶段实现`"
      :image-size="120"
    />
  </PageContainer>
</template>
