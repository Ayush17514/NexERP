export function BrandMark({
  size = 24,
  tone = 'light',
  className = '',
}: {
  size?: number;
  tone?: 'light' | 'dark';
  className?: string;
}) {
  const top = tone === 'dark' ? '#FFFFFF' : '#1B1B1B';
  const left = tone === 'dark' ? 'rgba(255,255,255,0.82)' : '#292929';
  const right = tone === 'dark' ? 'rgba(255,255,255,0.52)' : '#545454';

  return (
    <svg
      width={size}
      height={size}
      viewBox="0 0 24 24"
      fill="none"
      aria-hidden="true"
      className={`shrink-0 ${className}`.trim()}
    >
      {/* Top governance plane */}
      <polygon
        points="12,2.15 19.79,6.65 12,11.15 4.21,6.65"
        fill={top}
      />
      {/* Left upper ledger slab */}
      <polygon
        points="3.47,7.93 11.26,12.43 11.26,16.18 3.47,11.68"
        fill={left}
      />
      {/* Left lower ledger slab */}
      <polygon
        points="3.47,13.18 11.26,17.68 11.26,21.43 3.47,16.93"
        fill={left}
      />
      {/* Right monolithic column plane */}
      <polygon
        points="12.74,12.43 20.53,7.93 20.53,16.93 12.74,21.43"
        fill={right}
      />
    </svg>
  );
}

/**
 * Exact reference-matched NexERP horizontal lockup.
 * Proportions: cap height = 52.0% of cube height, horizontal gap = 28.8% of cube width,
 * cube center vertex aligned to optical cap midline.
 */
export function BrandLogo({
  height = 28,
  tone = 'light',
  className = '',
}: {
  height?: number;
  tone?: 'light' | 'dark';
  className?: string;
}) {
  const top = tone === 'dark' ? '#FFFFFF' : '#1B1B1B';
  const left = tone === 'dark' ? 'rgba(255,255,255,0.82)' : '#292929';
  const right = tone === 'dark' ? 'rgba(255,255,255,0.52)' : '#545454';
  const text = tone === 'dark' ? '#FFFFFF' : '#1C1C1C';
  const width = Math.round((height * 660) / 172);

  return (
    <svg
      width={width}
      height={height}
      viewBox="80 24 660 172"
      fill="none"
      role="img"
      aria-label="NexERP"
      className={`block shrink-0 ${className}`.trim()}
      style={{
        width: `${width}px`,
        height: `${height}px`,
        shapeRendering: 'geometricPrecision',
      }}
    >
      <g transform="translate(55.0, 11.42) scale(8.361)">
        <polygon points="12,2.15 19.79,6.65 12,11.15 4.21,6.65" fill={top} />
        <polygon points="3.47,7.93 11.26,12.43 11.26,16.18 3.47,11.68" fill={left} />
        <polygon points="3.47,13.18 11.26,17.68 11.26,21.43 3.47,16.93" fill={left} />
        <polygon points="12.74,12.43 20.53,7.93 20.53,16.93 12.74,21.43" fill={right} />
      </g>
      <text
        x="268.3"
        y="152"
        fontFamily="'Instrument Sans', 'Inter', system-ui, -apple-system, sans-serif"
        fontSize="118"
        fontWeight="600"
        fill={text}
        letterSpacing="0.4"
      >
        Ne<tspan dx="-3.2">x</tspan><tspan dx="-1.2">E</tspan><tspan dx="0.6">R</tspan><tspan dx="-0.6">P</tspan>
      </text>
    </svg>
  );
}
