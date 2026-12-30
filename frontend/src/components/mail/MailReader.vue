<script setup lang="ts">
import { computed, ref } from 'vue'
import { ChevronDown, Code2, Download, Mail, PenLine, ShieldBan, ShieldCheck, UserPlus } from 'lucide-vue-next'
import type { Email } from '../../jmap/types'
import { useAuthStore } from '../../stores/auth'
import { useComposerStore } from '../../stores/composer'
import { useToast } from '../../composables/useToast'
import { saveContact } from '../../jmap/contacts'
import { compileSieveRules, listSieveScripts, saveSieveScript } from '../../jmap/sieve'
import { buildFallbackEml, parseAuthResults } from '../../utils/authResults'
import { avatarColor, formatAddress, formatBytes, formatFullTime, initialOf } from '../../utils/format'
import { describeError } from '../../utils/i18n'
import MailToolbar from './MailToolbar.vue'
import MailBody from './MailBody.vue'
import AttachmentList from './AttachmentList.vue'
import AppSkeleton from '../ui/AppSkeleton.vue'
import AppEmpty from '../ui/AppEmpty.vue'
import AppDialog from '../ui/AppDialog.vue'
import AppButton from '../ui/AppButton.vue'
import AppBadge from '../ui/AppBadge.vue'

/**
 * 桌面端右侧阅读区。
 * 响应式下这里不渲染：正文由列表里的卡片就地展开承担（见 MailListItem + useMailExpand），
 * 这样「小卡片 → 大卡片」才是同一个 DOM 节点的连续变形，而不是两套界面叠在一起。
 */
const props = withDefaults(
  defineProps<{ email: Email | null; loading?: boolean }>(),
  { loading: false },
)

const emit = defineEmits<{
  star: [starred: boolean]
  unread: []
  archive: []
  remove: []
}>()

const auth = useAuthStore()
const composer = useComposerStore()
const toast = useToast()

const showDetails = ref(false)
const headersDialog = ref(false)

const sender = computed(() => props.email?.from?.[0] ?? null)
const senderEmail = computed(() => sender.value?.email ?? '')
const starred = computed(() => Boolean(props.email?.keywords?.$flagged))
const isDraft = computed(() => Boolean(props.email?.keywords?.$draft))
const subject = computed(() => props.email?.subject?.trim() || '(无主题)')
const authResults = computed(() => parseAuthResults(props.email))

const authBadgeTone = computed(() => {
  const r = authResults.value
  if (!r) return 'neutral' as const
  if (r.dmarc === 'fail' || r.spf === 'fail' || r.dkim === 'fail') return 'danger' as const
  if (r.spf === 'pass' || r.dkim === 'pass' || r.dmarc === 'pass') return 'success' as const
  return 'warn' as const
})

function exportEml(): void {
  const email = props.email
  if (!email) return
  const content = buildFallbackEml(email)
  const blob = new Blob([content], { type: 'message/rfc822;charset=utf-8' })
  const url = URL.createObjectURL(blob)
  const a = document.createElement('a')
  a.href = url
  a.download = `${(email.subject || email.id).replace(/[\\/:*?"<>|]/g, '_')}.eml`
  a.click()
  URL.revokeObjectURL(url)
  toast.success('已导出 .eml')
}

async function addSenderToContacts(): Promise<void> {
  if (!auth.accountId || !senderEmail.value) return
  try {
    await saveContact(auth.accountId, {
      fullName: sender.value?.name?.trim() || senderEmail.value.split('@')[0],
      emails: [senderEmail.value],
    })
    toast.success('已保存到通讯录', senderEmail.value)
  } catch (err) {
    toast.error('保存失败', describeError(err))
  }
}

