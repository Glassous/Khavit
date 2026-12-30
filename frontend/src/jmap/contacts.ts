import { CONTACTS, CORE, jmap } from './client'
import { translateFailure } from '../utils/i18n'
import type { AddressBookRecord, ContactCardRecord, Id } from './types'

const USING = [CORE, CONTACTS]

export async function listAddressBooks(accountId: Id): Promise<AddressBookRecord[]> {
  const res = await jmap.callOne<{ list: AddressBookRecord[] }>(
    'AddressBook/get',
    { accountId },
    USING,
  )
  return res.list ?? []
}

export async function listContacts(accountId: Id): Promise<ContactCardRecord[]> {
  const res = await jmap.callOne<{ list: ContactCardRecord[] }>(
    'ContactCard/get',
    { accountId },
    USING,
  )
  return res.list ?? []
}

export interface SaveContactInput {
  id?: Id
  addressBookIds?: Record<Id, boolean>
  fullName: string
  emails: string[]
  phones?: string[]
  organization?: string | null
  title?: string | null
  note?: string | null
}

export async function saveContact(accountId: Id, input: SaveContactInput): Promise<Id> {
  if (input.id) {
    const res = await jmap.callOne<{
      notUpdated?: Record<string, { type: string; description?: string }>
    }>(
      'ContactCard/set',
      {
        accountId,
        update: {
          [input.id]: {
            fullName: input.fullName.trim(),
            emails: input.emails.filter(Boolean),
            phones: input.phones?.filter(Boolean) ?? [],
            organization: input.organization?.trim() || null,
            title: input.title?.trim() || null,
            note: input.note?.trim() || null,
          },
        },
      },
      USING,
    )
    const err = res.notUpdated?.[input.id]
    if (err) throw new Error(translateFailure(err.type, err.description))
    return input.id
  }

  const res = await jmap.callOne<{
    created?: Record<string, { id: Id }>
    notCreated?: Record<string, { type: string; description?: string }>
  }>(
    'ContactCard/set',
    {
      accountId,
      create: {
        c1: {
          addressBookIds: input.addressBookIds ?? { default: true },
          fullName: input.fullName.trim(),
          emails: input.emails.filter(Boolean),
          phones: input.phones?.filter(Boolean) ?? [],
          organization: input.organization?.trim() || null,
          title: input.title?.trim() || null,
          note: input.note?.trim() || null,
        },
      },
    },
    USING,
  )
  const created = res.created?.c1
  if (!created) {
    const err = res.notCreated?.c1
    throw new Error(translateFailure(err?.type, err?.description))
  }
  return created.id
}

export async function deleteContact(accountId: Id, id: Id): Promise<void> {
  await jmap.callOne('ContactCard/set', { accountId, destroy: [id] }, USING)
}
