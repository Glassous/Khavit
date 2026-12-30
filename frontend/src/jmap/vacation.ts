import { CORE, VACATION, jmap } from './client'
import { translateFailure } from '../utils/i18n'
import type { Id, VacationResponseRecord } from './types'

const USING = [CORE, VACATION]

export async function getVacationResponse(accountId: Id): Promise<VacationResponseRecord> {
  const res = await jmap.callOne<{ list: VacationResponseRecord[] }>(
    'VacationResponse/get',
    { accountId, ids: ['singleton'] },
    USING,
  )
  return (
    res.list?.[0] ?? {
      id: 'singleton',
      isEnabled: false,
      fromDate: null,
      toDate: null,
      subject: null,
      textBody: null,
    }
  )
}

export async function setVacationResponse(
  accountId: Id,
  patch: Partial<Omit<VacationResponseRecord, 'id'>>,
): Promise<void> {
  const res = await jmap.callOne<{
    notUpdated?: Record<string, { type: string; description?: string }>
  }>(
    'VacationResponse/set',
    {
      accountId,
      update: { singleton: patch },
    },
    USING,
  )
  const err = res.notUpdated?.singleton
  if (err) throw new Error(translateFailure(err.type, err.description))
}
