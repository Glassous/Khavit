<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { Loader2, Mail, Plus, Search, Trash2, UserRound } from 'lucide-vue-next'
import IslandPanel from './IslandPanel.vue'
import AppButton from '../ui/AppButton.vue'
import AppDialog from '../ui/AppDialog.vue'
import AppInput from '../ui/AppInput.vue'
import { useAuthStore } from '../../stores/auth'
import { useComposerStore } from '../../stores/composer'
import { useIslandPanel } from '../../composables/useIslandPanel'
import { useToast } from '../../composables/useToast'
import { deleteContact, listContacts, saveContact } from '../../jmap/contacts'
import { avatarColor, initialOf } from '../../utils/format'
import { describeError } from '../../utils/i18n'
import type { ContactCardRecord } from '../../jmap/types'

const auth = useAuthStore()
const composer = useComposerStore()
const { hide: closePanel } = useIslandPanel()
const toast = useToast()

const loading = ref(false)
const contacts = ref<ContactCardRecord[]>([])
const query = ref('')
const dialogOpen = ref(false)
const editingId = ref<string | undefined>(undefined)
const formName = ref('')
const formEmail = ref('')
const formPhone = ref('')
const formOrg = ref('')
const formTitle = ref('')
const formNote = ref('')
const saving = ref(false)

const filtered = computed(() => {
  const q = query.value.trim().toLowerCase()
  if (!q) return contacts.value
  return contacts.value.filter(
    (c) =>
      c.fullName.toLowerCase().includes(q) ||
      c.emails.some((e) => e.toLowerCase().includes(q)) ||
      (c.organization ?? '').toLowerCase().includes(q),
  )
})

async function load(): Promise<void> {
  if (!auth.accountId) return
  loading.value = true
  try {
    contacts.value = await listContacts(auth.accountId)
  } catch (err) {
    toast.error('加载通讯录失败', describeError(err))
  } finally {
    loading.value = false
  }
}

onMounted(load)

function openCreate(): void {
  editingId.value = undefined
  formName.value = ''
  formEmail.value = ''
  formPhone.value = ''
  formOrg.value = ''
  formTitle.value = ''
  formNote.value = ''
  dialogOpen.value = true
}

function openEdit(c: ContactCardRecord): void {
  editingId.value = c.id
  formName.value = c.fullName
  formEmail.value = c.emails[0] ?? ''
  formPhone.value = c.phones?.[0] ?? ''
  formOrg.value = c.organization ?? ''
  formTitle.value = c.title ?? ''
  formNote.value = c.note ?? ''
  dialogOpen.value = true
}

async function submit(): Promise<void> {
  if (!auth.accountId || !formName.value.trim() || !formEmail.value.trim()) {
    toast.warn('请填写姓名和邮箱')
    return
  }
  saving.value = true
  try {
    await saveContact(auth.accountId, {
      id: editingId.value,
      fullName: formName.value.trim(),
      emails: [formEmail.value.trim()],
      phones: formPhone.value.trim() ? [formPhone.value.trim()] : [],
      organization: formOrg.value.trim() || null,
      title: formTitle.value.trim() || null,
      note: formNote.value.trim() || null,
    })
    dialogOpen.value = false
    await load()
    toast.success('联系人已保存')
  } catch (err) {
    toast.error('保存失败', describeError(err))
  } finally {
    saving.value = false
  }
}

async function remove(c: ContactCardRecord): Promise<void> {
  if (!auth.accountId) return
  await deleteContact(auth.accountId, c.id)
  contacts.value = contacts.value.filter((item) => item.id !== c.id)
  toast.success('已删除联系人')
}

function mailTo(c: ContactCardRecord): void {
  composer.openNew()
  composer.to = [{ name: c.fullName, email: c.emails[0] }]
  closePanel()
}
</script>

