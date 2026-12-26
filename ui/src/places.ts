type Place = [string, number, number]

const places: [string, number, number][] = [
  ['Kodichikkanahalli, Bengaluru', 12.8967, 77.61243],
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

let directory: Promise<Place[]> | undefined

async function loadDirectory(): Promise<Place[]> {
  const response = await fetch('/demo/india.tsv.gz')
  if (!response.ok) throw new Error('Directory unavailable')
  const bytes = await response.arrayBuffer()
  const blob = new Blob([bytes])
  const data = new Uint8Array(bytes)[0] === 31
    ? await new Response(blob.stream().pipeThrough(new DecompressionStream('gzip'))).text()
    : await blob.text()
  return data.split('\n').map(line => {
    const [label, lat, lng] = line.split('\t')
    return [label, Number(lat), Number(lng)]
  })
}

function normalize(value: string) {
  return value.toLowerCase().replace('kodichikkanalli', 'kodichikkanahalli').replace('bengaluru', 'bangalore')
}

export async function suggestions(text: string) {
  let offline = false
  directory ??= loadDirectory()
  const entries = await directory.catch(() => {
    directory = undefined
    offline = true
    return []
  })
  const query = normalize(text.trim())
  const parts = query.split(',').map(part => part.trim()).filter(part => part.length >= 3).reverse()
  const matches = new Map<string, Place>()
  for (const term of new Set([query, ...parts])) {
    for (const place of places) {
      if (normalize(place[0]).includes(term)) matches.set(place[0], place)
    }
    const secondary: Place[] = []
    for (const place of entries) {
      const name = normalize(place[0])
      if (name.startsWith(term) || name.endsWith(' ' + term)) matches.set(place[0], place)
      else if (secondary.length < 6 && name.includes(term)) secondary.push(place)
      if (matches.size >= 6) break
    }
    if (matches.size < 6) secondary.forEach(place => matches.set(place[0], place))
    if (matches.size) break
  }
  return { matches: Array.from(matches.values()).slice(0, 6), offline }
}
