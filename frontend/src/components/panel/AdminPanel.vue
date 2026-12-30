<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import {
  Activity,
  Check,
  Copy,
  Globe,
  HardDrive,
  Loader2,
  Plus,
  RefreshCw,
  ShieldCheck,
  Users,
} from 'lucide-vue-next'
import IslandPanel from './IslandPanel.vue'
import AppButton from '../ui/AppButton.vue'
import AppDialog from '../ui/AppDialog.vue'
import AppDrawer from '../ui/AppDrawer.vue'
import AppInput from '../ui/AppInput.vue'
import AppBadge from '../ui/AppBadge.vue'
import DomainTable from '../admin/DomainTable.vue'
import AccountTable from '../admin/AccountTable.vue'
import AccountDialog from '../admin/AccountDialog.vue'
import { useAdminStore } from '../../stores/admin'
import { useIslandPanel } from '../../composables/useIslandPanel'
import { useConfirm } from '../../composables/useConfirm'
import { useToast } from '../../composables/useToast'
import { getSystemSettings, listCertificates, listTracers, updateTracerLevel } from '../../jmap/admin'
import { formatBytes } from '../../utils/format'
import { describeError, formatNumber } from '../../utils/i18n'
import type {
  AccountRecord,
  CertificateRecord,
  DomainRecord,
  SystemSettingsRecord,
  TracerRecord,
} from '../../jmap/types'
import type { AdminSection } from '../../utils/panel'

const admin = useAdminStore()
const { adminSection: section, setAdminSection, hide: closePanel } = useIslandPanel()
const { confirm } = useConfirm()
const toast = useToast()

const sections = [
  { key: 'domains', label: '域名', icon: Globe },
  { key: 'accounts', label: '邮箱账号', icon: Users },
  { key: 'system', label: '系统与证书', icon: Activity },
] as const

const certificates = ref<CertificateRecord[]>([])
const tracers = ref<TracerRecord[]>([])
const systemInfo = ref<SystemSettingsRecord | null>(null)

async function loadSystemInfo(): Promise<void> {
  const [certs, trs, sys] = await Promise.all([
    listCertificates().catch(() => []),
    listTracers().catch(() => []),
    getSystemSettings().catch(() => null),
  ])
  certificates.value = certs
  tracers.value = trs
  systemInfo.value = sys
}

async function changeLogLevel(tracer: TracerRecord, level: NonNullable<TracerRecord['level']>): Promise<void> {
  try {
    await updateTracerLevel(tracer.id, level)
    tracer.level = level
    toast.success('日志级别已更新', level)
  } catch (err) {
    toast.error('更新失败', describeError(err))
  }
}

const domainDialog = ref(false)
const newDomain = ref('')
const domainError = ref('')
const zoneDomain = ref<DomainRecord | null>(null)
const copied = ref(false)

const accountDialog = ref(false)
const editingAccount = ref<AccountRecord | null>(null)

const enabledDomains = computed(() => admin.domains.filter((item) => item.enable))

onMounted(async () => {
  await Promise.all([admin.load(), loadSystemInfo()])
})

async function switchSection(next: AdminSection): Promise<void> {
  // 换分区时收起上一次的 DNS 抽屉，避免内容与分区对不上
  if (zoneDomain.value) zoneDomain.value = null
  await setAdminSection(next)
}

async function submitDomain(): Promise<void> {
  domainError.value = ''
  const name = newDomain.value.trim().toLowerCase()
  if (!/^[a-z0-9.-]+\.[a-z]{2,}$/.test(name)) {
    domainError.value = '请输入合法域名，例如 example.com'
    return
  }
  const ok = await admin.addDomain(name)
  if (!ok) {
    domainError.value = admin.error || '创建失败'
    return
  }
  newDomain.value = ''
  domainDialog.value = false
  toast.success('域名已添加', '下一步：把 DNS 记录配到域名服务商')
}

async function toggleDomain(domain: DomainRecord): Promise<void> {
  await admin.toggleDomain(domain)
  toast.success(domain.enable ? '域名已停用' : '域名已启用')
}

function openZone(domain: DomainRecord): void {
  zoneDomain.value = domain
  copied.value = false
}