async function blockSenderWithSieve(): Promise<void> {
  if (!auth.accountId || !senderEmail.value) return
  try {
    const scripts = await listSieveScripts(auth.accountId)
    const active = scripts.find((s) => s.isActive)
    const script = compileSieveRules([
      {
        id: `block-${Date.now()}`,
        name: `屏蔽 ${senderEmail.value}`,
        enabled: true,
        field: 'from',
        op: 'contains',
        value: senderEmail.value,
        action: 'junk',
      },
    ])
    await saveSieveScript(auth.accountId, active?.name || 'default', script, {
      id: active?.id,
      activate: true,
    })
    toast.success('已添加 Sieve 屏蔽规则', senderEmail.value)
  } catch (err) {
    toast.error('添加规则失败', describeError(err))
  }
}

const recipients = computed(() => {
  const email = props.email
  if (!email) return [] as { label: string; value: string }[]
  const rows: { label: string; value: string }[] = []
  if (email.to?.length) rows.push({ label: '收件人', value: email.to.map(formatAddress).join('、') })
  if (email.cc?.length) rows.push({ label: '抄送', value: email.cc.map(formatAddress).join('、') })
  if (email.bcc?.length) rows.push({ label: '密送', value: email.bcc.map(formatAddress).join('、') })
  return rows
})
</script>

