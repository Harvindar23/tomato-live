import { Bike, Flag, MapPin } from 'lucide-react'
import type { Point, Snapshot } from './api'

const clamp = (value: number) => Math.max(10, Math.min(90, value))

function position(point: Point, destination: Point) {
  const lonDelta = ((point.lng - destination.lng + 540) % 360) - 180
  return { left: `${clamp(55 + lonDelta * 1600)}%`, top: `${clamp(44 - (point.lat - destination.lat) * 1900)}%` }
}

export function RouteView({ snapshot, destination }: { snapshot?: Snapshot; destination: Point }) {
  const rider = snapshot?.rider
  return <div className="route" role="img" aria-label={rider
    ? `Rider location ${rider.lat.toFixed(5)}, ${rider.lng.toFixed(5)} and drop-off`
    : 'Schematic view of the drop-off position'}>
    <span className="route-mode"><MapPin size={13} /> Location schematic</span>
    <span className="north" aria-hidden="true">N <b>↑</b></span>
    <div className="district district-a" />
    <div className="district district-b" />
    <div className="pin dropoff" style={position(destination, destination)}><Flag size={17} /><span>Drop-off</span></div>
    {rider && <div className="pin rider" style={position(rider, destination)} data-testid="rider-position"
      data-position={`${rider.lat},${rider.lng}`}><Bike size={20} /><span>Rider</span></div>}
    {!rider && <span className="route-note">{snapshot?.status === 'DELIVERED' ? 'Delivery complete' : 'Waiting for a rider location'}</span>}
  </div>
}
