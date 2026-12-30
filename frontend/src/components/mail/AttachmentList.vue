<script setup lang="ts">
import { ref } from 'vue'
import { Download, FileText, FolderUp, Image as ImageIcon, Loader2 } from 'lucide-vue-next'
import type { Attachment } from '../../jmap/types'
import { jmap } from '../../jmap/client'
import { createFileFromBlob } from '../../jmap/filenode'
import { useAuthStore } from '../../stores/auth'
import { formatBytes } from '../../utils/format'
import { describeError } from '../../utils/i18n'
import { useToast } from '../../composables/useToast'

/** flush：塞进自己的「附件岛」时用，去掉外侧描边与留白 */
withDefaults(defineProps<{ attachments: Attachment[]; flush?: boolean }>(), { flush: false })

const auth = useAuthStore()
const toast = useToast()
const downloading = ref<string | null>(null)
const savingToDrive = ref<string | null>(null)

async function saveToDrive(item: Attachment): Promise<void> {
  if (!auth.accountId) return
  savingToDrive.value = item.blobId
  const name = item.name?.trim() || `附件-${item.partId}`
  try {
    await createFileFromBlob(auth.accountId, {
      name,
      blobId: item.blobId,
      mediaType: item.type,
      size: item.size,
    })
    toast.success('已转存到网盘', name)
  } catch (err) {
    toast.error('转存失败', describeError(err))
  } finally {
    savingToDrive.value = null
  }
}

function iconOf(type: string): unknown {
  return type?.startsWith('image/') ? ImageIcon : FileText
}

async function download(item: Attachment): Promise<void> {
  downloading.value = item.blobId
  const name = item.name?.trim() || `附件-${item.partId}`

  try {
    const blob = await jmap.downloadBlob(item.blobId, name, item.type)
    const objectUrl = URL.createObjectURL(blob)
    const link = document.createElement('a')
    link.href = objectUrl
    link.download = name
    document.body.appendChild(link)
    link.click()
    link.remove()
    setTimeout(() => URL.revokeObjectURL(objectUrl), 2000)
  } catch (err) {
    console.error('[attachment] 下载失败', err)
    toast.error('附件下载失败', name)
  } finally {
    downloading.value = null
  }
}
</script>

<template>
  <div
    v-if="attachments.length"
    class="flex flex-wrap gap-1.5"
    :class="flush ? '' : 'border-b border-line px-4 py-2.5 sm:px-6'"
  >
    <div
      v-for="item in attachments"
      :key="item.partId"
      class="group flex items-center gap-1 rounded-lg border border-line bg-surface pl-2.5 pr-1 py-1 text-left transition-colors hover:border-brand/40 hover:bg-brand-ghost/40"
    >
      <button
        type="button"
        class="flex cursor-pointer items-center gap-2 py-0.5 text-left"
        v-tooltip="`下载 ${item.name ?? ''}`"
        @click="download(item)"
      >
        <component :is="iconOf(item.type)" class="h-3.5 w-3.5 shrink-0 text-ink-3" />
        <span class="max-w-[160px] truncate text-[12px] text-ink-2">{{ item.name?.trim() || '未命名附件' }}</span>
        <span class="shrink-0 text-[11px] tabular-nums text-ink-4">{{ formatBytes(item.size) }}</span>
        <Loader2 v-if="downloading === item.blobId" class="h-3.5 w-3.5 animate-spin text-brand" />
        <Download v-else class="h-3.5 w-3.5 text-ink-4 transition-colors group-hover:text-brand" />
      </button>
      <button
        type="button"
        class="cursor-pointer rounded p-1 text-ink-4 transition-colors hover:bg-surface-2 hover:text-brand"
        v-tooltip="'转存到网盘'"
        aria-label="转存到网盘"
        @click="saveToDrive(item)"
      >
        <Loader2 v-if="savingToDrive === item.blobId" class="h-3.5 w-3.5 animate-spin text-brand" />
        <FolderUp v-else class="h-3.5 w-3.5" />
      </button>
    </div>
  </div>
</template>
