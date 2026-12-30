import { CORE, SIEVE, jmap } from './client'
import { translateFailure } from '../utils/i18n'
import type { Id, SieveRule, SieveScriptRecord } from './types'

const USING = [CORE, SIEVE]

function escapeSieve(value: string): string {
  return value.replace(/\\/g, '\\\\').replace(/"/g, '\\"')
}

/** 将结构化规则编译为可执行的 RFC 5228 Sieve 脚本 */
export function compileSieveRules(rules: SieveRule[]): string {
  const active = rules.filter((r) => r.enabled && r.value.trim())
  const requires = new Set<string>()
  const blocks: string[] = []

  for (const rule of active) {
    const val = escapeSieve(rule.value.trim())
    const op = rule.op === 'is' ? ':is' : rule.op === 'matches' ? ':matches' : ':contains'

    let test = ''
    switch (rule.field) {
      case 'from':
        test = `address ${op} "from" "${val}"`
        break
      case 'to':
        test = `address ${op} ["to", "cc"] "${val}"`
        break
      case 'subject':
        test = `header ${op} "subject" "${val}"`
        break
      case 'body':
        requires.add('body')
        test = `body :text ${op} "${val}"`
        break
      case 'header':
        test = `header ${op} "X-Spam-Status" "${val}"`
        break
    }

    let action = ''
    switch (rule.action) {
      case 'fileinto':
        requires.add('fileinto')
        action = `fileinto "${escapeSieve(rule.target?.trim() || 'Archive')}";\n  stop;`
        break
      case 'markRead':
        requires.add('imap4flags')
        action = `addflag "\\\\Seen";`
        break
      case 'flag':
        requires.add('imap4flags')
        action = `addflag "\\\\Flagged";`
        break
      case 'junk':
        requires.add('fileinto')
        action = `fileinto "Junk Mail";\n  stop;`
        break
      case 'discard':
        action = `discard;\n  stop;`
        break
      case 'redirect':
        action = `redirect "${escapeSieve(rule.target?.trim() || '')}";\n  stop;`
        break
    }

    blocks.push(`# rule:${rule.id} ${rule.name}\nif ${test} {\n  ${action}\n}`)
  }

  const header = requires.size
    ? `require [${Array.from(requires).map((r) => `"${r}"`).join(', ')}];\n\n`
    : ''
  return `${header}${blocks.join('\n\n')}\n`
}

export async function listSieveScripts(accountId: Id): Promise<SieveScriptRecord[]> {
  const res = await jmap.callOne<{ list: SieveScriptRecord[] }>(
    'SieveScript/get',
    { accountId },
    USING,
  )
  return res.list ?? []
}

export async function validateSieveScript(accountId: Id, blobId: Id): Promise<string | null> {
  const res = await jmap.callOne<{ error?: { description?: string; type?: string } | null }>(
    'SieveScript/validate',
    { accountId, blobId },
    USING,
  )
  if (res.error) return res.error.description || res.error.type || '脚本语法错误'
  return null
}

export async function saveSieveScript(
  accountId: Id,
  name: string,
  content: string,
  options: { id?: Id; activate?: boolean } = {},
): Promise<Id> {
  const file = new File([content], `${name}.sieve`, { type: 'application/sieve' })
  const uploaded = await jmap.upload(file)

  if (options.id) {
    const res = await jmap.callOne<{
      notUpdated?: Record<string, { type: string; description?: string }>
    }>(
      'SieveScript/set',
      {
        accountId,
        update: { [options.id]: { name, blobId: uploaded.blobId } },
        ...(options.activate ? { onSuccessActivateScript: options.id } : {}),
      },
      USING,
    )
    const err = res.notUpdated?.[options.id]
    if (err) throw new Error(translateFailure(err.type, err.description))
    return options.id
  }

  const res = await jmap.callOne<{
    created?: Record<string, { id: Id }>
    notCreated?: Record<string, { type: string; description?: string }>
  }>(
    'SieveScript/set',
    {
      accountId,
      create: { s1: { name, blobId: uploaded.blobId } },
      ...(options.activate ? { onSuccessActivateScript: '#s1' } : {}),
    },
    USING,
  )
  const created = res.created?.s1
  if (!created) {
    const err = res.notCreated?.s1
    throw new Error(translateFailure(err?.type, err?.description))
  }
  return created.id
}

export async function activateSieveScript(accountId: Id, id: Id | null): Promise<void> {
  await jmap.callOne(
    'SieveScript/set',
    { accountId, onSuccessActivateScript: id },
    USING,
  )
}

export async function deleteSieveScript(accountId: Id, id: Id): Promise<void> {
  await jmap.callOne('SieveScript/set', { accountId, destroy: [id] }, USING)
}
