import { CORE, FILENODE, jmap } from './client'
import { translateFailure } from '../utils/i18n'
import type { FileNodeRecord, Id } from './types'

const USING = [CORE, FILENODE]

export async function listFileNodes(accountId: Id): Promise<FileNodeRecord[]> {
  const res = await jmap.callOne<{ list: FileNodeRecord[] }>(
    'FileNode/get',
    { accountId },
    USING,
  )
  return res.list ?? []
}

export async function createDirectory(
  accountId: Id,
  name: string,
  parentId: Id | null = null,
): Promise<Id> {
  const res = await jmap.callOne<{
    created?: Record<string, { id: Id }>
    notCreated?: Record<string, { type: string; description?: string }>
  }>(
    'FileNode/set',
    {
      accountId,
      create: {
        dir: {
          parentId,
          name: name.trim(),
          nodeType: 'Directory',
        },
      },
    },
    USING,
  )
  const created = res.created?.dir
  if (!created) {
    const err = res.notCreated?.dir
    throw new Error(translateFailure(err?.type, err?.description))
  }
  return created.id
}

export async function createFileFromBlob(
  accountId: Id,
  input: { name: string; blobId: Id; mediaType: string; size: number; parentId?: Id | null },
): Promise<Id> {
  const res = await jmap.callOne<{
    created?: Record<string, { id: Id }>
    notCreated?: Record<string, { type: string; description?: string }>
  }>(
    'FileNode/set',
    {
      accountId,
      create: {
        file: {
          parentId: input.parentId ?? null,
          name: input.name,
          nodeType: 'File',
          blobId: input.blobId,
          mediaType: input.mediaType || 'application/octet-stream',
          size: input.size,
        },
      },
    },
    USING,
  )
  const created = res.created?.file
  if (!created) {
    const err = res.notCreated?.file
    throw new Error(translateFailure(err?.type, err?.description))
  }
  return created.id
}

export async function renameFileNode(accountId: Id, id: Id, name: string): Promise<void> {
  const res = await jmap.callOne<{
    notUpdated?: Record<string, { type: string; description?: string }>
  }>(
    'FileNode/set',
    { accountId, update: { [id]: { name: name.trim() } } },
    USING,
  )
  const err = res.notUpdated?.[id]
  if (err) throw new Error(translateFailure(err.type, err.description))
}

export async function deleteFileNode(accountId: Id, id: Id): Promise<void> {
  await jmap.callOne('FileNode/set', { accountId, destroy: [id] }, USING)
}
