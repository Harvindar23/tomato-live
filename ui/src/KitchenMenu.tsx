import { useEffect, useState } from 'react'
import type { FormEvent } from 'react'
import { request } from './api'
import type { Session } from './api'
import { useAction } from './useWorkspace'

export type Dish = { id: string; name: string; price: number; available: boolean }

export function KitchenMenu({ session }: { session: Session }) {
  const path = '/api/restaurants/' + session.id + '/menu'
  const [dishes, setDishes] = useState<Dish[]>([])
  const [editing, setEditing] = useState<Dish>()
  const { run, busy, error } = useAction()

  async function reload() {
    setDishes(await request<Dish[]>(path, 'GET', session.token))
  }

  useEffect(() => { void run(reload) }, [session])

  function save(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const form = event.currentTarget
    const data = new FormData(form)
    void run(async () => {
      await request(editing ? path + '/' + editing.id : path, editing ? 'PUT' : 'POST', session.token,
        { name: data.get('name'), price: Number(data.get('price')), available: editing?.available ?? true })
      form.reset()
      setEditing(undefined)
      await reload()
    })
  }

  function toggle(dish: Dish) {
    void run(async () => {
      await request(path + '/' + dish.id, 'PUT', session.token, { ...dish, available: !dish.available })
      await reload()
    })
  }

  return <section className="card">
    <h2>Your menu</h2>
    <form className="role-form" key={editing?.id ?? 'new'} onSubmit={save}>
      <label>Dish name<input name="name" required maxLength={80} defaultValue={editing?.name} /></label>
      <label>Price in rupees<input name="price" required type="number" min="1" max="100000" defaultValue={editing?.price} /></label>
      <button className="primary" disabled={busy}>{editing ? 'Save changes' : 'Add dish'}</button>
      {editing && <button className="secondary" type="button" onClick={() => setEditing(undefined)}>Cancel edit</button>}
    </form>
    {error && <p className="error" role="alert">{error}</p>}
    {!dishes.length && !busy && <p className="panel-empty">Add your first dish to start taking orders.</p>}
    {dishes.map(dish => <div className="dish" key={dish.id}>
      <strong>{dish.name}<small>₹{dish.price} · {dish.available ? 'Available' : 'Sold out'}</small></strong>
      <button className="secondary" disabled={busy || !!editing} onClick={() => setEditing(dish)}>Edit</button>
      <button className="secondary" disabled={busy || !!editing} onClick={() => toggle(dish)}>
        {dish.available ? 'Mark sold out' : 'Restock'}</button>
    </div>)}
  </section>
}
