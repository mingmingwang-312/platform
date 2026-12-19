import { useRef, useState } from 'react'
import { mediaUrl } from '../config.js'

export default function ImageCarousel({ urls }) {
  const [index, setIndex] = useState(0)
  const ref = useRef()
  if (!urls?.length) return null
  const onScroll = () => {
    const el = ref.current
    setIndex(Math.round(el.scrollLeft / el.clientWidth))
  }
  return (
    <div className="carousel">
      <div className="carousel-track" ref={ref} onScroll={onScroll}>
        {urls.map((url) => (
          <img key={url} src={mediaUrl(url)} alt="" loading="lazy" draggable="false" />
        ))}
      </div>
      {urls.length > 1 && <span className="carousel-count">{index + 1} / {urls.length}</span>}
    </div>
  )
}
