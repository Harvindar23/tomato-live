import type { Order } from './api'

export function formatStatus(order: Order) {
  if (order.status === 'READY' && order.rider_id) return 'Rider assigned'
  if (order.status === 'PLACED' && order.payment_status !== 'SUCCEEDED') return 'Awaiting payment'
  if (order.status === 'PLACED') return 'Paid · Waiting for restaurant'
  return order.status[0] + order.status.slice(1).toLowerCase().replaceAll('_', ' ')
}

export function OrderRef({ order }: { order: Pick<Order, 'id'> }) {
  return <code>#{order.id.slice(0, 8).toUpperCase()}</code>
}
