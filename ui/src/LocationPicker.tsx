import { useState } from 'react'
import type { Point } from './api'
import { RouteView } from './RouteView'

const places: [string, number, number][] = [
  ['Connaught Place · Rajiv Chowk', 28.6328, 77.2197],
  ['India Gate', 28.6129, 77.2295],
  ['Central Secretariat', 28.6149, 77.2125],
  ['Janpath', 28.6255, 77.2191],
  ['New Delhi Railway Station', 28.6428, 77.2195],
  ['Khan Market', 28.6002, 77.227],
  ['Mandi House', 28.6259, 77.2343],
  ['Patel Chowk', 28.6233, 77.214],
  ['Shivaji Stadium', 28.6288, 77.2115],
  ['Karol Bagh', 28.644, 77.1885],
  ['Paharganj', 28.6447, 77.212],
  ['Chandni Chowk', 28.6505, 77.2303],
  ['Red Fort · Lal Qila', 28.6562, 77.241],
  ['Lodhi Garden', 28.5931, 77.2197],
  ['Lajpat Nagar', 28.57, 77.237],
  ['Hauz Khas', 28.5433, 77.2065],
  ['Saket', 28.5245, 77.2066],
  ['Nehru Place', 28.5492, 77.251],
  ['South Extension', 28.569, 77.219],
  ['Rajouri Garden', 28.649, 77.122],
  ['Dwarka Sector 21', 28.5523, 77.0583],
  ['Rohini West', 28.7148, 77.1154],
  ['Pitampura', 28.703, 77.132],
  ['Vasant Kunj', 28.52, 77.158],
  ['Akshardham', 28.613, 77.277],
]

type Props = { point?: Point; choose: (point: Point) => void; label: string; gps?: boolean }

export function LocationPicker({ point, choose, label, gps = true }: Props) {
  const [text, setText] = useState('')
  const [searching, setSearching] = useState(false)
  const [message, setMessage] = useState('')
  const query = text.trim().toLowerCase()
  const matches = places.filter(([name]) => name.toLowerCase().includes(query)).slice(0, 5)

  function select(name: string, next: Point) {
    setSearching(false)
    setText(name)
    setMessage('')
    choose(next)
  }

  function locate() {
    setMessage('Finding your location…')
    navigator.geolocation.getCurrentPosition(({ coords }) =>
      select('Current location', { lat: coords.latitude, lng: coords.longitude }),
      () => setMessage('Location unavailable. Search nearby or tap the map.'), { timeout: 10000 })
  }

  return <div className="picker">
    <label>{label} area<input autoComplete="off" value={text} placeholder="Search Delhi neighbourhoods or landmarks"
      onChange={event => { setText(event.target.value); setSearching(true) }}
      onKeyDown={event => {
        if (event.key === 'Escape') setSearching(false)
        if (event.key === 'Enter') {
          event.preventDefault()
          if (matches.length && query) select(matches[0][0], { lat: matches[0][1], lng: matches[0][2] })
        }
      }} /></label>
    {searching && query && <div className="suggestions">
      {matches.map(([name, lat, lng]) => <button key={name} type="button" onClick={() => select(name, { lat, lng })}>
        {name}</button>)}
      {!matches.length && <small>Try a nearby landmark or tap the map.</small>}
    </div>}
    {gps && navigator.geolocation && <button className="secondary" type="button" onClick={locate}>Use my location</button>}
    <small>{message || (point ? 'Pin selected. Tap to adjust the exact entrance.' : 'Choose an area or tap the map to set the pin.')}</small>
    <RouteView destination={point ?? { lat: 28.618, lng: 77.216 }} choose={choose} label={label}
      empty={!point} onPin={() => { setSearching(false); setText('Pinned location'); setMessage('') }} />
  </div>
}
