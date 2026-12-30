import { CORE, MAIL, SUBMISSION, jmap } from './client'
import { fieldLabel, translateFailure } from '../utils/i18n'
import type { EmailAddress, Id, Identity } from './types'

export async function getIdentities(accountId: Id): Promise<Identity[]> {
  // using 必须带 submission，否则 unknownMethod（实测）
  const res = await jmap.callOne<{ list: Identity[] }>(
    'Identity/get',
    { accountId },
    [CORE, MAIL, SUBMISSION],
  )
  return res.list ?? []
}

export interface SaveIdentityInput {
  id?: Id
  name: string
  email: string
  replyTo?: EmailAddress[] | null
  textSignature?: string
  htmlSignature?: string
}

export async function saveIdentity(accountId: Id, input: SaveIdentityInput): Promise<Id> {
  if (input.id) {
    const patch: Record<string, unknown> = {
      name: input.name,
      textSignature: input.textSignature ?? '',
      htmlSignature: input.htmlSignature ?? '',
    }
    if (input.replyTo?.length) patch.replyTo = input.replyTo
    const res = await jmap.callOne<{ notUpdated?: Record<string, { type: string; description?: string }> }>(
      'Identity/set',
      { accountId, update: { [input.id]: patch } },
      [CORE, MAIL, SUBMISSION],
    )
    const err = res.notUpdated?.[input.id]
    if (err) throw new Error(translateFailure(err.type, err.description))
    return input.id
  }

  const payload: Record<string, unknown> = {
    name: input.name,
    email: input.email,
    textSignature: input.textSignature ?? '',
    htmlSignature: input.htmlSignature ?? '',
  }
  if (input.replyTo?.length) payload.replyTo = input.replyTo
  const res = await jmap.callOne<{
    created?: Record<string, { id: Id }>
    notCreated?: Record<string, { type: string; description?: string }>
  }>('Identity/set', { accountId, create: { id1: payload } }, [CORE, MAIL, SUBMISSION])
  const created = res.created?.id1
  if (!created) {
    const err = res.notCreated?.id1
    throw new Error(translateFailure(err?.type, err?.description))
  }
  return created.id
}

export async function deleteIdentity(accountId: Id, identityId: Id): Promise<void> {
  const res = await jmap.callOne<{ notDestroyed?: Record<string, { type: string; description?: string }> }>(
    'Identity/set',
    { accountId, destroy: [identityId] },
    [CORE, MAIL, SUBMISSION],
  )
  const err = res.notDestroyed?.[identityId]
  if (err) throw new Error(translateFailure(err.type, err.description))
}

export interface OutgoingAttachment {
  blobId: Id
  type: string
  name: string
  size?: number
}

export interface OutgoingEmail {
  from?: EmailAddress[]
  to: EmailAddress[]
  cc?: EmailAddress[]
  bcc?: EmailAddress[]
  subject: string
  text: string
  html?: string
  attachments?: OutgoingAttachment[]
  inReplyTo?: string[]
  references?: string[]
}

function toEmailBody(input: OutgoingEmail): Record<string, unknown> {
  const bodyValues: Record<string, { value: string; charset: string }> = {
    text: { value: input.text || '', charset: 'utf-8' },
  }
  const body: Record<string, unknown> = {
    bodyValues,
    textBody: [{ partId: 'text', type: 'text/plain' }],
  }

  if (input.html && input.html.trim()) {
    bodyValues.html = { value: input.html, charset: 'utf-8' }
    body.htmlBody = [{ partId: 'html', type: 'text/html' }]
  }

  if (input.attachments?.length) {
    body.attachments = input.attachments.map((item) => ({
      blobId: item.blobId,
      type: item.type,
      name: item.name,
      disposition: 'attachment',
    }))
  }

  return body
}

async function createDraft(
  accountId: Id,
  base: Record<string, unknown>,
): Promise<{ id: Id; threadId?: Id }> {
  const res = await jmap.callOne<{
    created?: Record<string, { id: Id; threadId?: Id }>
    notCreated?: Record<string, { type: string; description?: string; properties?: string[] }>
  }>('Email/set', { accountId, create: { draft: base } }, [CORE, MAIL])

  const created = res.created?.draft
  if (!created) {
    const failure = res.notCreated?.draft
    const fields = (failure?.properties ?? []).map((item) => fieldLabel(item)).join('、')
    const reason = translateFailure(failure?.type, failure?.description)
    throw new Error(fields ? `草稿创建失败：${fields}${reason}` : `草稿创建失败：${reason}`)
  }
  return { id: created.id, threadId: created.threadId }
}

