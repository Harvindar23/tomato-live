import { useEffect, useRef, useState } from 'react'
import L from 'leaflet'
import 'leaflet/dist/leaflet.css'
import type { Order, Point } from './api'

type Props = { label?: string; empty?: boolean; onPin?: () => void; destination: Point; rider?: Point | null; order?: Order; choose?: (point: Point) => void }

function pin(layer: L.LayerGroup, point: Point, label: string, color: string) {
  const marker = L.circleMarker(point, { radius: 9, color: 'white', weight: 3, fillColor: color, fillOpacity: 1 })
  marker.addTo(layer).bindTooltip(label, { permanent: true, direction: label === 'Rider' ? 'bottom' : 'top' })
  return marker
}

export function RouteView({ destination, rider, order, choose, label, empty, onPin }: Props) {
  const pinCallback = useRef(onPin)
  pinCallback.current = onPin
  const container = useRef<HTMLDivElement>(null)
  const map = useRef<L.Map | null>(null)
  const [failed, setFailed] = useState(false)
  const [reset, setReset] = useState(0)
  const pickup = order?.pickupLat != null && order.pickupLng != null
    ? { lat: order.pickupLat, lng: order.pickupLng } : undefined
  const distance = rider && L.latLng(rider).distanceTo(destination)

  useEffect(() => {
    const view = L.map(container.current!, { scrollWheelZoom: false })
    map.current = view
    L.tileLayer('https://tile.openstreetmap.org/{z}/{x}/{y}.png', {
      maxZoom: 19, attribution: '&copy; <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a>',
    }).on('tileerror', () => setFailed(true)).on('tileload', () => setFailed(false)).addTo(view)
    if (choose) view.on('click', event => {
      pinCallback.current?.()
      choose({ lat: event.latlng.lat, lng: event.latlng.lng })
    })
    const observer = new ResizeObserver(() => view.invalidateSize())
    observer.observe(container.current!)
    return () => { observer.disconnect(); view.remove(); map.current = null }
  }, [choose])

  useEffect(() => {
    const view = map.current!
    const layer = L.layerGroup().addTo(view)
    const stops = [destination]
    if (!empty) pin(layer, destination, label ?? 'Drop-off', '#215a40')
    if (pickup) {
      stops.unshift(pickup)
      pin(layer, pickup, 'Pickup', '#283f79')
    }
    if (rider) {
      if (pickup && order?.status === 'PICKED_UP') stops.shift()
      stops.unshift(rider)
      const element = pin(layer, rider, 'Rider', '#c03524').getElement()
      element?.setAttribute('data-testid', 'rider-position')
      element?.setAttribute('data-position', rider.lat + ',' + rider.lng)
    }
    if (stops.length > 1) L.polyline(stops, { color: '#923528', dashArray: '5 7', weight: 2 }).addTo(layer).bringToBack()
    if (choose) {
      view.setView(destination, empty ? 12 : Math.max(view.getZoom() || 0, 16), { animate: false })
    } else {
      view.fitBounds(L.latLngBounds(stops), { padding: [46, 60], maxZoom: 16, animate: false })
    }
    return () => { layer.remove() }
  }, [destination.lat, destination.lng, pickup?.lat, pickup?.lng, rider?.lat, rider?.lng, order?.status, choose, reset, label, empty])

  return <>
    <div ref={container} className="street-map" role="region" aria-label="Delivery map" />
    {failed && <p>Street map unavailable. You can still follow order updates.</p>}
    {!choose && <div className="map-caption">
      <small>{distance == null ? 'Pickup and drop-off' : (distance / 1000).toFixed(2) + ' km to drop-off'} · Straight line</small>
      <button className="link-button" type="button" onClick={() => setReset(n => n + 1)}>Recenter</button>
    </div>}
  </>
}

export function DeliveryMap({ order, rider }: { order: Order; rider?: Point | null }) {
  return <RouteView order={order} rider={rider} destination={{ lat: order.delivery_lat, lng: order.delivery_lng }} />
}
