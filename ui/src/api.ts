export type Point = { lat: number; lng: number }
export type Actor = { id: string; token: string }
export type Session = { customers: Actor[]; restaurants: Actor[]; riders: (Actor & { capacity: number })[] }
export type Status = 'PLACED' | 'ACCEPTED' | 'READY' | 'PICKED_UP' | 'DELIVERED' | 'CANCELLED'
export type Order = { id: string; status: Status; total: number; rider_id: string | null; payment_status: string }
export type Offer = { offer_id: string; order_id: string }
export type Snapshot = { order_id: string; status: Status; rider: Point | null; eta_seconds: number | null }
export type Support = { answer: string; delay_reason: string; mode: string }

export const pickup: Point = { lat: 28.6139, lng: 77.209 }
export const dropoff: Point = { lat: 28.6224, lng: 77.2215 }
export const origin: Point = { lat: 28.6085, lng: 77.2034 }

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

export function actors() {
  return request<Session>('/api/eval/actors', 'POST', undefined,
    { riders: 1, restaurants: 1, customers: 1, near: pickup, rider_capacity: 2 })
}

export function place(session: Session, key: string) {
  return request<Order>('/api/orders', 'POST', session.customers[0].token,
    { restaurant_id: session.restaurants[0].id, total: 349, delivery_lat: dropoff.lat, delivery_lng: dropoff.lng },
    { 'Idempotency-Key': key })
}

export function transition(order: Order, actor: Actor, status: Status) {
  return request<Order>(`/api/orders/${order.id}/status`, 'POST', actor.token, { status })
}

export function ping(rider: Actor, point: Point) {
  return request<void>(`/api/riders/${rider.id}/location`, 'POST', rider.token, point)
}

export async function pay(order: Order, secret: string, eventId: string) {
  const encoder = new TextEncoder()
  const key = await crypto.subtle.importKey('raw', encoder.encode(secret),
    { name: 'HMAC', hash: 'SHA-256' }, false, ['sign'])
  const payload = { id: eventId, type: 'payment.succeeded', data: { order_id: order.id, amount: order.total } }
  const timestamp = Math.floor(Date.now() / 1000)
  const signed = await crypto.subtle.sign('HMAC', key, encoder.encode(`${timestamp}.${JSON.stringify(payload)}`))
  const hex = Array.from(new Uint8Array(signed), value => value.toString(16).padStart(2, '0')).join('')
  await request('/api/payments/webhook', 'POST', undefined, payload, { 'X-Signature': `t=${timestamp},v1=${hex}` })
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
