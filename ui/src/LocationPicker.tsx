import { suggestions } from './places'
import { useEffect, useState } from 'react'
import type { Point } from './api'
import { RouteView } from './RouteView'

type Props = { point?: Point; choose: (point: Point) => void; label: string; gps?: boolean; address?: boolean; invalidate?: () => void; initial?: string }

export function LocationPicker({ point, choose, label, gps = true, address, invalidate, initial }: Props) {
  const [text, setText] = useState(initial ?? '')
  const [searching, setSearching] = useState(false)
  const [message, setMessage] = useState('')
  const query = text.trim().toLowerCase()
  const [matches, setMatches] = useState<[string, number, number][]>([])
  const [loading, setLoading] = useState(false)

  useEffect(() => {
    if (!searching || query.length < 3) return
    let active = true
    setLoading(true)
    const timer = window.setTimeout(async () => {
      const result = await suggestions(query)
      if (!active) return
      setMatches(result.matches)
      setLoading(false)
      setMessage(result.offline ? 'Postal search unavailable. Use the map or GPS.' : '')
    }, 200)
    return () => { active = false; clearTimeout(timer) }
  }, [query, searching])

  function select(name: string, next: Point) {
    setSearching(false)
    if (!address || name === 'Current location' || !text.includes(',')) setText(name)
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
    <label>{address ? 'Delivery address' : label + ' area'}<input autoComplete="off" value={text}
      name={address ? 'address' : undefined} maxLength={200} required={address}
      placeholder="Search locality, landmark or PIN code"
      onChange={event => { setText(event.target.value); setMatches([]); setSearching(true); invalidate?.() }}
      onKeyDown={event => {
        if (event.key === 'Escape') setSearching(false)
        if (event.key === 'Enter') {
          event.preventDefault()
          if (searching && matches.length && query) select(matches[0][0], { lat: matches[0][1], lng: matches[0][2] })
        }
      }} /></label>
    {searching && query && <div className="suggestions">
      {matches.map(([name, lat, lng]) => <button key={name} type="button" onClick={() => select(name, { lat, lng })}>
        {name}</button>)}
      {query.length < 3 ? <small>Type at least three characters.</small> : loading ? <small>Searching…</small>
        : !matches.length && <small>Try a nearby locality, PIN code or tap the map.</small>}
    </div>}
    <small>Approximate areas from <a href="https://www.geonames.org/" target="_blank" rel="noreferrer">GeoNames</a> · <a href="https://creativecommons.org/licenses/by/4.0/">CC BY 4.0</a></small>
    {gps && navigator.geolocation && <button className="secondary" type="button" onClick={locate}>Use my location</button>}
    <small>{message || (point ? 'Pin selected. Tap to adjust the exact entrance.' : 'Choose an area or tap the map to set the pin.')}</small>
    <RouteView destination={point ?? { lat: 22.6, lng: 79.1 }} choose={choose} label={label}
      empty={!point} onPin={() => { setSearching(false); if (!address || !text.trim()) setText('Pinned location'); setMessage('') }} />
  </div>
}
