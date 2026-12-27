import { DelayCheck } from './OrderChat'
import { useState } from 'react'
import type { FormEvent } from 'react'
import { LocationPicker } from './LocationPicker'
import type { Point, Session } from './api'
import { request } from './api'
import { OrderRef, formatStatus } from './OrderList'
import { useAction, useOrders } from './useWorkspace'

export function AdminWorkspace({ session }: { session: Session }) {
  const [pin, setPin] = useState<Point>()
  const list = useOrders(session)
  const [role, setRole] = useState('RESTAURANT')
  const [created, setCreated] = useState('')
  const { busy, error, run } = useAction()

  function provision(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const form = event.currentTarget
    const values = new FormData(form)
    const payload = { username: values.get('username'), name: values.get('name'), password: values.get('password'), role,
      ...(role === 'RIDER' ? { capacity: Number(values.get('capacity')) } :
        pin) }
    setCreated('')
    void run(async () => {
      await request('/api/admin/staff', 'POST', session.token, payload)
      setCreated(`Created ${payload.username}. They can sign in with the password you set.`)
      form.reset()
      setPin(undefined)
    })
  }

  return <div className="layout"><section className="card admin-card">
    <h2>Create a staff account</h2>
    <p className="panel-empty">Assign a restaurant or rider role.</p>
    <form className="role-form" onSubmit={provision}>
      <label>Role<select value={role} onChange={event => setRole(event.target.value)}><option value="RESTAURANT">Restaurant</option>
        <option value="RIDER">Rider</option></select></label>
      <label>Display name<input name="name" required maxLength={100} /></label>
      <label>Username<input name="username" required pattern="[A-Za-z0-9][A-Za-z0-9._\-]{2,63}" /></label>
      <label>Initial password<input name="password" type="password" required minLength={12} maxLength={72} autoComplete="new-password" /></label>
      {role === 'RIDER' ? <label>Capacity<input name="capacity" type="number" min="1" max="20" defaultValue="2" required /></label>
        : <LocationPicker point={pin} choose={setPin} label="Pickup" />}
      <button className="primary" disabled={busy || (role === 'RESTAURANT' && !pin)}>Create account</button>
    </form>
    {created && <p className="answer" role="status">{created}</p>}
    {error && <p className="error" role="alert">{error}</p>}
  </section>
    <section className="card">
      <h2>Delivery operations</h2>
      {list.error && <p role="alert">{list.error}</p>}
      {!list.orders?.length && <p className="panel-empty">No recent orders.</p>}
      <ul className="role-rows">{list.orders?.map(order => <li key={order.id}>
        <div><OrderRef order={order} /> · {order.restaurant}<p>{order.items} · ₹{order.total}</p></div>
        <strong>{order.status === 'READY' && !order.rider_id ? 'Awaiting rider' : formatStatus(order)}</strong>
        {!['CANCELLED', 'DELIVERED'].includes(order.status) &&
          <DelayCheck key={order.status + order.payment_status + order.rider_id} session={session} order={order} />}
      </li>)}</ul>
    </section>
  </div>
}
