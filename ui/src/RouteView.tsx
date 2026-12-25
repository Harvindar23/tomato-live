import { Bike, Flag, MapPin, Store } from 'lucide-react'
import type { Point, Snapshot } from './api'
import { dropoff, origin, pickup } from './api'

function position(point: Point) {
  return {
    left: `${20 + ((point.lng - origin.lng) / (dropoff.lng - origin.lng)) * 56}%`,
    top: `${74 - ((point.lat - origin.lat) / (dropoff.lat - origin.lat)) * 46}%`,
  }
}

export function RouteView({ snapshot }: { snapshot?: Snapshot }) {
  const rider = snapshot?.rider
  return <div className="route" role="img" aria-label={rider
    ? `Rider location ${rider.lat.toFixed(5)}, ${rider.lng.toFixed(5)} shown with pickup and drop-off`
    : 'Schematic view of the pickup and drop-off positions'}>
    <span className="route-mode"><MapPin size={13} /> Schematic · New Delhi</span>
    <span className="north" aria-hidden="true">N <b>↑</b></span>
    <div className="district district-a" />
    <div className="district district-b" />
    <span className="route-line" />
    <div className="pin pickup" style={position(pickup)}><Store size={18} /><span>Pickup</span></div>
    <div className="pin dropoff" style={position(dropoff)}><Flag size={17} /><span>Drop-off</span></div>
    {rider && <div className="pin rider" style={position(rider)} data-testid="rider-position"
      data-position={`${rider.lat},${rider.lng}`}><Bike size={20} /><span>Rider</span></div>}
    {!rider && <span className="route-note">{snapshot?.status === 'DELIVERED' ? 'Delivery complete' : 'Rider appears after assignment'}</span>}
  </div>
}
