import type { FormEvent } from 'react'
import { useEffect, useRef, useState } from 'react'
import { Bike, CircleHelp, Clock3, Package } from 'lucide-react'
import { request, setStatus } from './api'
import type { Order, Restaurant, Session, Support } from './api'
import { RouteView } from './RouteView'
import { useAction, useOrders, useTracking } from './useWorkspace'
import { formatStatus, OrderRef } from './OrderList'

export function CustomerWorkspace({ session }: { session: Session }) {
  const list = useOrders(session)
  const [selected, setSelected] = useState<string>()
  const order = list.orders?.find(item => item.id === selected) ?? list.orders?.[0]

  return <div className="layout">
    <div className="left">
      <OrderForm session={session} created={async id => { setSelected(id); await list.reload() }} />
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

function OrderForm({ session, created }: { session: Session; created: (id: string) => Promise<void> }) {
  const [restaurants, setRestaurants] = useState<Restaurant[]>()
  const [loadError, setLoadError] = useState('')
  const { busy, error, run } = useAction()
  const key = useRef(crypto.randomUUID())

  useEffect(() => {
    request<Restaurant[]>('/api/restaurants', 'GET', session.token).then(setRestaurants)
      .catch(failure => setLoadError(failure.message))
  }, [session])

  function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const form = new FormData(event.currentTarget)
    const payload = { restaurant_id: form.get('restaurant'), total: Number(form.get('total')),
      delivery_lat: Number(form.get('lat')), delivery_lng: Number(form.get('lng')) }
    void run(async () => {
      const order = await request<Order>('/api/orders', 'POST', session.token, payload, { 'Idempotency-Key': key.current })
      key.current = crypto.randomUUID()
      await created(order.id)
    })
  }

  return <section className="card">
    <div className="panel-title"><span className="badge-icon"><Package size={19} /></span><div><h2>Place an order</h2>
      <p>Choose a restaurant and enter the delivery details.</p></div></div>
    <form className="role-form" onSubmit={submit} onChange={() => { key.current = crypto.randomUUID() }}>
      <label>Restaurant<select name="restaurant" required defaultValue="">
        <option value="" disabled>{restaurants?.length ? 'Choose a restaurant' : 'No restaurant available'}</option>
        {restaurants?.map(restaurant => <option key={restaurant.id} value={restaurant.id}>{restaurant.name}</option>)}
      </select></label>
      <label>Quoted total (₹)<input name="total" type="number" min=".01" max="9999999999.99" step=".01" required defaultValue={session.demo ? 349 : undefined} /></label>
      <div className="form-row">
        <label>Delivery latitude<input name="lat" type="number" min="-90" max="90" step="any" required defaultValue={session.demo ? 28.6224 : undefined} /></label>
        <label>Delivery longitude<input name="lng" type="number" min="-180" max="180" step="any" required defaultValue={session.demo ? 77.2215 : undefined} /></label>
      </div>
      <button className="primary" disabled={busy || !restaurants?.length}>{busy ? 'Placing order…' : 'Place order'}</button>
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
      <RouteView snapshot={snapshot} destination={{ lat: order.delivery_lat, lng: order.delivery_lng }} />
      <div className="tracking-foot">
        <div><span><Package size={14} /> Order status</span><strong>{formatStatus(order)}</strong></div>
        <div><span><Clock3 size={14} /> Estimated arrival</span><strong data-testid="eta">{eta}</strong></div>
      </div>
      {order.status === 'PLACED' && <div className="questions">
        {order.payment_status !== 'SUCCEEDED' && session.mockPayments &&
          <button disabled={busy} onClick={() => run(async () => { await request(path + '/mock-payment', 'POST', session.token); await reload() })}>Pay with test checkout</button>}
        <button disabled={busy} onClick={() => run(async () => { await setStatus(session, order, 'CANCELLED'); await reload() })}>Cancel order</button>
      </div>}
      {order.status === 'PLACED' && order.payment_status !== 'SUCCEEDED' && !session.mockPayments &&
        <p className="panel-empty">Awaiting payment. Test checkout is disabled.</p>}
      {error && <p className="error" role="alert">{error}</p>}
    </section>
    <section className="card support">
      <div className="panel-title"><span className="badge-icon"><CircleHelp size={19} /></span><div><h2>Order support</h2>
        <p>Answers use the current order record.</p></div></div>
      <div className="questions">
        <button disabled={busy} onClick={() => ask('Where is my order?')}>Where is my order?</button>
        <button disabled={busy} onClick={() => ask('Why is my order late?')}>Why is it late?</button>
      </div>
      {support && <p className="answer" role="status">{support.answer}</p>}
    </section>
  </>
}