async function copyZone(): Promise<void> {
  const text = zoneDomain.value?.dnsZoneFile ?? ''
  if (!text) return
  try {
    await navigator.clipboard.writeText(text)
    copied.value = true
    setTimeout(() => (copied.value = false), 1800)
  } catch (err) {
    toast.error('复制失败，请手动选择文本')
    console.error('[admin] 复制失败', err)
  }
}

function openCreate(): void {
  if (section.value === 'domains') {
    newDomain.value = ''
    domainError.value = ''
    domainDialog.value = true
    return
  }
  if (enabledDomains.value.length === 0) {
    toast.warn('请先添加域名', '没有可用域名时无法创建邮箱账号')
    return
  }
  editingAccount.value = null
  accountDialog.value = true
}

function openEdit(account: AccountRecord): void {
  editingAccount.value = account
  accountDialog.value = true
}

async function removeAccount(account: AccountRecord): Promise<void> {
  const label = account.emailAddress ?? account.name
  const ok = await confirm({
    title: `删除账号 ${label}？`,
    description: '该账号的邮件会一并清理，且无法撤销。建议先确认没有需要的邮件。',
    confirmLabel: '永久删除',
    tone: 'danger',
  })
  if (!ok) return

  try {
    await admin.removeAccount(account.id)
    toast.success('账号已删除', label)
  } catch (err) {
    toast.error('删除失败', describeError(err, '账号没能删除，请稍后重试'))
  }
}

async function refresh(): Promise<void> {
  await admin.load()
  toast.success('已刷新')
}
</script>

