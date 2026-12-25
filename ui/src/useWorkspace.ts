import { useCallback, useEffect, useRef, useState } from 'react'
import { request, track } from './api'
import type { Offer, Order, Session, Snapshot } from './api'

export function useAction() {
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')
  async function run(action: () => Promise<void>) {
    setBusy(true)
    setError('')
    try { await action() }
    catch (failure) { setError(message(failure)) }
    finally { setBusy(false) }
  }
  return { busy, error, run }
}

function message(failure: unknown) {
  return failure instanceof Error ? failure.message : 'The request failed. Try again.'
}

export function useOrders(session: Session) {
  const [orders, setOrders] = useState<Order[]>()
  const [offers, setOffers] = useState<Offer[]>([])
  const [error, setError] = useState('')
  const latest = useRef(0)
  const reload = useCallback(async () => {
    const sequence = ++latest.current
    const [next, riderOffers] = await Promise.all([
      request<Order[]>('/api/orders', 'GET', session.token),
      session.role === 'RIDER'
        ? request<{ offers: Offer[] }>(`/api/riders/${session.id}/offers`, 'GET', session.token)
        : Promise.resolve({ offers: [] }),
    ])
    if (latest.current === sequence) {
      setOrders(next)
      setOffers(riderOffers.offers)
    }
  }, [session])

  useEffect(() => {
    let active = true
    let timer = 0
    async function refresh() {
      try {
        await reload()
        if (active) setError('')
      } catch (failure) {
        if (active) setError(message(failure))
      }
      if (active) timer = window.setTimeout(refresh, 1800)
    }
    void refresh()
    return () => { active = false; window.clearTimeout(timer) }
  }, [reload])

  return { orders, offers, error, reload }
}

export function useTracking(id: string, session: Session) {
  const [snapshot, setSnapshot] = useState<Snapshot>()
  const [connection, setConnection] = useState('Connecting')

  useEffect(() => {
    const controller = new AbortController()
    let timer = 0
    let terminal = false
    async function connect() {
      try {
        await track(id, session.token, controller.signal, () => setConnection('Live'), next => {
          terminal = ['DELIVERED', 'CANCELLED'].includes(next.status)
          setSnapshot(next)
          if (terminal) setConnection('Closed')
        })
      } catch {
        if (!controller.signal.aborted) setConnection('Reconnecting')
      }
      if (!controller.signal.aborted && !terminal) {
        setConnection('Reconnecting')
        timer = window.setTimeout(connect, 2200)
      }
    }
    void connect()
    return () => { controller.abort(); window.clearTimeout(timer) }
  }, [id, session])

  return { snapshot, connection }
}
