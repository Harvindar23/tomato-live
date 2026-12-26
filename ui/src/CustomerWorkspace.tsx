import type { Dish } from './KitchenMenu'
import { LocationPicker } from './LocationPicker'
import type { Point } from './api'
import type { FormEvent } from 'react'
import { useEffect, useRef, useState } from 'react'
import { Bike, CircleHelp, Clock3, Package } from 'lucide-react'
import { request, setStatus } from './api'
import type { Order, Restaurant, Session, Support } from './api'
import { DeliveryMap } from './RouteView'
import { useAction, useOrders, useTracking } from './useWorkspace'
import { formatStatus, OrderRef } from './OrderList'

export function CustomerWorkspace({ session }: { session: Session }) {
  const storageKey = 'tomato.delivery.' + session.id
  const [destination, setDestination] = useState(() => savedAddress(storageKey))
  const [editing, setEditing] = useState(!destination)
  const list = useOrders(session)
  const [selected, setSelected] = useState<string>()
  const order = list.orders?.find(item => item.id === selected) ?? list.orders?.[0]

  if (editing || !destination) {
    return <AddressForm previous={destination} cancel={() => setEditing(false)} save={next => {
      localStorage.setItem(storageKey, JSON.stringify(next))
      setDestination(next)
      setEditing(false)
    }} />
  }

  return <div className="layout">
    <div className="left">
      <section className="card"><h2>Delivering to</h2><p className="receipt">{destination.address}</p>
        <button className="link-button" onClick={() => setEditing(true)}>Change address</button>
      </section>
      <OrderForm point={destination} session={session} created={async id => { setSelected(id); await list.reload() }} />
      <section className="card">
        <h2>My orders</h2>
        {list.error && <p className="error" role="alert">{list.error}</p>}
        {list.orders?.length ? <ul className="order-selector">{list.orders.map(item =>
          <li key={item.id}><button className="secondary" aria-pressed={order?.id === item.id} onClick={() => setSelected(item.id)}>
            <OrderRef order={item} /> <span>{formatStatus(item)}</span>
          </button></li>)}</ul> : <p className="panel-empty">{list.orders ? 'Your orders will appear here.' : 'Loading orders…'}</p>}
      </section>
    </div>
    <div className="right">{order
      ? <CustomerOrder key={order.id} session={session} order={order} reload={list.reload} />
      : <section className="card"><h2>Live tracking</h2><p className="panel-empty">Place an order to follow its delivery here.</p></section>}
    </div>
  </div>
}



type Destination = Point & { address: string }

function savedAddress(key: string): Destination | undefined {
  try {
    const saved = JSON.parse(localStorage.getItem(key) ?? 'null')
    if (typeof saved?.address === 'string' && Number.isFinite(saved.lat) && Number.isFinite(saved.lng)) return saved
  } catch {
    return undefined
  }
}

function AddressForm({ previous, save, cancel }: {
  previous?: Destination; save: (destination: Destination) => void; cancel: () => void
}) {
  const [pin, setPin] = useState<Point | undefined>(previous)
  const [error, setError] = useState('')

  function confirm(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const fields = new FormData(event.currentTarget)
    const address = [fields.get('details'), fields.get('address')].map(value => String(value).trim()).filter(Boolean).join(', ')
    if (!pin || !address || address.length > 200) {
      setError('Enter an address of up to 200 characters and confirm the map pin.')
      return
    }
    save({ lat: pin.lat, lng: pin.lng, address })
  }

  return <section className="card address-card">
    <h2>Where should we deliver?</h2>
    <p className="panel-empty">Choose a suggestion or tap the map to find restaurants within 7 km.</p>
    <form className="role-form" onSubmit={confirm}>
      <LocationPicker address initial={previous?.address} point={pin} choose={setPin}
        invalidate={() => setPin(undefined)} label="Drop-off" />
      <label>Flat, building or entrance<input name="details" placeholder="Optional delivery details" maxLength={100} /></label>
      {error && <p className="error" role="alert">{error}</p>}
      <button className="primary" disabled={!pin}>Save and find restaurants</button>
      {previous && <button type="button" className="secondary" onClick={cancel}>Keep saved address</button>}
    </form>
  </section>
}

