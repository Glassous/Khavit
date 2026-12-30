import { onBeforeUnmount, ref } from 'vue'
import { jmap } from '../jmap/client'
import { useAuthStore } from '../stores/auth'
import { useMailStore } from '../stores/mail'

const NOTIFY_KEY = 'postal.desktopNotify.v1'

export function readDesktopNotifyEnabled(): boolean {
  try {
    return localStorage.getItem(NOTIFY_KEY) === '1'
  } catch {
    return false
  }
}

export function writeDesktopNotifyEnabled(enabled: boolean): void {
  try {
    localStorage.setItem(NOTIFY_KEY, enabled ? '1' : '0')
  } catch {
    // 忽略存储受限
  }
}

/**
 * 实时推送：优先使用同源 JMAP EventSource（SSE）监听 Email / Mailbox 状态变更。
 * 本地 Mock 模式下跳过真实网络长连接。
 */
export function usePushEvents() {
  const auth = useAuthStore()
  const mail = useMailStore()
  const connected = ref(false)
  let source: EventSource | null = null
  let reconnectTimer: ReturnType<typeof setTimeout> | null = null
  let retryDelay = 3000
  let disposed = false

  function maybeNotify(newCount: number): void {
    if (newCount <= 0 || !readDesktopNotifyEnabled()) return
    if (typeof Notification === 'undefined' || Notification.permission !== 'granted') return
    try {
      new Notification('Khavit 邮局', {
        body: `收到 ${newCount} 封新邮件`,
        tag: 'khavit-new-mail',
      })
    } catch {
      // 忽略通知被浏览器拦截
    }
  }

  function stop(): void {
    if (reconnectTimer) {
      clearTimeout(reconnectTimer)
      reconnectTimer = null
    }
    if (source) {
      source.close()
      source = null
    }
    connected.value = false
  }

  function start(): void {
    stop()
    if (disposed || typeof EventSource === 'undefined') return
    const isMock =
      import.meta.env.DEV &&
      (import.meta.env.VITE_USE_MOCK as string | undefined)?.toLowerCase() !== 'false'
    if (isMock || !jmap.authenticated) return

    const url = `${window.location.origin}/jmap/eventsource/?types=Email,Mailbox&closeafter=no&ping=60`
    try {
      source = new EventSource(url, { withCredentials: true })
    } catch {
      return
    }

    source.onopen = () => {
      connected.value = true
      retryDelay = 3000
    }

    source.addEventListener('state', async () => {
      const prevUnread = auth.inboxUnread
      await Promise.all([auth.refreshMailboxes(), mail.loadFirstPage()])
      const delta = auth.inboxUnread - prevUnread
      if (delta > 0) maybeNotify(delta)
    })

    source.onerror = () => {
      connected.value = false
      if (source) {
        source.close()
        source = null
      }
      if (!disposed) {
        reconnectTimer = setTimeout(start, Math.min(retryDelay, 60_000))
        retryDelay = Math.min(retryDelay * 2, 60_000)
      }
    }
  }

  onBeforeUnmount(() => {
    disposed = true
    stop()
  })

  return { connected, start, stop }
}
