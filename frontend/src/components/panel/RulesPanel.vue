<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import {
  Ban,
  Code2,
  Filter,
  Loader2,
  Palmtree,
  Plus,
  Save,
  ShieldCheck,
  Tag,
  Trash2,
} from 'lucide-vue-next'
import IslandPanel from './IslandPanel.vue'
import AppButton from '../ui/AppButton.vue'
import AppInput from '../ui/AppInput.vue'
import AppSwitch from '../ui/AppSwitch.vue'
import AppBadge from '../ui/AppBadge.vue'
import { useAuthStore } from '../../stores/auth'
import { useIslandPanel } from '../../composables/useIslandPanel'
import { useToast } from '../../composables/useToast'
import { compileSieveRules, listSieveScripts, saveSieveScript } from '../../jmap/sieve'
import { getVacationResponse, setVacationResponse } from '../../jmap/vacation'
import { describeError } from '../../utils/i18n'
import type {
  SieveActionType,
  SieveConditionField,
  SieveConditionOp,
  SieveRule,
  SubaddressEntry,
} from '../../jmap/types'

const RULES_KEY = 'postal.sieveRules.v1'
const SUBADDR_KEY = 'postal.subaddresses.v1'

const auth = useAuthStore()
const { hide: closePanel } = useIslandPanel()
const toast = useToast()

const tab = ref<'rules' | 'vacation' | 'subaddress'>('rules')
const loading = ref(false)
const saving = ref(false)
const activeScriptId = ref<string | undefined>(undefined)
const expertMode = ref(false)
const rawScript = ref('')

const rules = ref<SieveRule[]>(loadRules())
const newRuleName = ref('')
const newRuleField = ref<SieveConditionField>('from')
const newRuleOp = ref<SieveConditionOp>('contains')
const newRuleValue = ref('')
const newRuleAction = ref<SieveActionType>('fileinto')
const newRuleTarget = ref('Archive')

const vacEnabled = ref(false)
const vacSubject = ref('休假自动回复')
const vacBody = ref('')
const vacFrom = ref('')
const vacTo = ref('')

const subaddresses = ref<SubaddressEntry[]>(loadSubaddresses())
const newTag = ref('')
const newTagNote = ref('')

const baseLocal = computed(() => auth.user.split('@')[0] || 'me')
const baseDomain = computed(() => auth.user.split('@')[1] || 'example.com')

function loadRules(): SieveRule[] {
  try {
    const raw = localStorage.getItem(RULES_KEY)
    if (raw) return JSON.parse(raw) as SieveRule[]
  } catch { /* ignore */ }
  return [
    {
      id: 'r-1',
      name: '自动归档推广邮件',
      enabled: true,
      field: 'subject',
      op: 'contains',
      value: '云服务器',
      action: 'junk',
    },
  ]
}

function persistRules(): void {
  try {
    localStorage.setItem(RULES_KEY, JSON.stringify(rules.value))
  } catch { /* ignore */ }
}

function loadSubaddresses(): SubaddressEntry[] {
  try {
    const raw = localStorage.getItem(SUBADDR_KEY)
    if (raw) return JSON.parse(raw) as SubaddressEntry[]
  } catch { /* ignore */ }
  return []
}

function persistSubaddresses(): void {
  try {
    localStorage.setItem(SUBADDR_KEY, JSON.stringify(subaddresses.value))
  } catch { /* ignore */ }
}

const compiledScript = computed(() => compileSieveRules(rules.value))

onMounted(async () => {
  if (!auth.accountId) return
  loading.value = true
  try {
    const [scripts, vacation] = await Promise.all([
      listSieveScripts(auth.accountId).catch(() => []),
      getVacationResponse(auth.accountId).catch(() => null),
    ])
    const active = scripts.find((s) => s.isActive) ?? scripts[0]
    if (active) activeScriptId.value = active.id
    rawScript.value = compiledScript.value
    if (vacation) {
      vacEnabled.value = vacation.isEnabled
      vacSubject.value = vacation.subject ?? ''
      vacBody.value = vacation.textBody ?? ''
      vacFrom.value = vacation.fromDate ? vacation.fromDate.slice(0, 16) : ''
      vacTo.value = vacation.toDate ? vacation.toDate.slice(0, 16) : ''
    }
  } finally {
    loading.value = false
  }
})