<template>
  <section class="flex h-full min-w-0 flex-1 flex-col bg-surface">
    <!-- 加载态 -->
    <div v-if="loading" class="flex-1 p-6">
      <div class="flex items-center gap-3">
        <div class="shimmer h-10 w-10 rounded-full" />
        <div class="flex-1">
          <AppSkeleton :rows="2" height="11px" />
        </div>
      </div>
      <div class="mt-8">
        <AppSkeleton :rows="6" height="12px" />
      </div>
    </div>

    <!-- 未选中 -->
    <AppEmpty
      v-else-if="!email"
      title="选择一封邮件开始阅读"
      description="用 j / k 上下切换邮件，按 c 撰写新邮件，按 / 搜索。"
      class="flex-1"
    >
      <template #icon>
        <Mail class="h-6 w-6" />
      </template>
    </AppEmpty>

    <template v-else>
      <MailToolbar
        :starred="starred"
        @star="emit('star', !starred)"
        @unread="emit('unread')"
        @archive="emit('archive')"
        @remove="emit('remove')"
        @reply="composer.openReply(email, false)"
        @forward="composer.openForward(email)"
      />

      <div class="min-h-0 flex-1 overflow-y-auto scroll-slim pb-4">
        <!-- 主题与发件人 -->
        <header class="px-4 pb-3 pt-4 sm:px-6">
          <h1 class="text-[19px] font-semibold leading-snug tracking-tight text-ink">
            {{ subject }}
          </h1>

          <div class="mt-3 flex items-start gap-3">
            <span
              class="flex h-9 w-9 shrink-0 items-center justify-center rounded-full text-[13px] font-semibold text-white/95"
              :class="avatarColor(senderEmail)"
            >
              {{ initialOf(sender?.name || senderEmail) }}
            </span>

            <div class="min-w-0 flex-1">
              <div class="flex flex-wrap items-center gap-x-2 gap-y-1">
                <span class="text-[13.5px] font-medium text-ink">
                  {{ sender?.name?.trim() || senderEmail || '未知发件人' }}
                </span>
                <span class="truncate text-[12px] text-ink-3">&lt;{{ senderEmail }}&gt;</span>
                <AppBadge v-if="authResults" :tone="authBadgeTone">
                  <ShieldCheck class="mr-1 h-3 w-3" />
                  SPF:{{ authResults.spf }} · DKIM:{{ authResults.dkim }} · DMARC:{{ authResults.dmarc }}
                </AppBadge>
              </div>
              <div class="mt-1 flex flex-wrap items-center gap-2">
                <AppButton
                  v-if="isDraft"
                  size="sm"
                  variant="primary"
                  @click="composer.openDraft(email)"
                >
                  <template #icon><PenLine class="h-3.5 w-3.5" /></template>
                  继续编辑草稿
                </AppButton>
                <button
                  type="button"
                  class="inline-flex cursor-pointer items-center gap-1 rounded-md px-1.5 py-0.5 text-[11px] text-ink-3 transition-colors hover:bg-surface-2 hover:text-ink"
                  @click="headersDialog = true"
                >
                  <Code2 class="h-3 w-3" /> 邮件头
                </button>
                <button
                  type="button"
                  class="inline-flex cursor-pointer items-center gap-1 rounded-md px-1.5 py-0.5 text-[11px] text-ink-3 transition-colors hover:bg-surface-2 hover:text-ink"
                  @click="exportEml"
                >
                  <Download class="h-3 w-3" /> 导出 .eml
                </button>
                <button
                  v-if="senderEmail"
                  type="button"
                  class="inline-flex cursor-pointer items-center gap-1 rounded-md px-1.5 py-0.5 text-[11px] text-ink-3 transition-colors hover:bg-surface-2 hover:text-brand"
                  @click="addSenderToContacts"
                >
                  <UserPlus class="h-3 w-3" /> 存联系人
                </button>
                <button
                  v-if="senderEmail && !isDraft"
                  type="button"
                  class="inline-flex cursor-pointer items-center gap-1 rounded-md px-1.5 py-0.5 text-[11px] text-ink-3 transition-colors hover:bg-danger/8 hover:text-danger"
                  @click="blockSenderWithSieve"
                >
                  <ShieldBan class="h-3 w-3" /> 屏蔽发件人
                </button>
              </div>
              <button
                type="button"
                class="mt-0.5 flex cursor-pointer items-center gap-1 text-[11.5px] text-ink-3 transition-colors hover:text-ink"
                @click="showDetails = !showDetails"
              >
                发送给 {{ recipients[0]?.value ?? '我' }}
                <ChevronDown
                  class="h-3 w-3 transition-transform duration-150"
                  :class="showDetails ? 'rotate-180' : ''"
                />
              </button>

              <div v-if="showDetails" class="mt-2 space-y-1 rounded-lg bg-surface-2 px-2.5 py-2">
                <p v-for="row in recipients" :key="row.label" class="text-[11.5px] leading-relaxed text-ink-3">
                  <span class="mr-1.5 text-ink-4">{{ row.label }}</span>{{ row.value }}
                </p>
                <p class="text-[11.5px] leading-relaxed text-ink-3">
                  <span class="mr-1.5 text-ink-4">时间</span>{{ formatFullTime(email.receivedAt ?? email.sentAt) }}
                </p>
                <p class="text-[11.5px] leading-relaxed text-ink-3">
                  <span class="mr-1.5 text-ink-4">大小</span>{{ formatBytes(email.size) }}
                  <span v-if="email.attachments?.length" class="ml-2">附件 {{ email.attachments.length }} 个</span>
                </p>
              </div>
            </div>

            <time class="hidden shrink-0 text-[11.5px] tabular-nums text-ink-4 sm:block">
              {{ formatFullTime(email.receivedAt ?? email.sentAt) }}
            </time>
          </div>
        </header>

        <div class="px-4 pb-2 sm:px-6">
          <MailBody :email="email" />
        </div>

        <AttachmentList v-if="email.attachments?.length" :attachments="email.attachments" />
      </div>

      <AppDialog
        v-model:open="headersDialog"
        title="原始邮件头"
        description="包含发信路径、Message-ID 与 SPF/DKIM/DMARC 验证摘要。"
        width="620px"
      >
        <div class="max-h-[55vh] overflow-auto rounded-lg border border-line bg-surface-2 p-3 text-[11.5px] leading-relaxed text-ink-2 scroll-slim">
          <p v-for="(h, i) in email.headers ?? []" :key="i" class="selectable mb-1 break-all">
            <span class="font-semibold text-ink">{{ h.name }}:</span> {{ h.value }}
          </p>
          <p v-if="!email.headers?.length" class="text-ink-4">
            {{ authResults?.raw || '当前邮件未返回原始邮件头详情。' }}
          </p>
        </div>
        <template #footer>
          <AppButton variant="ghost" @click="headersDialog = false">关闭</AppButton>
        </template>
      </AppDialog>
    </template>
  </section>
</template>
