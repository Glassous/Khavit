import { CALENDARS, CORE, jmap } from './client'
import { translateFailure } from '../utils/i18n'
import type { CalendarEventRecord, CalendarRecord, Id, ParticipantStatus } from './types'

const USING = [CORE, CALENDARS]

export async function listCalendars(accountId: Id): Promise<CalendarRecord[]> {
  const res = await jmap.callOne<{ list: CalendarRecord[] }>(
    'Calendar/get',
    { accountId },
    USING,
  )
  return res.list ?? []
}

export async function listCalendarEvents(accountId: Id): Promise<CalendarEventRecord[]> {
  const res = await jmap.callOne<{ list: CalendarEventRecord[] }>(
    'CalendarEvent/get',
    { accountId },
    USING,
  )
  return res.list ?? []
}

export async function createCalendarEvent(
  accountId: Id,
  event: Omit<CalendarEventRecord, 'id'>,
): Promise<Id> {
  const res = await jmap.callOne<{
    created?: Record<string, { id: Id }>
    notCreated?: Record<string, { type: string; description?: string }>
  }>(
    'CalendarEvent/set',
    { accountId, create: { ev1: event } },
    USING,
  )
  const created = res.created?.ev1
  if (!created) {
    const err = res.notCreated?.ev1
    throw new Error(translateFailure(err?.type, err?.description))
  }
  return created.id
}

export async function updateEventRsvp(
  accountId: Id,
  eventId: Id,
  status: ParticipantStatus,
): Promise<void> {
  const res = await jmap.callOne<{
    notUpdated?: Record<string, { type: string; description?: string }>
  }>(
    'CalendarEvent/set',
    { accountId, update: { [eventId]: { myStatus: status } } },
    USING,
  )
  const err = res.notUpdated?.[eventId]
  if (err) throw new Error(translateFailure(err.type, err.description))
}

export async function deleteCalendarEvent(accountId: Id, eventId: Id): Promise<void> {
  await jmap.callOne('CalendarEvent/set', { accountId, destroy: [eventId] }, USING)
}

/** 轻量级解析 .ics 文本为会议卡片（兼容离线与真实邮件附件） */
export function parseIcsPreview(icsText: string): Omit<CalendarEventRecord, 'id' | 'calendarIds'> | null {
  if (!icsText || !icsText.includes('BEGIN:VEVENT')) return null
  const get = (key: string) => {
    const m = icsText.match(new RegExp(`^${key}(?:;[^:]*)?:(.*)$`, 'mi'))
    return m?.[1]?.trim() ?? ''
  }
  const toIso = (raw: string) => {
    const m = raw.match(/^(\d{4})(\d{2})(\d{2})(?:T(\d{2})(\d{2})(\d{2})(Z)?)?/)
    if (!m) return new Date().toISOString()
    if (!m[4]) return `${m[1]}-${m[2]}-${m[3]}T00:00:00`
    return `${m[1]}-${m[2]}-${m[3]}T${m[4]}:${m[5]}:${m[6]}${m[7] ?? ''}`
  }
  const summary = get('SUMMARY') || '未命名会议'
  const dtStart = get('DTSTART')
  const dtEnd = get('DTEND')
  return {
    title: summary,
    location: get('LOCATION') || null,
    description: get('DESCRIPTION').replace(/\\n/g, '\n') || null,
    organizer: get('ORGANIZER').replace(/^mailto:/i, '') || null,
    start: toIso(dtStart),
    end: dtEnd ? toIso(dtEnd) : null,
    myStatus: 'needs-action',
  }
}
