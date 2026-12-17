import { useState } from 'react'
import { ChevronIcon } from './Icons.jsx'

export default function ImageCarousel({ urls, onDoubleClick }) {
  const [index, setIndex] = useState(0)
  if (!urls?.length) return null
  const many = urls.length > 1
  return (
    <div className="carousel" onDoubleClick={onDoubleClick}>
      <div className="carousel-track" style={{ transform: `translateX(-${index * 100}%)` }}>
        {urls.map((url) => (
          <img key={url} src={url} alt="" loading="lazy" draggable="false" />
        ))}
      </div>
      {many && index > 0 && (
        <button className="carousel-nav left" onClick={() => setIndex(index - 1)} aria-label="이전 사진">
          <ChevronIcon dir="left" width={18} height={18} />
        </button>
      )}
      {many && index < urls.length - 1 && (
        <button className="carousel-nav right" onClick={() => setIndex(index + 1)} aria-label="다음 사진">
          <ChevronIcon width={18} height={18} />
        </button>
      )}
      {many && (
        <div className="carousel-dots">
          {urls.map((url, i) => (
            <span key={url} className={i === index ? 'active' : ''} />
          ))}
        </div>
      )}
    </div>
  )
}
