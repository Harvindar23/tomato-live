export type Point = { lat: number; lng: number }
export type Role = 'CUSTOMER' | 'RESTAURANT' | 'RIDER' | 'ADMIN'
export type Session = { id: string; name: string; token: string; role: Role; mockPayments: boolean; demo: boolean }
export type Restaurant = { id: string; name: string }
export type Status = 'PLACED' | 'ACCEPTED' | 'READY' | 'PICKED_UP' | 'DELIVERED' | 'CANCELLED'
export type Order = {
  id: string; status: Status; total: number; rider_id: string | null; payment_status: string
  items?: string; address?: string; restaurant?: string; pickupLat?: number; pickupLng?: number
  delivery_lat: number; delivery_lng: number
}
export type Offer = { offer_id: string; order_id: string }
export type Snapshot = { order_id: string; status: Status; rider: Point | null; eta_seconds: number | null }
export type Support = { tool: string; answer: string; delay_reason: string; mode: string }

async function fail(response: Response): Promise<never> {
  const body = await response.json().catch(() => null)
  throw new Error(body?.message ?? `Request failed (HTTP ${response.status}).`)
}

export async function request<T>(path: string, method = 'GET', token?: string, body?: unknown,
                                 headers: Record<string, string> = {}): Promise<T> {
  const response = await fetch(path, {
    method,
    headers: { ...headers, ...(token ? { Authorization: `Bearer ${token}` } : {}),
      ...(body !== undefined ? { 'Content-Type': 'application/json' } : {}) },
    body: body === undefined ? undefined : JSON.stringify(body),
  })
  if (!response.ok) return fail(response)
  return (response.status === 204 ? undefined : await response.json()) as T
}

export function setStatus(session: Session, order: Order, status: Status) {
  return request<Order>(`/api/orders/${order.id}/status`, 'POST', session.token, { status })
}

export function ping(session: Session, point: Point) {
  return request<void>(`/api/riders/${session.id}/location`, 'POST', session.token, point)
}

export async function track(orderId: string, token: string, signal: AbortSignal,
                            connected: () => void, publish: (snapshot: Snapshot) => void) {
  const response = await fetch(`/api/orders/${orderId}/track`, {
    signal, headers: { Authorization: `Bearer ${token}`, Accept: 'text/event-stream' },
  })
  if (!response.ok) return fail(response)
  if (!response.body) throw new Error('Tracking stream is unavailable.')
  connected()
  const reader = response.body.pipeThrough(new TextDecoderStream()).getReader()
  let buffer = ''
  try {
    while (!signal.aborted) {
      const chunk = await reader.read()
      if (chunk.done) return
      buffer += chunk.value
      const frames = buffer.split(/\r?\n\r?\n/)
      buffer = frames.pop() ?? ''
      for (const frame of frames) {
        const data = frame.split('\n').filter(line => line.startsWith('data:')).map(line => line.slice(5).trimStart())
        if (data.length) publish(JSON.parse(data.join('\n')) as Snapshot)
      }
    }
  } finally {
    reader.releaseLock()
  }
}
