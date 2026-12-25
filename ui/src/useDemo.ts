import { useEffect, useRef, useState } from 'react'
import { actors, dropoff, origin, pay, pickup, ping, place, request, track, transition } from './api'
import type { Offer, Order, Point, Session, Snapshot, Status, Support } from './api'

export type Activity = { label: string; time: string }

export function useDemo() {
  const [session, setSession] = useState<Session>()
  const [order, setOrder] = useState<Order>()
  const [offer, setOffer] = useState<Offer>()
  const [snapshot, setSnapshot] = useState<Snapshot>()
  const [stream, setStream] = useState('Standby')
  const [activity, setActivity] = useState<Activity[]>([])
  const [support, setSupport] = useState<Support>()
  const [secret, setSecret] = useState('')
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')
  const [signalError, setSignalError] = useState('')
  const point = useRef<Point>(origin)
  const orderKey = useRef('')
  const eventId = useRef('')
  const rider = session?.riders[0]
  const customer = session?.customers[0]
  const restaurant = session?.restaurants[0]
  const orderId = order?.id
  const status = order?.status
  const assigned = Boolean(order?.rider_id)

  function log(label: string) {
    const time = new Date().toLocaleTimeString([], { hour: '2-digit', minute: '2-digit', second: '2-digit' })
    setActivity(previous => [{ label, time }, ...previous])
  }

  async function run(action: () => Promise<void>) {
    setBusy(true)
    setError('')
    try {
      await action()
    } catch (failure) {
      setError(failure instanceof Error ? failure.message : 'The operation failed. Try again.')
    } finally {
      setBusy(false)
    }
  }

  useEffect(() => {
    if (!rider || status === 'DELIVERED' || status === 'CANCELLED') return
    let active = true
    async function sendPing() {
      if (status === 'PICKED_UP') {
        point.current = {
          lat: point.current.lat + (dropoff.lat - point.current.lat) * 0.23,
          lng: point.current.lng + (dropoff.lng - point.current.lng) * 0.23,
        }
      }
      try {
        await ping(rider!, point.current)
        if (active) setSignalError('')
      } catch (failure) {
        if (active) setSignalError(failure instanceof Error ? failure.message : 'Rider ping failed.')
      }
    }
    const timer = window.setInterval(sendPing, 5000)
    return () => { active = false; window.clearInterval(timer) }
  }, [rider, status])

  useEffect(() => {
    if (!orderId || !rider || status !== 'READY' || assigned) return
    let active = true
    let timer = 0
    async function poll() {
      try {
        const result = await request<{ offers: Offer[] }>(`/api/riders/${rider!.id}/offers`, 'GET', rider!.token)
        if (active) setOffer(result.offers.find(candidate => candidate.order_id === orderId))
      } catch (failure) {
        if (active) setSignalError(failure instanceof Error ? failure.message : 'Offers could not be loaded.')
      }
      if (active) timer = window.setTimeout(poll, 900)
    }
    void poll()
    return () => { active = false; window.clearTimeout(timer) }
  }, [orderId, rider, status, assigned])

  useEffect(() => {
    if (!orderId || !customer) return
    const controller = new AbortController()
    let timer = 0
    let terminal = false
    async function connect() {
      setStream('Connecting')
      try {
        await track(orderId!, customer!.token, controller.signal, () => setStream('Live'), next => {
          terminal = ['DELIVERED', 'CANCELLED'].includes(next.status)
          setSnapshot(next)
          if (terminal) setStream('Closed')
        })
      } catch {
        if (!controller.signal.aborted) setStream('Reconnecting')
      }
      if (!controller.signal.aborted && !terminal) {
        setStream('Reconnecting')
        timer = window.setTimeout(connect, 2200)
      }
    }
    void connect()
    return () => { controller.abort(); window.clearTimeout(timer) }
  }, [orderId, customer])

  function start() {
    return run(async () => {
      const current = session ?? await actors()
      if (!session) setSession(current)
      await ping(current.riders[0], origin)
      if (!orderKey.current) orderKey.current = crypto.randomUUID()
      const created = await place(current, orderKey.current)
      setOrder(created)
      log('Customer placed order')
    })
  }

  function confirmPayment() {
    if (!order || !customer || !secret.trim()) return
    return run(async () => {
      const path = `/api/orders/${order.id}`
      if (!eventId.current) eventId.current = crypto.randomUUID()
      try {
        await pay(order, secret, eventId.current)
      } catch (failure) {
        const saved = await request<Order>(path, 'GET', customer.token).catch(() => undefined)
        if (saved?.payment_status !== 'SUCCEEDED') throw failure
      }
      setOrder(await request<Order>(path, 'GET', customer.token))
      setSecret('')
      log('Signed payment verified')
    })
  }

  function update(next: Status, label: string) {
    const actor = ['PICKED_UP', 'DELIVERED'].includes(next) ? rider : restaurant
    if (!order || !actor) return
    return run(async () => {
      setOrder(await transition(order, actor, next))
      log(label)
      if (next === 'PICKED_UP') {
        point.current = pickup
        await ping(actor, pickup)
      }
    })
  }

  function acceptOffer() {
    if (!order || !offer || !rider || !customer) return
    return run(async () => {
      const path = `/api/orders/${order.id}`
      try {
        await request(`/api/riders/${rider.id}/offers/${offer.offer_id}/accept`, 'POST', rider.token)
      } catch (failure) {
        const saved = await request<Order>(path, 'GET', customer.token).catch(() => undefined)
        if (saved?.rider_id !== rider.id) throw failure
      }
      setOrder(await request<Order>(path, 'GET', customer.token))
      setOffer(undefined)
      log('Rider accepted dispatch offer')
    })
  }

  function ask(question: string) {
    if (!order || !customer) return
    return run(async () => {
      setSupport(await request<Support>('/api/support/ask', 'POST', customer.token, { order_id: order.id, question }))
    })
  }

  function reset() {
    setSession(undefined)
    setOrder(undefined)
    setOffer(undefined)
    setSnapshot(undefined)
    setStream('Standby')
    setActivity([])
    setSupport(undefined)
    setSecret('')
    setError('')
    setSignalError('')
    point.current = origin
    orderKey.current = ''
    eventId.current = ''
  }

  return { order, offer, snapshot, stream, activity, support, secret, setSecret, busy, error, signalError,
    start, confirmPayment, update, acceptOffer, ask, reset }
}
