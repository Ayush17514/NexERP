export function BrandMark({
  size = 24,
  className = '',
}: {
  size?: number;
  className?: string;
}) {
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
        fill="currentColor"
      />
      {/* Left upper ledger slab */}
      <polygon
        points="3.47,7.93 11.26,12.43 11.26,16.18 3.47,11.68"
        fill="currentColor"
        fillOpacity="0.78"
      />
      {/* Left lower ledger slab */}
      <polygon
        points="3.47,13.18 11.26,17.68 11.26,21.43 3.47,16.93"
        fill="currentColor"
        fillOpacity="0.78"
      />
      {/* Right monolithic column plane */}
      <polygon
        points="12.74,12.43 20.53,7.93 20.53,16.93 12.74,21.43"
        fill="currentColor"
        fillOpacity="0.52"
      />
    </svg>
  );
}
