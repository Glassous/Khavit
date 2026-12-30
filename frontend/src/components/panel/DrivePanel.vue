<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { Download, FileText, Folder, FolderPlus, Loader2, Paperclip, Trash2, Upload } from 'lucide-vue-next'
import IslandPanel from './IslandPanel.vue'
import AppButton from '../ui/AppButton.vue'
import AppDialog from '../ui/AppDialog.vue'
import AppInput from '../ui/AppInput.vue'
import { useAuthStore } from '../../stores/auth'
import { useComposerStore } from '../../stores/composer'
import { useIslandPanel } from '../../composables/useIslandPanel'
import { useToast } from '../../composables/useToast'
import { jmap } from '../../jmap/client'
import { createDirectory, createFileFromBlob, deleteFileNode, listFileNodes } from '../../jmap/filenode'
import { formatBytes } from '../../utils/format'
import { describeError } from '../../utils/i18n'
import type { FileNodeRecord } from '../../jmap/types'

const auth = useAuthStore()
const composer = useComposerStore()
const { hide: closePanel } = useIslandPanel()
const toast = useToast()

const loading = ref(false)
const nodes = ref<FileNodeRecord[]>([])
const currentParentId = ref<string | null>(null)
const dirDialog = ref(false)
const newDirName = ref('')
const uploading = ref(false)
const fileInput = ref<HTMLInputElement | null>(null)

const visibleNodes = computed(() =>
  nodes.value
    .filter((n) => (n.parentId ?? null) === currentParentId.value)
    .sort((a, b) => (a.nodeType === b.nodeType ? a.name.localeCompare(b.name, 'zh-CN') : a.nodeType === 'Directory' ? -1 : 1)),
)

const currentFolderName = computed(() => {
  if (!currentParentId.value) return '根目录'
  return nodes.value.find((n) => n.id === currentParentId.value)?.name ?? '文件夹'
})

async function load(): Promise<void> {
  if (!auth.accountId) return
  loading.value = true
  try {
    nodes.value = await listFileNodes(auth.accountId)
  } catch (err) {
    toast.error('加载网盘失败', describeError(err))
  } finally {
    loading.value = false
  }
}

onMounted(load)

async function submitDir(): Promise<void> {
  if (!auth.accountId || !newDirName.value.trim()) return
  await createDirectory(auth.accountId, newDirName.value.trim(), currentParentId.value)
  dirDialog.value = false
  newDirName.value = ''
  await load()
  toast.success('文件夹已创建')
}

async function onUploadFile(event: Event): Promise<void> {
  const input = event.target as HTMLInputElement
  const files = input.files
  if (!files?.length || !auth.accountId) return
  uploading.value = true
  try {
    for (const file of Array.from(files)) {
      const uploaded = await jmap.upload(file)
      await createFileFromBlob(auth.accountId, {
        name: file.name,
        blobId: uploaded.blobId,
        mediaType: uploaded.type || file.type,
        size: uploaded.size,
        parentId: currentParentId.value,
      })
    }
    await load()
    toast.success('已上传到网盘')
  } catch (err) {
    toast.error('上传失败', describeError(err))
  } finally {
    uploading.value = false
    input.value = ''
  }
}

async function downloadFile(node: FileNodeRecord): Promise<void> {
  if (!node.blobId) return
  const blob = await jmap.downloadBlob(node.blobId, node.name, node.mediaType || 'application/octet-stream')
  const url = URL.createObjectURL(blob)
  const a = document.createElement('a')
  a.href = url
  a.download = node.name
  a.click()
  setTimeout(() => URL.revokeObjectURL(url), 1500)
}

function attachToCompose(node: FileNodeRecord): void {
  composer.openNew()
  composer.addDriveAttachment(node)
  closePanel()
}

async function remove(node: FileNodeRecord): Promise<void> {
  if (!auth.accountId) return
  await deleteFileNode(auth.accountId, node.id)
  await load()
  toast.success('已删除', node.name)
}
</script>