<template>
  <IslandPanel title="管理后台" description="域名与邮箱账号，改动即时生效" @close="closePanel()">
    <!--
      内容左对齐（不再居中留白），与标题行同一左边缘。
      响应式下左右留白收窄到 8px、卡片各自成「岛」，与邮件列表是同一套视觉。
    -->
    <div class="w-full max-w-[1040px] px-2 pb-4 pt-2 sm:px-6 lg:pb-6">
      <!--
        分区切换放在内容区顶部（原来是一条独立的二级侧栏）：
        面板宽度有限，横向的分段控件在窄屏也照样能用，不必再靠换路由切分区。
      -->
      <header class="flex flex-wrap items-center justify-between gap-3">
        <div
          class="flex items-center gap-1 rounded-[12px] border border-line bg-surface-2 p-1 max-lg:border-transparent max-lg:bg-surface max-lg:shadow-[0_1px_2px_rgb(15_21_32/0.05)]"
        >
          <button
            v-for="item in sections"
            :key="item.key"
            type="button"
            class="flex cursor-pointer items-center gap-1.5 rounded-[9px] px-3 py-1.5 text-[12.5px] transition-colors"
            :class="
              section === item.key
                ? 'bg-surface font-medium text-ink shadow-[0_1px_2px_rgb(15_21_32/0.06)]'
                : 'text-ink-3 hover:text-ink'
            "
            @click="switchSection(item.key)"
          >
            <component
              :is="item.icon"
              class="h-3.5 w-3.5"
              :class="section === item.key ? 'text-brand' : 'text-ink-3'"
              :stroke-width="2.1"
            />
            {{ item.label }}
          </button>
        </div>

        <div class="flex items-center gap-2">
          <AppButton size="sm" variant="ghost" :loading="admin.loading" @click="refresh">
            <template #icon>
              <RefreshCw class="h-3.5 w-3.5" />
            </template>
            刷新
          </AppButton>
          <AppButton size="sm" variant="primary" @click="openCreate">
            <template #icon>
              <Plus class="h-3.5 w-3.5" />
            </template>
            {{ section === 'domains' ? '添加域名' : '新建账号' }}
          </AppButton>
        </div>
      </header>

      <p class="mt-3 text-[12.5px] leading-relaxed text-ink-3">
        {{
          section === 'domains'
            ? '每个域名对应一组 DNS 记录，添加后把记录配到域名服务商即可收信。'
            : '账号是真实邮箱地址，创建后可用 Webmail 或任意 IMAP/SMTP 客户端登录。'
        }}
      </p>

      <!-- 统计 -->
      <div class="mt-4 grid gap-3 sm:grid-cols-3">
        <div
          class="rounded-[14px] bg-surface p-3.5 shadow-[0_1px_2px_rgb(15_21_32/0.05)] lg:border lg:border-line lg:bg-surface-2/40 lg:shadow-none"
        >
          <p class="flex items-center gap-1.5 text-[11.5px] text-ink-4">
            <Globe class="h-3 w-3" /> 域名
          </p>
          <p class="mt-1 text-[19px] font-semibold tabular-nums text-ink">
            {{ formatNumber(admin.domains.length) }}
            <span class="ml-1 text-[11.5px] font-normal text-ink-3">
              / 启用 {{ formatNumber(enabledDomains.length) }}
            </span>
          </p>
        </div>
        <div
          class="rounded-[14px] bg-surface p-3.5 shadow-[0_1px_2px_rgb(15_21_32/0.05)] lg:border lg:border-line lg:bg-surface-2/40 lg:shadow-none"
        >
          <p class="flex items-center gap-1.5 text-[11.5px] text-ink-4">
            <Users class="h-3 w-3" /> 邮箱账号
          </p>
          <p class="mt-1 text-[19px] font-semibold tabular-nums text-ink">{{ formatNumber(admin.accountCount) }}</p>
        </div>
        <div
          class="rounded-[14px] bg-surface p-3.5 shadow-[0_1px_2px_rgb(15_21_32/0.05)] lg:border lg:border-line lg:bg-surface-2/40 lg:shadow-none"
        >
          <p class="flex items-center gap-1.5 text-[11.5px] text-ink-4">
            <HardDrive class="h-3 w-3" /> 已用磁盘
          </p>
          <p class="mt-1 text-[19px] font-semibold tabular-nums text-ink">
            {{ formatBytes(admin.totalDiskUsed) }}
          </p>
        </div>
      </div>

      <div
        v-if="admin.loading"
        class="mt-4 flex items-center justify-center gap-2 rounded-[14px] bg-surface py-14 text-[13px] text-ink-3 shadow-[0_1px_2px_rgb(15_21_32/0.05)] lg:border lg:border-line lg:bg-surface-2/40 lg:shadow-none"
      >
        <Loader2 class="h-4 w-4 animate-spin" /> 正在加载…
      </div>

      <div v-else class="mt-4">
        <DomainTable
          v-if="section === 'domains'"
          :domains="admin.domains"
          :accounts="admin.accounts"
          @toggle="toggleDomain"
          @zone="openZone"
        />
        <AccountTable
          v-else-if="section === 'accounts'"
          :accounts="admin.accounts"
          :domains="admin.domains"
          @edit="openEdit"
          @remove="removeAccount"
        />
        <div v-else class="space-y-4">
          <div class="rounded-[14px] border border-line bg-surface p-4">
            <h3 class="flex items-center gap-2 text-[13.5px] font-semibold text-ink">
              <ShieldCheck class="h-4 w-4 text-teal" /> TLS 证书状态
            </h3>
            <div v-if="certificates.length" class="mt-3 space-y-2">
              <div
                v-for="cert in certificates"
                :key="cert.id"
                class="flex flex-wrap items-center justify-between gap-2 rounded-lg border border-line bg-surface-2/50 px-3 py-2 text-[12.5px]"
              >
                <div>
                  <p class="font-medium text-ink">{{ cert.subject || cert.id }}</p>
                  <p class="text-[11.5px] text-ink-3">签发方：{{ cert.issuer || '未知' }}</p>
                </div>
                <div class="flex items-center gap-2">
                  <AppBadge v-if="cert.autoRenew" tone="success">自动续期</AppBadge>
                  <span v-if="cert.notAfter" class="text-[11.5px] text-ink-3">
                    到期：{{ new Date(cert.notAfter).toLocaleDateString('zh-CN') }}
                  </span>
                </div>
              </div>
            </div>
            <p v-else class="mt-2 text-[12px] text-ink-4">暂无证书数据</p>
          </div>

          <div class="rounded-[14px] border border-line bg-surface p-4">
            <h3 class="text-[13.5px] font-semibold text-ink">日志输出（Tracer）</h3>
            <div v-if="tracers.length" class="mt-3 space-y-2">
              <div
                v-for="tr in tracers"
                :key="tr.id"
                class="flex flex-wrap items-center justify-between gap-2 rounded-lg border border-line bg-surface-2/50 px-3 py-2 text-[12.5px]"
              >
                <span class="font-medium text-ink">{{ tr['@type'] }}</span>
                <select
                  :value="tr.level ?? 'info'"
                  class="rounded-md border border-line bg-surface px-2 py-1 text-[12px] text-ink"
                  @change="changeLogLevel(tr, ($event.target as HTMLSelectElement).value as NonNullable<TracerRecord['level']>)"
                >
                  <option value="error">error</option>
                  <option value="warn">warn</option>
                  <option value="info">info</option>
                  <option value="debug">debug</option>
                  <option value="trace">trace</option>
                </select>
              </div>
            </div>
          </div>

          <div v-if="systemInfo" class="rounded-[14px] border border-line bg-surface p-4 text-[12.5px] text-ink-2">
            <h3 class="mb-2 text-[13.5px] font-semibold text-ink">服务信息</h3>
            <p>版本：{{ systemInfo.version || 'Stalwart' }} · 主机名：{{ systemInfo.hostname || '-' }}</p>
            <p class="mt-1">
              单封邮件上限：{{ systemInfo.maxMessageSize ? formatBytes(systemInfo.maxMessageSize) : '-' }} ·
              反垃圾引擎：{{ systemInfo.spamFilterEnabled ? '已启用' : '已关闭（省内存）' }} ·
              全文索引：{{ systemInfo.fullTextSearchEnabled ? '已启用' : '已关闭' }}
            </p>
          </div>
        </div>
      </div>

      <p
        v-if="admin.error && !admin.loading"
        class="mt-3 rounded-lg border border-danger/25 bg-danger/8 px-3 py-2 text-[12.5px] text-danger"
      >
        {{ admin.error }}
      </p>
    </div>

    <!-- 新建域名 -->
    <AppDialog
      v-model:open="domainDialog"
      title="添加域名"
      description="添加后系统会生成 DKIM 密钥与完整的 DNS 记录清单。"
      width="420px"
    >
      <AppInput
        v-model="newDomain"
        label="域名"
        placeholder="example.com"
        :error="domainError"
        hint="不要带 mail. 前缀，那是服务器主机名"
        @enter="submitDomain"
      />
      <template #footer>
        <AppButton variant="ghost" @click="domainDialog = false">取消</AppButton>
        <AppButton variant="primary" :loading="admin.saving" @click="submitDomain">添加</AppButton>
      </template>
    </AppDialog>

    <!-- DNS 记录 -->
    <AppDrawer
      :open="Boolean(zoneDomain)"
      :title="zoneDomain ? `${zoneDomain.name} 的 DNS 记录` : 'DNS 记录'"
      description="把下面的记录逐条加到域名服务商，注意把 localhost 换成你的邮件服务器主机名。"
      width="560px"
      @update:open="(value) => !value && (zoneDomain = null)"
    >
      <div class="relative">
        <pre class="max-h-[60vh] overflow-auto rounded-lg border border-line bg-surface-2 p-3 text-[11.5px] leading-relaxed text-ink-2 scroll-slim">{{ zoneDomain?.dnsZoneFile || '（服务端暂未生成 zone 文件）' }}</pre>
        <button
          type="button"
          class="absolute right-2 top-2 flex cursor-pointer items-center gap-1 rounded-md border border-line bg-surface px-2 py-1 text-[11px] text-ink-2 shadow-soft transition-colors hover:text-ink"
          @click="copyZone"
        >
          <component :is="copied ? Check : Copy" class="h-3 w-3" :class="copied ? 'text-teal' : ''" />
          {{ copied ? '已复制' : '复制' }}
        </button>
      </div>
    </AppDrawer>

    <AccountDialog
      v-model:open="accountDialog"
      :mode="editingAccount ? 'edit' : 'create'"
      :account="editingAccount"
      :domains="enabledDomains"
      @saved="admin.load()"
    />
  </IslandPanel>
</template>