function OrderForm({ session, point, created }: { session: Session; point: Destination; created: (id: string) => Promise<void> }) {
  const [menu, setMenu] = useState<Dish[]>([])
  const [cart, setCart] = useState<Record<string, number>>({})

  const [restaurant, select] = useState('')
  const [revision, refresh] = useState(0)
  const [loading, setLoading] = useState(false)
  const total = menu.reduce((sum, dish) => sum + dish.price * (cart[dish.id] ?? 0), 0)
  const [restaurants, setRestaurants] = useState<Restaurant[]>()
  const [loadError, setLoadError] = useState('')
  const { busy, error, run } = useAction()
  const key = useRef(crypto.randomUUID())

  useEffect(() => {
    request<Restaurant[]>('/api/restaurants/nearby', 'POST', session.token, { lat: point.lat, lng: point.lng }).then(setRestaurants)
      .catch(failure => setLoadError(failure.message))
  }, [session, point])

  useEffect(() => {
    if (!restaurant) return
    let active = true
    setLoading(true)
    setLoadError('')
    request<Dish[]>('/api/restaurants/' + restaurant + '/menu', 'GET', session.token)
      .then(next => { if (active) setMenu(next) })
      .catch(failure => { if (active) setLoadError(failure.message) })
      .finally(() => { if (active) setLoading(false) })
    return () => { active = false }
  }, [restaurant, revision, session])

  useEffect(() => { key.current = crypto.randomUUID() }, [point, cart])

  function adjust(id: string, step: number) {
    const next = { ...cart, [id]: (cart[id] ?? 0) + step }
    if (!next[id]) delete next[id]
    setCart(next)
  }

  function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const form = new FormData(event.currentTarget)
    const payload = { restaurant_id: form.get('restaurant'), total, items: cart,
      address: point.address, delivery_lat: point.lat, delivery_lng: point.lng }
    void run(async () => {
      const order = await request<Order>('/api/orders', 'POST', session.token, payload, { 'Idempotency-Key': key.current })
      key.current = crypto.randomUUID()
      setCart({})
      await created(order.id)
      document.querySelector('.tracking')?.scrollIntoView({ behavior: 'smooth' })
    })
  }

  return <section className="card">
    <div className="panel-title"><span className="badge-icon"><Package size={19} /></span><div><h2>Place an order</h2>
      <p>Restaurants within 7 km, nearest first.</p></div></div>
    <form className="role-form" onSubmit={submit} onChange={() => { key.current = crypto.randomUUID() }}>
      <label>Restaurant<select name="restaurant" required value={restaurant} disabled={busy} onChange={event => {
        select(event.target.value)
        setCart({})
        setMenu([])
      }}>
        <option value="" disabled>{restaurants?.length ? 'Choose a restaurant' : 'No restaurant available'}</option>
        {restaurants?.map(restaurant => <option key={restaurant.id} value={restaurant.id}>{restaurant.name}</option>)}
      </select></label>
      {restaurants?.length === 0 && <p>No restaurants deliver here yet. Try a different address.</p>}
      {restaurant && <button className="link-button" type="button" disabled={loading || busy} onClick={() => {
        setCart({})
        setMenu([])
        refresh(n => n + 1)
      }}>Refresh menu and clear basket</button>}
      {loading && <small>Loading menu…</small>}
      {restaurant && !loading && !loadError && !menu.length && <small>No dishes available right now.</small>}
      {menu.map(dish => <div className="dish" key={dish.id}>
        <strong>{dish.name}<small>₹{dish.price}</small></strong>
        <button type="button" className="secondary" disabled={!cart[dish.id] || busy}
          aria-label={'Remove ' + dish.name} onClick={() => adjust(dish.id, -1)}>−</button>
        <span>{cart[dish.id] ?? 0}</span>
        <button type="button" className="secondary" disabled={cart[dish.id] === 20 || busy}
          aria-label={'Add ' + dish.name} onClick={() => adjust(dish.id, 1)}>+</button>
      </div>)}
      <button className="primary" disabled={busy || !total}>
        {busy ? 'Placing order…' : 'Place order'} <span>₹{total}</span>
      </button>
    </form>
    {(error || loadError) && <p className="error" role="alert">{error || loadError}</p>}
  </section>
}

function CustomerOrder({ session, order, reload }: { session: Session; order: Order; reload: () => Promise<void> }) {
  const [support, setSupport] = useState<Support>()
  const { snapshot, connection } = useTracking(order.id, session)
  const { busy, error, run } = useAction()
  const etaSeconds = snapshot?.eta_seconds
  const eta = etaSeconds == null ? '—' : etaSeconds === 0 ? 'Arrived' : `${Math.ceil(etaSeconds / 60)} min`
  const path = `/api/orders/${order.id}`

  function ask(question: string) {
    void run(async () => setSupport(await request<Support>('/api/support/ask', 'POST', session.token, {
      order_id: order.id, question,
    })))
  }

  return <>
    <section className="card tracking">
      <div className="panel-title"><span className="badge-icon"><Bike size={20} /></span>
        <div><h2>Live tracking</h2><p><OrderRef order={order} /></p></div>
        <span className={`stream ${connection === 'Live' ? 'online' : ''}`} role="status"><span />{connection}</span>
      </div>
      <div className="receipt"><strong>{order.restaurant} · ₹{order.total.toFixed(2)}</strong>
        <p>{order.items}</p><p>{order.address}</p></div>
      <DeliveryMap order={order} rider={snapshot?.rider} />
      <div className="tracking-foot">
        <div><span><Package size={14} /> Order status</span><strong>{formatStatus(order)}</strong></div>
        <div><span><Clock3 size={14} /> Estimated arrival</span><strong data-testid="eta">{eta}</strong></div>
      </div>
      {order.status === 'PLACED' && <div className="questions">
        {order.payment_status !== 'SUCCEEDED' && session.mockPayments &&
          <button disabled={busy} onClick={() => run(async () => { await request(path + '/mock-payment', 'POST', session.token); await reload() })}>Simulate payment · ₹{order.total}</button>}
        <button disabled={busy} onClick={() => run(async () => { await setStatus(session, order, 'CANCELLED'); await reload() })}>Cancel order</button>
      </div>}
      {order.status === 'PLACED' && order.payment_status !== 'SUCCEEDED' && !session.mockPayments &&
        <p className="panel-empty">Checkout is currently unavailable. No money has been taken.</p>}
      {error && <p className="error" role="alert">{error}</p>}
    </section>
    <section className="card support">
      <div className="panel-title"><span className="badge-icon"><CircleHelp size={19} /></span><div><h2>Order support</h2>
        <p>Get an update on this delivery.</p></div></div>
      <div className="questions">
        <button disabled={busy} onClick={() => ask('Where is my order?')}>Where is my order?</button>
        <button disabled={busy} onClick={() => ask('Why is my order late?')}>Why is it late?</button>
      </div>
      {support && <p className="answer" role="status">{support.answer}</p>}
    </section>
  </>
}
