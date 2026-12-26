import { LocationPicker } from './LocationPicker'
import { KitchenMenu } from './KitchenMenu'
import { useEffect, useState } from 'react'
import type { FormEvent } from 'react'
import { Bike, MapPin, Store } from 'lucide-react'
import { ping, request, setStatus } from './api'
import type { Point, Session, Status } from './api'
import { DeliveryMap } from './RouteView'
import { formatStatus, OrderRef } from './OrderList'
import { useAction, useOrders } from './useWorkspace'

export function RestaurantWorkspace({ session }: { session: Session }) {
  const list = useOrders(session)
  const { busy, error, run } = useAction()
  const orders = list.orders ?? []
  return <div className="layout"><KitchenMenu session={session} /><section className="card">
    <div className="panel-title"><span className="badge-icon"><Store size={19} /></span><div><h2>Kitchen orders</h2>
      <p>Accept paid orders and notify dispatch when they’re ready.</p></div></div>
    {(error || list.error) && <p className="error" role="alert">{error || list.error}</p>}
    <ul className="role-rows">
      {orders.map(order => {
        const next: Status | null = order.status === 'PLACED' && order.payment_status === 'SUCCEEDED' ? 'ACCEPTED' :
          order.status === 'ACCEPTED' ? 'READY' : null
        return <li key={order.id}>
          <div><OrderRef order={order} /><p>{order.items}</p><p>{formatStatus(order)} · ₹{order.total.toFixed(2)}</p></div>
          <div className="row-actions">
            {next && <button className="secondary" disabled={busy} onClick={() =>
              run(async () => { await setStatus(session, order, next); await list.reload() })}>
              {next === 'ACCEPTED' ? 'Accept order' : 'Mark food ready'}
            </button>}
            {['PLACED', 'ACCEPTED', 'READY'].includes(order.status) && <button className="secondary" disabled={busy}
              onClick={() => run(async () => { await setStatus(session, order, 'CANCELLED'); await list.reload() })}>Cancel order</button>}
          </div>
          <details><summary>Delivery area</summary><DeliveryMap order={order} /></details>
        </li>
      })}
    </ul>
    {!orders.length && <p className="panel-empty">{list.orders ? 'No orders for this restaurant yet.' : 'Loading orders…'}</p>}
  </section></div>
}

export function RiderWorkspace({ session }: { session: Session }) {
  const list = useOrders(session)
  const { busy, error, run } = useAction()
  const [location, setLocation] = useState<Point>()
  return <div className="layout">
    <div className="left"><RiderPresence session={session} onPoint={setLocation} />
      <section className="card">
        <div className="panel-title"><span className="badge-icon"><Bike size={19} /></span><div><h2>Delivery offers</h2>
          <p>Accept an offer within 30 seconds.</p></div></div>
        {(error || list.error) && <p className="error" role="alert">{error || list.error}</p>}
        {list.offers.length ? <ul className="role-rows">{list.offers.map(offer => <li key={offer.offer_id}>
          <OrderRef order={{ id: offer.order_id }} />
          <button className="secondary" disabled={busy} onClick={() => run(async () => {
            await request(`/api/riders/${session.id}/offers/${offer.offer_id}/accept`, 'POST', session.token)
            await list.reload()
          })}>Accept offer</button>
        </li>)}</ul> : <p className="panel-empty">No offers right now. Keep your location active.</p>}
      </section>
    </div>
    <section className="card">
      <h2>My deliveries</h2>
      {list.orders?.length ? <ul className="role-rows">{list.orders.map(order => <li key={order.id}>
        <div><OrderRef order={order} /><p>{formatStatus(order)}</p>
          {['READY', 'PICKED_UP'].includes(order.status) && <p>{order.restaurant} · {order.address}</p>}
        </div>
        {['READY', 'PICKED_UP'].includes(order.status) && <button className="secondary" disabled={busy} onClick={() =>
          run(async () => {
            await setStatus(session, order, order.status === 'READY' ? 'PICKED_UP' : 'DELIVERED')
            await list.reload()
          })}>{order.status === 'READY' ? 'Confirm pickup' : 'Mark delivered'}</button>}
        {['READY', 'PICKED_UP'].includes(order.status) && <div style={{ width: '100%' }}>
          <DeliveryMap order={order} rider={location} />
          <a className="link-button" target="_blank" rel="noreferrer" href={'https://www.google.com/maps/dir/?api=1&destination=' +
            (order.status === 'READY' ? order.pickupLat + ',' + order.pickupLng : order.delivery_lat + ',' + order.delivery_lng)}>
            Directions to {order.status === 'READY' ? 'pickup' : 'drop-off'}</a>
        </div>}
      </li>)}</ul> : <p className="panel-empty">{list.orders ? 'Accepted deliveries will appear here.' : 'Loading deliveries…'}</p>}
    </section>
  </div>
}

function RiderPresence({ session, onPoint }: { session: Session; onPoint: (point?: Point) => void }) {
  const [pin, setPin] = useState<Point>()
  const [point, setPoint] = useState<Point>()
  const [sharing, setSharing] = useState(false)
  const [status, setStatus] = useState('Paused')
  const [error, setError] = useState('')

  useEffect(() => {
    onPoint(point)
    if (!point) return
    let active = true
    async function send() {
      try {
        await ping(session, point!)
        if (active) { setStatus('Online'); setError('') }
      } catch (failure) {
        if (active) {
          setStatus('Location unavailable')
          setError(failure instanceof Error ? failure.message : 'Location update failed.')
        }
      }
    }
    void send()
    const timer = window.setInterval(send, 5000)
    return () => { active = false; window.clearInterval(timer) }
  }, [point, session])

  useEffect(() => {
    if (!sharing) return
    const watch = navigator.geolocation.watchPosition(({ coords }) => {
      setPin({ lat: coords.latitude, lng: coords.longitude })
      setPoint({ lat: coords.latitude, lng: coords.longitude })
    }, () => {
      setSharing(false)
      setPoint(undefined)
      setStatus('Paused')
      setError('Location was unavailable. Choose a point on the map.')
    }, { enableHighAccuracy: true, timeout: 10000 })
    return () => navigator.geolocation.clearWatch(watch)
  }, [sharing])

  function manual(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    setSharing(false)
    setPoint(pin)
  }

  return <section className="card">
    <div className="panel-title"><span className="badge-icon"><MapPin size={19} /></span><div><h2>Rider location</h2>
      <p role="status">{status}</p></div></div>
    <form className="role-form" onSubmit={manual}>
      <LocationPicker point={pin} choose={setPin} label="Rider" gps={false} />
      <button className="primary" disabled={!pin}>{point ? 'Update location' : 'Go online'}</button>
    </form>
    <div className="questions">
      {navigator.geolocation && <button disabled={sharing} onClick={() => setSharing(true)}>Go online with GPS</button>}
      {(point || sharing) && <button onClick={() => { setSharing(false); setPoint(undefined); setStatus('Paused') }}>Pause location</button>}
    </div>
    {error && <p role="alert" className="error">{error}</p>}
  </section>
}
