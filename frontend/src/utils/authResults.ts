import type { AuthVerdict, Email, EmailAuthResults } from '../jmap/types'

function extractVerdict(header: string, mechanism: 'spf' | 'dkim' | 'dmarc'): AuthVerdict {
  const match = header.match(new RegExp(`\\b${mechanism}\\s*=\\s*([a-z]+)`, 'i'))
  if (!match) return 'none'
  const val = match[1].toLowerCase()
  if (val === 'pass') return 'pass'
  if (val === 'fail' || val === 'permerror' || val === 'reject') return 'fail'
  if (val === 'softfail' || val === 'neutral' || val === 'temperror') return 'softfail'
  return 'none'
}

/**
 * 解析邮件的 Authentication-Results / Received-SPF 头，提取 SPF/DKIM/DMARC 状态。
 */
export function parseAuthResults(email: Email | null | undefined): EmailAuthResults | null {
  if (!email) return null
  const raw =
    email['header:Authentication-Results:asText'] ??
    email.headers?.find((h) => h.name.toLowerCase() === 'authentication-results')?.value ??
    ''
  const spfRaw =
    email['header:Received-SPF:asText'] ??
    email.headers?.find((h) => h.name.toLowerCase() === 'received-spf')?.value ??
    ''

  if (!raw && !spfRaw) return null

  let spf = extractVerdict(raw, 'spf')
  if (spf === 'none' && spfRaw) {
    if (/^\s*pass\b/i.test(spfRaw)) spf = 'pass'
    else if (/^\s*fail\b/i.test(spfRaw)) spf = 'fail'
    else if (/^\s*(softfail|neutral)\b/i.test(spfRaw)) spf = 'softfail'
  }
  const dkim = extractVerdict(raw, 'dkim')
  const dmarc = extractVerdict(raw, 'dmarc')
  if (spf === 'none' && dkim === 'none' && dmarc === 'none') return null

  return { spf, dkim, dmarc, raw: raw || spfRaw }
}

/** 将原始邮件头和正文拼成简单 .eml 导出（若真实后端无 blobId 时兜底） */
export function buildFallbackEml(email: Email): string {
  const from = email.from?.map((a) => (a.name ? `${a.name} <${a.email}>` : a.email)).join(', ') ?? ''
  const to = email.to?.map((a) => (a.name ? `${a.name} <${a.email}>` : a.email)).join(', ') ?? ''
  const body = email.bodyValues ? Object.values(email.bodyValues).map((v) => v.value).join('\n\n') : ''
  return [
    `From: ${from}`,
    `To: ${to}`,
    `Subject: ${email.subject ?? ''}`,
    `Date: ${email.receivedAt ?? email.sentAt ?? new Date().toUTCString()}`,
    `Message-ID: ${email.messageId?.[0] ?? `<${email.id}@khavit.local>`}`,
    'MIME-Version: 1.0',
    'Content-Type: text/plain; charset="utf-8"',
    '',
    body,
  ].join('\r\n')
}