/** 创建或更新草稿，返回 emailId */
export async function saveDraft(
  accountId: Id,
  draftsMailboxId: Id,
  input: OutgoingEmail,
  existingDraftId?: Id,
): Promise<{ id: Id; threadId?: Id }> {
  // 注意：Stalwart 对 null 值字段会报 invalidProperties（实测 cc: null 被拒），
  // 所以可选字段一律「不存在」而不是 null
  const base: Record<string, unknown> = {
    mailboxIds: { [draftsMailboxId]: true },
    keywords: { $draft: true, $seen: true },
    to: input.to,
    subject: input.subject || '(无主题)',
    ...toEmailBody(input),
  }

  if (input.from?.length) base.from = input.from
  if (input.cc?.length) base.cc = input.cc
  if (input.bcc?.length) base.bcc = input.bcc
  if (input.inReplyTo?.length) base.inReplyTo = input.inReplyTo
  if (input.references?.length) base.references = input.references

  // JMAP 规定 Email 除 mailboxIds/keywords 外不可变，实测 Stalwart 也拒绝 update 正文
  // （会返回 notUpdated: invalidProperties），所以「编辑草稿」= 新建一封 + 销毁旧的
  if (existingDraftId) {
    const fresh = await createDraft(accountId, base)
    await jmap
      .callOne('Email/set', { accountId, destroy: [existingDraftId] }, [CORE, MAIL])
      .catch((err) => console.error('[submit] 旧草稿清理失败', err))
    return fresh
  }

  return createDraft(accountId, base)
}

export interface SubmitParams {
  emailId: Id
  identityId: Id
  sentMailboxId: Id
  draftsMailboxId: Id
  envelope: { from: string; to: string[] }
  /** 可选：FUTURERELEASE 延迟/定时发送（ISO 时间串，如 2026-12-31T08:00:00Z） */
  sendAt?: string
  /** 可选：相对延迟秒数（用于服务端撤销发送窗口） */
  holdForSeconds?: number
}

/** 提交发信：成功后把邮件从草稿箱移到已发送，并去掉 $draft */
export async function submitEmail(accountId: Id, params: SubmitParams): Promise<Id> {
  let mailFromParameters: Record<string, string> | null = null
  if (params.sendAt) {
    mailFromParameters = { HOLDUNTIL: params.sendAt }
  } else if (params.holdForSeconds && params.holdForSeconds > 0) {
    mailFromParameters = { HOLDFOR: String(Math.round(params.holdForSeconds)) }
  }

  const res = await jmap.callOne<{
    created?: Record<string, { id: Id }>
    notCreated?: Record<string, { type: string; description?: string }>
  }>(
    'EmailSubmission/set',
    {
      accountId,
      create: {
        submission: {
          emailId: params.emailId,
          identityId: params.identityId,
          envelope: {
            mailFrom: { email: params.envelope.from, parameters: mailFromParameters },
            rcptTo: params.envelope.to.map((email) => ({ email, parameters: null })),
          },
        },
      },
      onSuccessUpdateEmail: {
        '#submission': {
          [`mailboxIds/${params.draftsMailboxId}`]: null,
          [`mailboxIds/${params.sentMailboxId}`]: true,
          'keywords/$draft': null,
          'keywords/$seen': true,
        },
      },
    },
    [CORE, MAIL, SUBMISSION],
  )

  const created = res.created?.submission
  if (!created) {
    const failure = res.notCreated?.submission
    throw new Error(translateFailure(failure?.type, failure?.description))
  }
  return created.id
}

/** 取消尚未投递的延迟/定时发送任务 */
export async function cancelSubmission(accountId: Id, submissionId: Id): Promise<void> {
  await jmap.callOne(
    'EmailSubmission/set',
    {
      accountId,
      update: { [submissionId]: { undoStatus: 'canceled' } },
    },
    [CORE, MAIL, SUBMISSION],
  )
}

/** 一键发送：先落草稿再提交，失败时草稿还在，不会丢内容 */
export async function sendEmail(
  accountId: Id,
  params: {
    identity: Identity
    draftsMailboxId: Id
    sentMailboxId: Id
    input: OutgoingEmail
    existingDraftId?: Id
    sendAt?: string
    holdForSeconds?: number
  },
): Promise<{ emailId: Id; submissionId: Id }> {
  const draft = await saveDraft(accountId, params.draftsMailboxId, params.input, params.existingDraftId)

  const recipients = [
    ...params.input.to,
    ...(params.input.cc ?? []),
    ...(params.input.bcc ?? []),
  ]
    .map((item) => item.email)
    .filter(Boolean)

  const submissionId = await submitEmail(accountId, {
    emailId: draft.id,
    identityId: params.identity.id,
    sentMailboxId: params.sentMailboxId,
    draftsMailboxId: params.draftsMailboxId,
    envelope: { from: params.identity.email, to: recipients },
    sendAt: params.sendAt,
    holdForSeconds: params.holdForSeconds,
  })

  return { emailId: draft.id, submissionId }
}
