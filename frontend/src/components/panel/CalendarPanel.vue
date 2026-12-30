<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { Calendar as CalendarIcon, Check, Clock, HelpCircle, Loader2, MapPin, Plus, Trash2, Upload, X } from 'lucide-vue-next'
import IslandPanel from './IslandPanel.vue'
import AppButton from '../ui/AppButton.vue'
import AppDialog from '../ui/AppDialog.vue'
import AppInput from '../ui/AppInput.vue'
import AppBadge from '../ui/AppBadge.vue'
import { useAuthStore } from '../../stores/auth'
import { useIslandPanel } from '../../composables/useIslandPanel'
import { useToast } from '../../composables/useToast'
import {
  createCalendarEvent,
  deleteCalendarEvent,
  listCalendarEvents,
  parseIcsPreview,
  updateEventRsvp,
} from '../../jmap/calendars'
import { describeError } from '../../utils/i18n'
import type { CalendarEventRecord, ParticipantStatus } from '../../jmap/types'

const auth = useAuthStore()
const { hide: closePanel } = useIslandPanel()
const toast = useToast()

const loading = ref(false)
const events = ref<CalendarEventRecord[]>([])
const dialogOpen = ref(false)
const icsDialogOpen = ref(false)
const icsRaw = ref('')
const title = ref('')
const location = ref('')
const start = ref('')
const description = ref('')
const saving = ref(false)

async function load(): Promise<void> {
  if (!auth.accountId) return
  loading.value = true
  try {
    events.value = await listCalendarEvents(auth.accountId)
  } catch (err) {
    toast.error('加载日历失败', describeError(err))
  } finally {
    loading.value = false
  }
}

onMounted(load)

async function submitEvent(): Promise<void> {
  if (!auth.accountId || !title.value.trim() || !start.value) {
    toast.warn('请填写标题和开始时间')
    return
  }
  saving.value = true
  try {
    await createCalendarEvent(auth.accountId, {
      calendarIds: { 'cal-1': true },
      title: title.value.trim(),
      location: location.value.trim() || null,
      description: description.value.trim() || null,
      start: new Date(start.value).toISOString(),
      myStatus: 'accepted',
    })
    dialogOpen.value = false
    title.value = ''
    location.value = ''
    description.value = ''
    await load()
    toast.success('日程已创建')
  } catch (err) {
    toast.error('创建失败', describeError(err))
  } finally {
    saving.value = false
  }
}

async function importIcs(): Promise<void> {
  if (!auth.accountId) return
  const parsed = parseIcsPreview(icsRaw.value)
  if (!parsed) {
    toast.warn('未能识别有效的 VEVENT 内容')
    return
  }
  await createCalendarEvent(auth.accountId, {
    ...parsed,
    calendarIds: { 'cal-1': true },
  })
  icsDialogOpen.value = false
  icsRaw.value = ''
  await load()
  toast.success('已从 .ics 导入日程', parsed.title)
}

async function rsvp(ev: CalendarEventRecord, status: ParticipantStatus): Promise<void> {
  if (!auth.accountId) return
  await updateEventRsvp(auth.accountId, ev.id, status)
  ev.myStatus = status
  toast.success('已更新参会状态')
}

async function remove(ev: CalendarEventRecord): Promise<void> {
  if (!auth.accountId) return
  await deleteCalendarEvent(auth.accountId, ev.id)
  events.value = events.value.filter((item) => item.id !== ev.id)
  toast.success('已删除日程')
}

const statusLabel: Record<ParticipantStatus, string> = {
  accepted: '已接受',
  tentative: '暂定',
  declined: '已拒绝',
  'needs-action': '待回复',
}
</script>