function addRule(): void {
  if (!newRuleValue.value.trim()) {
    toast.warn('请填写匹配关键词')
    return
  }
  rules.value.push({
    id: `r-${Date.now()}`,
    name: newRuleName.value.trim() || `${newRuleField.value} ${newRuleValue.value}`,
    enabled: true,
    field: newRuleField.value,
    op: newRuleOp.value,
    value: newRuleValue.value.trim(),
    action: newRuleAction.value,
    target: newRuleTarget.value.trim(),
  })
  persistRules()
  rawScript.value = compiledScript.value
  newRuleName.value = ''
  newRuleValue.value = ''
}

function removeRule(id: string): void {
  rules.value = rules.value.filter((r) => r.id !== id)
  persistRules()
  rawScript.value = compiledScript.value
}

async function deploySieve(): Promise<void> {
  if (!auth.accountId) return
  saving.value = true
  try {
    const source = expertMode.value ? rawScript.value : compiledScript.value
    const id = await saveSieveScript(auth.accountId, 'default', source, {
      id: activeScriptId.value,
      activate: true,
    })
    activeScriptId.value = id
    persistRules()
    toast.success('Sieve 规则已部署并激活')
  } catch (err) {
    toast.error('部署失败', describeError(err))
  } finally {
    saving.value = false
  }
}

async function saveVacation(): Promise<void> {
  if (!auth.accountId) return
  saving.value = true
  try {
    await setVacationResponse(auth.accountId, {
      isEnabled: vacEnabled.value,
      subject: vacSubject.value.trim() || null,
      textBody: vacBody.value || null,
      fromDate: vacFrom.value ? new Date(vacFrom.value).toISOString() : null,
      toDate: vacTo.value ? new Date(vacTo.value).toISOString() : null,
    })
    toast.success(vacEnabled.value ? '假期自动回复已开启' : '假期自动回复已保存')
  } catch (err) {
    toast.error('保存失败', describeError(err))
  } finally {
    saving.value = false
  }
}

function addSubaddress(): void {
  const clean = newTag.value.trim().toLowerCase().replace(/[^a-z0-9._-]/g, '')
  if (!clean) {
    toast.warn('请输入有效标签（字母、数字、-、_）')
    return
  }
  const address = `${baseLocal.value}+${clean}@${baseDomain.value}`
  if (subaddresses.value.some((s) => s.address === address)) {
    toast.warn('该子地址已存在')
    return
  }
  subaddresses.value.unshift({
    id: `sub-${Date.now()}`,
    tag: clean,
    address,
    note: newTagNote.value.trim(),
    blocked: false,
    createdAt: new Date().toISOString(),
  })
  persistSubaddresses()
  newTag.value = ''
  newTagNote.value = ''
  toast.success('已生成子地址', address)
}

async function toggleBlockSubaddress(entry: SubaddressEntry): Promise<void> {
  entry.blocked = !entry.blocked
  persistSubaddresses()
  if (entry.blocked) {
    rules.value.push({
      id: `blk-${entry.id}`,
      name: `屏蔽子地址 +${entry.tag}`,
      enabled: true,
      field: 'to',
      op: 'contains',
      value: entry.address,
      action: 'discard',
    })
  } else {
    rules.value = rules.value.filter((r) => r.id !== `blk-${entry.id}`)
  }
  persistRules()
  rawScript.value = compiledScript.value
  toast.info(entry.blocked ? '已加入屏蔽规则，点击「部署规则」生效' : '已取消屏蔽')
}

async function copyAddress(addr: string): Promise<void> {
  try {
    await navigator.clipboard.writeText(addr)
    toast.success('已复制', addr)
  } catch {
    toast.error('复制失败')
  }
}
</script>