<template>
  <IslandPanel
    title="通讯录"
    description="基于 JMAP Contacts（JSContact），写信时可直接发起会话"
    @close="closePanel()"
  >
    <div class="w-full max-w-[920px] px-2 pb-6 pt-2 sm:px-6">
      <div class="mb-4 flex flex-wrap items-center gap-2">
        <div class="relative flex-1 min-w-[200px]">
          <Search class="pointer-events-none absolute left-3 top-1/2 h-3.5 w-3.5 -translate-y-1/2 text-ink-4" />
          <input
            v-model="query"
            type="text"
            placeholder="搜索姓名、邮箱或组织…"
            class="h-9 w-full rounded-lg border border-line bg-surface pl-8 pr-3 text-[12.5px] text-ink outline-none focus:border-brand"
          />
        </div>
        <AppButton size="sm" variant="primary" @click="openCreate">
          <template #icon><Plus class="h-3.5 w-3.5" /></template>
          新建联系人
        </AppButton>
      </div>

      <div v-if="loading" class="flex items-center justify-center gap-2 py-12 text-[13px] text-ink-3">
        <Loader2 class="h-4 w-4 animate-spin" /> 正在加载…
      </div>

      <div v-else class="grid gap-2.5 sm:grid-cols-2">
        <div
          v-for="c in filtered"
          :key="c.id"
          class="flex items-start gap-3 rounded-[14px] border border-line bg-surface p-3.5 transition-colors hover:border-line-strong"
        >
          <span
            class="flex h-9 w-9 shrink-0 items-center justify-center rounded-full text-[13px] font-semibold text-white"
            :class="avatarColor(c.emails[0] || c.fullName)"
          >
            {{ initialOf(c.fullName) }}
          </span>
          <div class="min-w-0 flex-1 cursor-pointer" @click="openEdit(c)">
            <p class="truncate text-[13.5px] font-semibold text-ink">{{ c.fullName }}</p>
            <p class="truncate text-[12px] text-ink-3">{{ c.emails[0] }}</p>
            <p v-if="c.organization || c.title" class="mt-0.5 truncate text-[11.5px] text-ink-4">
              {{ [c.organization, c.title].filter(Boolean).join(' · ') }}
            </p>
          </div>
          <div class="flex shrink-0 items-center gap-1">
            <button
              v-if="c.emails[0]"
              type="button"
              class="cursor-pointer rounded-lg p-1.5 text-ink-3 hover:bg-surface-2 hover:text-brand"
              aria-label="写信"
              @click="mailTo(c)"
            >
              <Mail class="h-3.5 w-3.5" />
            </button>
            <button
              type="button"
              class="cursor-pointer rounded-lg p-1.5 text-ink-3 hover:bg-danger/10 hover:text-danger"
              aria-label="删除"
              @click="remove(c)"
            >
              <Trash2 class="h-3.5 w-3.5" />
            </button>
          </div>
        </div>
      </div>

      <p v-if="!loading && !filtered.length" class="py-10 text-center text-[12.5px] text-ink-4">
        <UserRound class="mx-auto mb-2 h-6 w-6 opacity-40" />
        暂无匹配联系人
      </p>
    </div>

    <AppDialog v-model:open="dialogOpen" :title="editingId ? '编辑联系人' : '新建联系人'" width="420px">
      <div class="space-y-3">
        <AppInput v-model="formName" label="姓名" placeholder="张三" />
        <AppInput v-model="formEmail" label="邮箱" placeholder="zhangsan@example.com" />
        <AppInput v-model="formPhone" label="电话（可选）" />
        <AppInput v-model="formOrg" label="组织（可选）" />
        <AppInput v-model="formTitle" label="职位（可选）" />
        <AppInput v-model="formNote" label="备注（可选）" />
      </div>
      <template #footer>
        <AppButton variant="ghost" @click="dialogOpen = false">取消</AppButton>
        <AppButton variant="primary" :loading="saving" @click="submit">保存</AppButton>
      </template>
    </AppDialog>
  </IslandPanel>
</template>