<template>
  <IslandPanel
    title="个人网盘"
    description="基于邮局原生 JMAP FileNode，支持附件转存与写信直挂"
    @close="closePanel()"
  >
    <div class="w-full max-w-[920px] px-2 pb-6 pt-2 sm:px-6">
      <div class="mb-4 flex flex-wrap items-center justify-between gap-2">
        <div class="flex items-center gap-2 text-[12.5px] text-ink-3">
          <button
            v-if="currentParentId"
            type="button"
            class="cursor-pointer rounded px-2 py-1 hover:bg-surface-2 hover:text-ink"
            @click="currentParentId = null"
          >
            ← 返回根目录
          </button>
          <span class="font-medium text-ink">{{ currentFolderName }}</span>
        </div>

        <div class="flex items-center gap-2">
          <input ref="fileInput" type="file" multiple class="hidden" @change="onUploadFile" />
          <AppButton size="sm" variant="ghost" @click="dirDialog = true">
            <template #icon><FolderPlus class="h-3.5 w-3.5" /></template>
            新建文件夹
          </AppButton>
          <AppButton size="sm" variant="primary" :loading="uploading" @click="fileInput?.click()">
            <template #icon><Upload class="h-3.5 w-3.5" /></template>
            上传文件
          </AppButton>
        </div>
      </div>

      <div v-if="loading" class="flex items-center justify-center gap-2 py-12 text-[13px] text-ink-3">
        <Loader2 class="h-4 w-4 animate-spin" /> 正在加载文件…
      </div>

      <div v-else class="space-y-1.5">
        <div
          v-for="node in visibleNodes"
          :key="node.id"
          class="flex items-center gap-3 rounded-xl border border-line bg-surface px-3.5 py-2.5 text-[13px]"
        >
          <Folder v-if="node.nodeType === 'Directory'" class="h-4 w-4 shrink-0 text-amber" />
          <FileText v-else class="h-4 w-4 shrink-0 text-ink-3" />
          <button
            v-if="node.nodeType === 'Directory'"
            type="button"
            class="min-w-0 flex-1 cursor-pointer truncate text-left font-medium text-ink hover:text-brand"
            @click="currentParentId = node.id"
          >
            {{ node.name }}
          </button>
          <span v-else class="min-w-0 flex-1 truncate text-ink">{{ node.name }}</span>
          <span v-if="node.nodeType !== 'Directory'" class="text-[11.5px] tabular-nums text-ink-4">
            {{ formatBytes(node.size) }}
          </span>
          <div class="flex shrink-0 items-center gap-1">
            <button
              v-if="node.nodeType === 'File' && node.blobId"
              type="button"
              class="cursor-pointer rounded p-1.5 text-ink-3 hover:bg-surface-2 hover:text-brand"
              aria-label="作为附件发送"
              v-tooltip="'作为附件发送'"
              @click="attachToCompose(node)"
            >
              <Paperclip class="h-3.5 w-3.5" />
            </button>
            <button
              v-if="node.nodeType === 'File' && node.blobId"
              type="button"
              class="cursor-pointer rounded p-1.5 text-ink-3 hover:bg-surface-2 hover:text-ink"
              aria-label="下载"
              @click="downloadFile(node)"
            >
              <Download class="h-3.5 w-3.5" />
            </button>
            <button
              type="button"
              class="cursor-pointer rounded p-1.5 text-ink-3 hover:bg-danger/10 hover:text-danger"
              aria-label="删除"
              @click="remove(node)"
            >
              <Trash2 class="h-3.5 w-3.5" />
            </button>
          </div>
        </div>
      </div>

      <p v-if="!loading && !visibleNodes.length" class="py-10 text-center text-[12.5px] text-ink-4">
        此目录暂无文件
      </p>
    </div>

    <AppDialog v-model:open="dirDialog" title="新建文件夹" width="380px">
      <AppInput v-model="newDirName" label="文件夹名称" placeholder="例如：发票归档" @enter="submitDir" />
      <template #footer>
        <AppButton variant="ghost" @click="dirDialog = false">取消</AppButton>
        <AppButton variant="primary" @click="submitDir">创建</AppButton>
      </template>
    </AppDialog>
  </IslandPanel>
</template>