<template>
  <IslandPanel
    title="规则与自动化"
    description="Sieve 邮件过滤（零内存替代反垃圾）、假期自动回复与 +tag 子地址管理"
    @close="closePanel()"
  >
    <div class="w-full max-w-[920px] px-2 pb-6 pt-2 sm:px-6">
      <div class="mb-4 flex flex-wrap items-center gap-1 rounded-[12px] border border-line bg-surface-2 p-1 w-fit">
        <button
          v-for="item in [
            { key: 'rules', label: 'Sieve 过滤规则', icon: Filter },
            { key: 'vacation', label: '假期自动回复', icon: Palmtree },
            { key: 'subaddress', label: '子地址 (+tag)', icon: Tag },
          ]"
          :key="item.key"
          type="button"
          class="flex cursor-pointer items-center gap-1.5 rounded-[9px] px-3 py-1.5 text-[12.5px] transition-colors"
          :class="tab === item.key ? 'bg-surface font-medium text-ink shadow-soft' : 'text-ink-3 hover:text-ink'"
          @click="tab = item.key as typeof tab"
        >
          <component :is="item.icon" class="h-3.5 w-3.5" :class="tab === item.key ? 'text-brand' : ''" />
          {{ item.label }}
        </button>
      </div>

      <div v-if="loading" class="flex items-center justify-center gap-2 py-12 text-[13px] text-ink-3">
        <Loader2 class="h-4 w-4 animate-spin" /> 正在读取邮局配置…
      </div>

      <!-- Sieve 规则 -->
      <div v-else-if="tab === 'rules'" class="space-y-4">
        <div class="rounded-[14px] border border-line bg-surface-2/40 p-4">
          <div class="flex flex-wrap items-center justify-between gap-2">
            <div>
              <h3 class="text-[13.5px] font-semibold text-ink">过滤规则</h3>
              <p class="text-[12px] text-ink-3">直接由 Stalwart 内置 Sieve 引擎执行，无需运行高内存反垃圾服务。</p>
            </div>
            <div class="flex items-center gap-2">
              <AppButton size="sm" variant="ghost" @click="expertMode = !expertMode">
                <template #icon><Code2 class="h-3.5 w-3.5" /></template>
                {{ expertMode ? '可视化模式' : '源码模式' }}
              </AppButton>
              <AppButton size="sm" variant="primary" :loading="saving" @click="deploySieve">
                <template #icon><Save class="h-3.5 w-3.5" /></template>
                部署并激活
              </AppButton>
            </div>
          </div>

          <div v-if="expertMode" class="mt-3">
            <textarea
              v-model="rawScript"
              rows="12"
              class="w-full rounded-lg border border-line bg-surface p-3 font-mono text-[12px] leading-relaxed text-ink outline-none focus:border-brand"
            />
          </div>

          <div v-else class="mt-3 space-y-2.5">
            <div
              v-for="rule in rules"
              :key="rule.id"
              class="flex flex-wrap items-center gap-2 rounded-lg border border-line bg-surface px-3 py-2 text-[12.5px]"
            >
              <AppSwitch v-model="rule.enabled" @update:model-value="persistRules" />
              <span class="font-medium text-ink">{{ rule.name }}</span>
              <AppBadge tone="neutral">{{ rule.field }} {{ rule.op }} "{{ rule.value }}"</AppBadge>
              <AppBadge tone="brand">
                {{ rule.action }}{{ rule.target ? `: ${rule.target}` : '' }}
              </AppBadge>
              <button
                type="button"
                class="ml-auto cursor-pointer rounded p-1 text-ink-4 hover:text-danger"
                aria-label="删除规则"
                @click="removeRule(rule.id)"
              >
                <Trash2 class="h-3.5 w-3.5" />
              </button>
            </div>

            <div class="grid gap-2 rounded-lg border border-dashed border-line-strong p-3 sm:grid-cols-6">
              <AppInput v-model="newRuleName" placeholder="规则名（可选）" />
              <select v-model="newRuleField" class="h-9 rounded-lg border border-line bg-surface px-2 text-[12.5px] text-ink">
                <option value="from">发件人</option>
                <option value="to">收件人</option>
                <option value="subject">主题</option>
                <option value="body">正文</option>
              </select>
              <select v-model="newRuleOp" class="h-9 rounded-lg border border-line bg-surface px-2 text-[12.5px] text-ink">
                <option value="contains">包含</option>
                <option value="is">等于</option>
                <option value="matches">通配</option>
              </select>
              <AppInput v-model="newRuleValue" placeholder="关键词或邮箱" />
              <select v-model="newRuleAction" class="h-9 rounded-lg border border-line bg-surface px-2 text-[12.5px] text-ink">
                <option value="fileinto">归档到文件夹</option>
                <option value="junk">移入垃圾箱</option>
                <option value="markRead">标为已读</option>
                <option value="flag">加星标</option>
                <option value="discard">直接丢弃</option>
              </select>
              <div class="flex gap-1.5">
                <AppInput v-if="newRuleAction === 'fileinto'" v-model="newRuleTarget" placeholder="目标文件夹" />
                <AppButton size="sm" variant="primary" @click="addRule">
                  <template #icon><Plus class="h-3.5 w-3.5" /></template>
                  添加
                </AppButton>
              </div>
            </div>
          </div>
        </div>
      </div>

      <!-- 假期自动回复 -->
      <div v-else-if="tab === 'vacation'" class="rounded-[14px] border border-line bg-surface-2/40 p-5 space-y-4">
        <AppSwitch
          v-model="vacEnabled"
          label="启用假期自动回复"
          description="启用后，邮局会对每位发件人自动回复一次（RFC 5230）。"
        />
        <div class="grid gap-3 sm:grid-cols-2">
          <div>
            <label class="mb-1 block text-[12px] text-ink-3">开始时间（可选）</label>
            <input v-model="vacFrom" type="datetime-local" class="h-10 w-full rounded-lg border border-line bg-surface px-3 text-[13px] text-ink" />
          </div>
          <div>
            <label class="mb-1 block text-[12px] text-ink-3">结束时间（可选）</label>
            <input v-model="vacTo" type="datetime-local" class="h-10 w-full rounded-lg border border-line bg-surface px-3 text-[13px] text-ink" />
          </div>
        </div>
        <AppInput v-model="vacSubject" label="回复主题" placeholder="休假自动回复" />
        <div>
          <label class="mb-1 block text-[12px] text-ink-3">回复正文</label>
          <textarea
            v-model="vacBody"
            rows="5"
            class="w-full rounded-lg border border-line bg-surface p-3 text-[13px] text-ink outline-none focus:border-brand"
            placeholder="我现在正在休假，返回后会尽快回复。"
          />
        </div>
        <AppButton variant="primary" :loading="saving" @click="saveVacation">保存自动回复</AppButton>
      </div>

      <!-- 子地址 (+tag) -->
      <div v-else class="space-y-4">
        <div class="rounded-[14px] border border-line bg-surface-2/40 p-4">
          <h3 class="text-[13.5px] font-semibold text-ink">子地址（Subaddressing）生成器</h3>
          <p class="mt-0.5 text-[12px] text-ink-3">
            利用 Stalwart 已启用的 <code>+tag</code> 特性，为不同网站分配专属收信地址；泄露时一键屏蔽。
          </p>
          <div class="mt-3 flex flex-wrap gap-2">
            <AppInput v-model="newTag" placeholder="标签，如 github" @enter="addSubaddress" />
            <AppInput v-model="newTagNote" placeholder="用途备注（可选）" @enter="addSubaddress" />
            <AppButton variant="primary" @click="addSubaddress">
              <template #icon><Plus class="h-3.5 w-3.5" /></template>
              生成
            </AppButton>
          </div>
        </div>

        <div class="space-y-2">
          <div
            v-for="entry in subaddresses"
            :key="entry.id"
            class="flex flex-wrap items-center gap-2 rounded-xl border border-line bg-surface px-3.5 py-2.5 text-[12.5px]"
          >
            <span class="selectable font-mono text-ink" :class="entry.blocked ? 'line-through opacity-50' : ''">
              {{ entry.address }}
            </span>
            <AppBadge v-if="entry.note" tone="neutral">{{ entry.note }}</AppBadge>
            <AppBadge v-if="entry.blocked" tone="danger">已屏蔽</AppBadge>
            <div class="ml-auto flex items-center gap-1.5">
              <AppButton size="sm" variant="ghost" @click="copyAddress(entry.address)">复制</AppButton>
              <AppButton size="sm" :variant="entry.blocked ? 'ghost' : 'danger'" @click="toggleBlockSubaddress(entry)">
                <template #icon>
                  <ShieldCheck v-if="entry.blocked" class="h-3.5 w-3.5" />
                  <Ban v-else class="h-3.5 w-3.5" />
                </template>
                {{ entry.blocked ? '解除屏蔽' : '一键屏蔽' }}
              </AppButton>
            </div>
          </div>
          <p v-if="!subaddresses.length" class="py-8 text-center text-[12.5px] text-ink-4">
            还没有生成过子地址
          </p>
        </div>
      </div>
    </div>
  </IslandPanel>
</template>