<template>
  <IslandPanel
    title="日历与会议邀请"
    description="基于 JMAP Calendars（JSCalendar），支持导入 .ics 邀请并回复 RSVP"
    @close="closePanel()"
  >
    <div class="w-full max-w-[920px] px-2 pb-6 pt-2 sm:px-6">
      <div class="mb-4 flex flex-wrap items-center justify-end gap-2">
        <AppButton size="sm" variant="ghost" @click="icsDialogOpen = true">
          <template #icon><Upload class="h-3.5 w-3.5" /></template>
          导入 .ics
        </AppButton>
        <AppButton size="sm" variant="primary" @click="dialogOpen = true">
          <template #icon><Plus class="h-3.5 w-3.5" /></template>
          新建日程
        </AppButton>
      </div>

      <div v-if="loading" class="flex items-center justify-center gap-2 py-12 text-[13px] text-ink-3">
        <Loader2 class="h-4 w-4 animate-spin" /> 正在加载日程…
      </div>

      <div v-else class="space-y-3">
        <div
          v-for="ev in events"
          :key="ev.id"
          class="rounded-[14px] border border-line bg-surface p-4"
        >
          <div class="flex flex-wrap items-start justify-between gap-2">
            <div>
              <div class="flex items-center gap-2">
                <h3 class="text-[14px] font-semibold text-ink">{{ ev.title }}</h3>
                <AppBadge v-if="ev.myStatus" :tone="ev.myStatus === 'accepted' ? 'success' : ev.myStatus === 'declined' ? 'danger' : 'warn'">
                  {{ statusLabel[ev.myStatus] }}
                </AppBadge>
              </div>
              <div class="mt-1.5 flex flex-wrap items-center gap-3 text-[12px] text-ink-3">
                <span class="flex items-center gap-1"><Clock class="h-3.5 w-3.5" /> {{ new Date(ev.start).toLocaleString('zh-CN') }}</span>
                <span v-if="ev.location" class="flex items-center gap-1"><MapPin class="h-3.5 w-3.5" /> {{ ev.location }}</span>
              </div>
              <p v-if="ev.description" class="mt-2 text-[12.5px] leading-relaxed text-ink-2">{{ ev.description }}</p>
            </div>
            <button
              type="button"
              class="cursor-pointer rounded p-1.5 text-ink-4 hover:bg-danger/10 hover:text-danger"
              aria-label="删除日程"
              @click="remove(ev)"
            >
              <Trash2 class="h-3.5 w-3.5" />
            </button>
          </div>
          <div class="mt-3 flex flex-wrap items-center gap-2 border-t border-line pt-2.5">
            <AppButton size="sm" variant="ghost" @click="rsvp(ev, 'accepted')">
              <template #icon><Check class="h-3.5 w-3.5 text-teal" /></template>接受
            </AppButton>
            <AppButton size="sm" variant="ghost" @click="rsvp(ev, 'tentative')">
              <template #icon><HelpCircle class="h-3.5 w-3.5 text-amber" /></template>暂定
            </AppButton>
            <AppButton size="sm" variant="ghost" @click="rsvp(ev, 'declined')">
              <template #icon><X class="h-3.5 w-3.5 text-danger" /></template>拒绝
            </AppButton>
          </div>
        </div>
      </div>

      <p v-if="!loading && !events.length" class="py-10 text-center text-[12.5px] text-ink-4">
        <CalendarIcon class="mx-auto mb-2 h-6 w-6 opacity-40" />
        暂无日程
      </p>
    </div>

    <AppDialog v-model:open="dialogOpen" title="新建日程" width="420px">
      <div class="space-y-3">
        <AppInput v-model="title" label="标题" placeholder="团队周会" />
        <div>
          <label class="mb-1 block text-[12px] text-ink-3">开始时间</label>
          <input v-model="start" type="datetime-local" class="h-10 w-full rounded-lg border border-line bg-surface-2 px-3 text-[13px] text-ink" />
        </div>
        <AppInput v-model="location" label="地点（可选）" />
        <AppInput v-model="description" label="备注（可选）" />
      </div>
      <template #footer>
        <AppButton variant="ghost" @click="dialogOpen = false">取消</AppButton>
        <AppButton variant="primary" :loading="saving" @click="submitEvent">创建</AppButton>
      </template>
    </AppDialog>

    <AppDialog v-model:open="icsDialogOpen" title="导入 .ics 邀请" width="480px">
      <textarea
        v-model="icsRaw"
        rows="8"
        placeholder="粘贴 BEGIN:VCALENDAR ... END:VCALENDAR 内容"
        class="w-full rounded-lg border border-line bg-surface-2 p-3 font-mono text-[11.5px] text-ink outline-none focus:border-brand"
      />
      <template #footer>
        <AppButton variant="ghost" @click="icsDialogOpen = false">取消</AppButton>
        <AppButton variant="primary" @click="importIcs">解析并导入</AppButton>
      </template>
    </AppDialog>
  </IslandPanel>
</template>
