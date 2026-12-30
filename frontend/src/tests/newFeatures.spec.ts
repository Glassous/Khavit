import { beforeEach, describe, expect, it } from 'vitest'
import { compileSieveRules } from '../jmap/sieve'
import { buildFallbackEml, parseAuthResults } from '../utils/authResults'
import { parseIcsPreview } from '../jmap/calendars'
import { resolveAdminSection, resolvePanel } from '../utils/panel'
import { handle, reset } from '../mocks/mockServer'

describe('compileSieveRules', () => {
  it('compiles enabled rules with required extensions', () => {
    const script = compileSieveRules([
      {
        id: '1',
        name: 'GitHub 通知',
        enabled: true,
        field: 'from',
        op: 'contains',
        value: 'github.com',
        action: 'fileinto',
        target: 'GitHub',
      },
      {
        id: '2',
        name: '忽略禁用规则',
        enabled: false,
        field: 'subject',
        op: 'contains',
        value: 'ignored',
        action: 'discard',
      },
    ])
    expect(script).toContain('require ["fileinto"];')
    expect(script).toContain('address :contains "from" "github.com"')
    expect(script).toContain('fileinto "GitHub";')
    expect(script).not.toContain('ignored')
  })
})

describe('authResults & EML export', () => {
  it('parses SPF / DKIM / DMARC verdicts', () => {
    const result = parseAuthResults({
      id: 'm-1',
      threadId: 'th-1',
      mailboxIds: {},
      keywords: {},
      size: 10,
      'header:Authentication-Results:asText':
        'mail.khavit.dev; spf=pass smtp.mailfrom=a.com; dkim=pass; dmarc=fail',
    })
    expect(result).toEqual({
      spf: 'pass',
      dkim: 'pass',
      dmarc: 'fail',
      raw: 'mail.khavit.dev; spf=pass smtp.mailfrom=a.com; dkim=pass; dmarc=fail',
    })
  })

  it('builds fallback eml content', () => {
    const eml = buildFallbackEml({
      id: 'm-1',
      threadId: 'th-1',
      mailboxIds: {},
      keywords: {},
      size: 10,
      from: [{ name: 'Alice', email: 'alice@example.com' }],
      to: [{ email: 'bob@example.com' }],
      subject: 'Hello',
      bodyValues: { text: { value: 'World' } },
    })
    expect(eml).toContain('From: Alice <alice@example.com>')
    expect(eml).toContain('Subject: Hello')
    expect(eml).toContain('World')
  })
})

describe('parseIcsPreview', () => {
  it('parses basic VEVENT fields', () => {
    const ics = [
      'BEGIN:VCALENDAR',
      'BEGIN:VEVENT',
      'SUMMARY:季度评审',
      'DTSTART:20261231T090000Z',
      'DTEND:20261231T100000Z',
      'LOCATION:线上会议',
      'ORGANIZER:mailto:boss@khavit.dev',
      'END:VEVENT',
      'END:VCALENDAR',
    ].join('\n')
    const ev = parseIcsPreview(ics)
    expect(ev?.title).toBe('季度评审')
    expect(ev?.location).toBe('线上会议')
    expect(ev?.organizer).toBe('boss@khavit.dev')
    expect(ev?.start).toBe('2026-12-31T09:00:00Z')
  })
})

describe('panel routing helpers', () => {
  it('resolves all new island panels and admin sections', () => {
    expect(resolvePanel({ panel: 'rules' })).toBe('rules')
    expect(resolvePanel({ panel: 'contacts' })).toBe('contacts')
    expect(resolvePanel({ panel: 'calendar' })).toBe('calendar')
    expect(resolvePanel({ panel: 'drive' })).toBe('drive')
    expect(resolveAdminSection({ section: 'system' })).toBe('system')
  })
})

describe('mockServer extended JMAP methods', () => {
  beforeEach(() => {
    reset()
  })

  it('supports Mailbox/set create and destroy', async () => {
    const res = await handle('demo@khavit.dev', [
      ['Mailbox/set', { create: { m1: { name: '账单' } } }, 'c1'],
    ])
    const createdId = (res.methodResponses[0][1] as any).created.m1.id
    expect(createdId).toBeTruthy()
    const del = await handle('demo@khavit.dev', [
      ['Mailbox/set', { destroy: [createdId] }, 'c2'],
    ])
    expect((del.methodResponses[0][1] as any).destroyed).toContain(createdId)
  })

  it('supports VacationResponse, Contacts, Calendars, FileNode, Sieve, and System APIs', async () => {
    const res = await handle('demo@khavit.dev', [
      ['VacationResponse/set', { update: { singleton: { isEnabled: true, subject: 'Out' } } }, 'v1'],
      ['VacationResponse/get', { ids: ['singleton'] }, 'v2'],
      ['ContactCard/get', {}, 'ct1'],
      ['CalendarEvent/get', {}, 'ev1'],
      ['FileNode/get', {}, 'fn1'],
      ['SieveScript/get', {}, 's1'],
      ['x:Certificate/get', {}, 'cert1'],
      ['x:Tracer/get', {}, 'tr1'],
      ['x:SystemSettings/get', {}, 'sys1'],
    ])
    expect((res.methodResponses[1][1] as any).list[0].isEnabled).toBe(true)
    expect((res.methodResponses[2][1] as any).list.length).toBeGreaterThan(0)
    expect((res.methodResponses[3][1] as any).list.length).toBeGreaterThan(0)
    expect((res.methodResponses[4][1] as any).list.length).toBeGreaterThan(0)
    expect((res.methodResponses[5][1] as any).list.length).toBeGreaterThan(0)
    expect((res.methodResponses[6][1] as any).list.length).toBeGreaterThan(0)
    expect((res.methodResponses[7][1] as any).list.length).toBeGreaterThan(0)
    expect((res.methodResponses[8][1] as any).list[0].version).toContain('Stalwart')
  })
})
