/**
 * NexERP Editorial Blueprint Graphics
 * Swiss architectural ink-on-paper schematics in pure inline SVG.
 * Palette: #F8F7F4 warm paper, #FFFFFF surface, #111315 deep ink,
 *          #E5E2DC / #D4D0C7 hairlines, #0F4C3A evergreen accent.
 */

export function BlueprintCornerMarks({
  size = 10,
  offset = -6,
  className = '',
}: {
  size?: number;
  offset?: number;
  className?: string;
}) {
  const s = `${size}px`;
  const o = `${offset}px`;
  return (
    <div
      aria-hidden="true"
      className={`pointer-events-none absolute inset-0 z-20 ${className}`.trim()}
    >
      {/* Top-left */}
      <span
        style={{ top: o, left: o, width: s, height: s }}
        className="absolute border-l border-t border-[#111315]/30"
      />
      {/* Top-right */}
      <span
        style={{ top: o, right: o, width: s, height: s }}
        className="absolute border-r border-t border-[#111315]/30"
      />
      {/* Bottom-left */}
      <span
        style={{ bottom: o, left: o, width: s, height: s }}
        className="absolute border-b border-l border-[#111315]/30"
      />
      {/* Bottom-right */}
      <span
        style={{ bottom: o, right: o, width: s, height: s }}
        className="absolute border-b border-r border-[#111315]/30"
      />
    </div>
  );
}

export function RuleDivider({
  index,
  label,
  className = '',
}: {
  index: string;
  label: string;
  className?: string;
}) {
  return (
    <div
      className={`mx-auto flex max-w-7xl items-center gap-4 px-5 sm:px-8 ${className}`.trim()}
      aria-hidden="true"
    >
      <div className="flex shrink-0 items-center gap-2 font-mono text-[10px] uppercase tracking-[0.16em] text-[#6B7076]">
        <span className="font-semibold text-[#0F4C3A]">{index}</span>
        <span className="inline-block h-2.5 w-px bg-[#D4D0C7]" />
        <span>{label}</span>
      </div>
      <div className="h-px flex-1 bg-[#E5E2DC]" />
      <svg width="28" height="7" viewBox="0 0 28 7" fill="none" className="shrink-0 text-[#111315]/25">
        <line x1="0" y1="3.5" x2="28" y2="3.5" stroke="currentColor" strokeWidth="1" />
        <line x1="6" y1="0" x2="6" y2="7" stroke="currentColor" strokeWidth="1" />
        <line x1="16" y1="1.5" x2="16" y2="5.5" stroke="currentColor" strokeWidth="1" />
        <line x1="27.5" y1="0" x2="27.5" y2="7" stroke="currentColor" strokeWidth="1" />
      </svg>
    </div>
  );
}

export function HeroAmbientGeometry() {
  return (
    <svg
      aria-hidden="true"
      viewBox="0 0 1200 680"
      fill="none"
      preserveAspectRatio="xMaxYMid slice"
      className="pointer-events-none absolute inset-0 h-full w-full"
    >
      <g strokeLinecap="square">
        {/* Concentric drafting arcs anchored to the right-column ledger preview */}
        <circle cx="840" cy="316" r="196" stroke="#111315" strokeWidth="0.75" strokeOpacity="0.09" />
        <circle
          cx="840"
          cy="316"
          r="298"
          stroke="#0F4C3A"
          strokeWidth="0.75"
          strokeOpacity="0.11"
          strokeDasharray="3 6"
        />
        <circle cx="840" cy="316" r="416" stroke="#111315" strokeWidth="0.75" strokeOpacity="0.065" />
        <circle
          cx="840"
          cy="316"
          r="548"
          stroke="#111315"
          strokeWidth="0.75"
          strokeOpacity="0.055"
          strokeDasharray="2 10"
        />

        {/* Orthogonal datum hairlines */}
        <line x1="840" y1="0" x2="840" y2="680" stroke="#111315" strokeWidth="0.75" strokeOpacity="0.065" />
        <line x1="0" y1="316" x2="1200" y2="316" stroke="#111315" strokeWidth="0.75" strokeOpacity="0.06" />

        {/* Subtle 30-degree isometric guide rays echoing BrandMark */}
        <line
          x1="840"
          y1="316"
          x2="1200"
          y2="108"
          stroke="#0F4C3A"
          strokeWidth="0.75"
          strokeOpacity="0.09"
          strokeDasharray="4 8"
        />
        <line
          x1="840"
          y1="316"
          x2="440"
          y2="547"
          stroke="#111315"
          strokeWidth="0.75"
          strokeOpacity="0.06"
          strokeDasharray="4 8"
        />

        {/* Compass tick marks on r=298 ring */}
        <g stroke="#0F4C3A" strokeWidth="1" strokeOpacity="0.14">
          <line x1="840" y1="10" x2="840" y2="26" />
          <line x1="840" y1="606" x2="840" y2="622" />
          <line x1="534" y1="316" x2="550" y2="316" />
          <line x1="1130" y1="316" x2="1146" y2="316" />
        </g>

        {/* Registration crosshairs */}
        <g stroke="#111315" strokeOpacity="0.11" strokeWidth="1">
          <path d="M56 48H72M64 40V56" />
          <path d="M1128 48H1144M1136 40V56" />
          <path d="M56 616H72M64 608V624" />
          <path d="M1128 616H1144M1136 608V624" />
        </g>

        {/* Lower architectural ruler ticks */}
        <g stroke="#111315" strokeOpacity="0.08" strokeWidth="0.75">
          {Array.from({ length: 19 }).map((_, i) => {
            const x = 120 + i * 54;
            const h = i % 3 === 0 ? 10 : 5;
            return <line key={x} x1={x} y1={658 - h} x2={x} y2={658} />;
          })}
        </g>
      </g>
    </svg>
  );
}

const STATE_NODES = [
  {
    code: 'DRAFT',
    tag: 'MUTABLE',
    sub: 'EDIT · VALIDATE',
    x: 28,
    w: 150,
    accent: false,
    edgeLabel: 'SUBMIT',
  },
  {
    code: 'APPROVED',
    tag: 'SIGNED OFF',
    sub: 'RBAC GATE · LOG',
    x: 244,
    w: 156,
    accent: false,
    edgeLabel: 'LOCK TX',
  },
  {
    code: 'RESERVED',
    tag: 'OPTIMISTIC LOCK',
    sub: 'row_ver n → n+1',
    x: 472,
    w: 184,
    accent: true,
    edgeLabel: 'ATOMIC POST',
  },
  {
    code: 'COMMITTED',
    tag: 'IMMUTABLE',
    sub: 'GAPLESS SEQ · AUDIT',
    x: 736,
    w: 196,
    accent: false,
    edgeLabel: null,
  },
] as const;

export function OperationalFlowDiagram() {
  const nodeY = 44;
  const nodeH = 74;
  const midY = nodeY + nodeH / 2;

  return (
    <div className="relative">
      <BlueprintCornerMarks size={10} offset={-6} />
      <div className="overflow-hidden rounded-lg border border-[#D4D0C7] bg-white p-4 shadow-[0_14px_38px_-24px_rgba(17,19,21,0.12)] sm:p-6">
        <div className="mb-3 flex flex-wrap items-center justify-between gap-2 border-b border-[#E5E2DC] pb-2.5 font-mono text-[10px] uppercase tracking-[0.14em] text-[#6B7076]">
          <span className="font-medium text-[#111315]">
            FIG 03.1 · Transaction State Machine &amp; Lock Boundary
          </span>
          <span className="text-[#0F4C3A]">ATOMIC COMMIT · ROLLBACK ON CONFLICT</span>
        </div>

        <div className="overflow-x-auto">
          <svg
            viewBox="0 0 960 194"
            fill="none"
            role="img"
            aria-label="Technical state machine diagram showing Draft to Approved to Reserved inside a lock boundary to Committed, with a dashed rollback return path on version conflict"
            className="h-auto w-full min-w-[700px]"
          >
            {/* Transaction / Lock Boundary Envelope around APPROVED → COMMITTED */}
            <rect
              x="456"
              y="22"
              width="216"
              height="112"
              rx="4"
              fill="#E7F1ED"
              fillOpacity="0.6"
              stroke="#0F4C3A"
              strokeOpacity="0.45"
              strokeWidth="1"
              strokeDasharray="4 3"
            />
            <text
              x="564"
              y="36"
              textAnchor="middle"
              fill="#0F4C3A"
              fontSize="8"
              fontWeight="600"
              fontFamily="'JetBrains Mono', monospace"
              letterSpacing="0.12em"
            >
              TX LOCK BOUNDARY
            </text>

            {/* Forward transition arrows */}
            {STATE_NODES.slice(0, -1).map((node, i) => {
              const startX = node.x + node.w;
              const endX = STATE_NODES[i + 1].x;
              const centerX = (startX + endX) / 2;
              const isAtomic = i === 2;
              return (
                <g key={node.code}>
                  <line
                    x1={startX + 3}
                    y1={midY}
                    x2={endX - 6}
                    y2={midY}
                    stroke={isAtomic ? '#0F4C3A' : '#111315'}
                    strokeOpacity={isAtomic ? 0.9 : 0.45}
                    strokeWidth={isAtomic ? 1.25 : 1}
                  />
                  <circle cx={startX} cy={midY} r="2.2" fill={isAtomic ? '#0F4C3A' : '#111315'} />
                  <path
                    d={`M${endX - 9} ${midY - 3.5}L${endX - 3} ${midY}L${endX - 9} ${midY + 3.5}`}
                    stroke={isAtomic ? '#0F4C3A' : '#111315'}
                    strokeWidth="1.25"
                    strokeLinecap="square"
                    strokeLinejoin="miter"
                  />
                  <text
                    x={centerX}
                    y={midY - 12}
                    textAnchor="middle"
                    fill={isAtomic ? '#0F4C3A' : '#4B5056'}
                    fontSize="8"
                    fontWeight="500"
                    fontFamily="'JetBrains Mono', monospace"
                    letterSpacing="0.08em"
                  >
                    {node.edgeLabel}
                  </text>
                </g>
              );
            })}

            {/* State Nodes */}
            {STATE_NODES.map((node, idx) => (
              <g key={node.code} transform={`translate(${node.x}, ${nodeY})`}>
                <rect
                  x="0"
                  y="0"
                  width={node.w}
                  height={nodeH}
                  rx="4"
                  fill={idx === 3 ? '#111315' : '#FFFFFF'}
                  stroke={node.accent ? '#0F4C3A' : idx === 3 ? '#111315' : '#D4D0C7'}
                  strokeWidth={node.accent ? 1.25 : 1}
                />
                {/* Top hairline band */}
                <line
                  x1="0"
                  y1="22"
                  x2={node.w}
                  y2="22"
                  stroke={idx === 3 ? '#272A2E' : '#E5E2DC'}
                  strokeWidth="1"
                />
                {/* Tag */}
                <text
                  x="11"
                  y="14.5"
                  fill={idx === 3 ? '#7EC4AC' : node.accent ? '#0F4C3A' : '#6B7076'}
                  fontSize="8"
                  fontWeight="500"
                  fontFamily="'JetBrains Mono', monospace"
                  letterSpacing="0.1em"
                >
                  {node.tag}
                </text>

                {/* Status square / lock icon */}
                {node.accent ? (
                  <g transform={`translate(${node.w - 20}, 6.5)`} stroke="#0F4C3A" strokeWidth="1.1">
                    <rect x="0.5" y="4.5" width="7" height="5.2" rx="0.8" />
                    <path d="M2 4.5V3.1A2 2 0 0 1 6 3.1V4.5" />
                  </g>
                ) : (
                  <rect
                    x={node.w - 17}
                    y="8"
                    width="6"
                    height="6"
                    rx="1"
                    fill={idx === 3 ? '#7EC4AC' : 'none'}
                    stroke={idx === 3 ? '#7EC4AC' : '#A8ADB3'}
                    strokeWidth="1"
                  />
                )}

                {/* State title */}
                <text
                  x="11"
                  y="44"
                  fill={idx === 3 ? '#FFFFFF' : '#111315'}
                  fontSize="13.5"
                  fontWeight="600"
                  fontFamily="'Instrument Sans', 'Inter', sans-serif"
                  letterSpacing="-0.01em"
                >
                  {node.code}
                </text>

                {/* Sub-annotation */}
                <text
                  x="11"
                  y="60"
                  fill={idx === 3 ? '#C7CCD2' : '#6B7076'}
                  fontSize="8.5"
                  fontFamily="'JetBrains Mono', monospace"
                  letterSpacing="0.06em"
                >
                  {node.sub}
                </text>
              </g>
            ))}

            {/* Dashed Rollback Return Path (RESERVED -> APPROVED on version conflict) */}
            <path
              d="M564 118 V158 H322 V124"
              fill="none"
              stroke="#8C2323"
              strokeOpacity="0.65"
              strokeWidth="1"
              strokeDasharray="4 3"
            />
            <circle cx="564" cy="118" r="2" fill="#8C2323" fillOpacity="0.8" />
            <path
              d="M318.5 127L322 120.5L325.5 127"
              stroke="#8C2323"
              strokeOpacity="0.8"
              strokeWidth="1.2"
              strokeLinecap="square"
            />
            <rect
              x="376"
              y="148"
              width="134"
              height="18"
              rx="2"
              fill="#F9ECEC"
              stroke="#E6C5C5"
              strokeWidth="1"
            />
            <text
              x="443"
              y="160"
              textAnchor="middle"
              fill="#8C2323"
              fontSize="7.8"
              fontWeight="500"
              fontFamily="'JetBrains Mono', monospace"
              letterSpacing="0.08em"
            >
              ROLLBACK · 409 CONFLICT
            </text>

            {/* Bottom architectural ruler */}
            <line x1="12" y1="184" x2="948" y2="184" stroke="#E5E2DC" strokeWidth="1" />
            {Array.from({ length: 25 }).map((_, i) => {
              const x = 12 + i * 39;
              const tall = i % 4 === 0;
              return (
                <line
                  key={x}
                  x1={x}
                  y1={tall ? 178 : 181}
                  x2={x}
                  y2={184}
                  stroke="#111315"
                  strokeOpacity={tall ? 0.28 : 0.12}
                  strokeWidth="1"
                />
              );
            })}
          </svg>
        </div>
      </div>
    </div>
  );
}

const TENANT_LANES = [
  {
    id: 'TENANT A',
    slug: 'acme-corp',
    x: 24,
    entities: ['USERS', 'STOCK', 'ORDERS', 'INVOICES'],
  },
  {
    id: 'TENANT B',
    slug: 'northstar-ind',
    x: 360,
    entities: ['USERS', 'STOCK', 'ORDERS', 'INVOICES'],
  },
  {
    id: 'TENANT C',
    slug: 'kalyani-ops',
    x: 696,
    entities: ['USERS', 'STOCK', 'ORDERS', 'INVOICES'],
  },
] as const;

export function TenantIsolationDiagram() {
  const laneW = 240;
  const laneY = 26;
  const laneH = 166;

  return (
    <div className="relative">
      <BlueprintCornerMarks size={10} offset={-6} />
      <div className="overflow-hidden rounded-lg border border-[#D4D0C7] bg-white p-4 shadow-[0_14px_38px_-24px_rgba(17,19,21,0.12)] sm:p-6">
        <div className="mb-3 flex flex-wrap items-center justify-between gap-2 border-b border-[#E5E2DC] pb-2.5 font-mono text-[10px] uppercase tracking-[0.14em] text-[#6B7076]">
          <span className="font-medium text-[#111315]">
            FIG 04.1 · Multi-Tenant Isolation Schematic
          </span>
          <span className="text-[#0F4C3A]">COMPOSITE KEYS · ZERO CROSS-TENANT JOINS</span>
        </div>

        <div className="overflow-x-auto">
          <svg
            viewBox="0 0 960 302"
            fill="none"
            role="img"
            aria-label="Architectural diagram showing three isolated tenant lanes with dashed boundary walls and composite (tenant_id, id) key markers converging into a shared PostgreSQL core layer"
            className="h-auto w-full min-w-[700px]"
          >
            {/* Widened dashed isolation walls between lanes */}
            {[312, 648].map((wallX) => (
              <g key={wallX}>
                <line
                  x1={wallX}
                  y1="14"
                  x2={wallX}
                  y2="206"
                  stroke="#111315"
                  strokeOpacity="0.22"
                  strokeWidth="1"
                  strokeDasharray="4 4"
                />
                {/* Cross-join forbidden marker with clean breathing room */}
                <g transform={`translate(${wallX}, 109)`}>
                  <circle r="10" fill="#F8F7F4" stroke="#111315" strokeOpacity="0.3" strokeWidth="1" />
                  <path
                    d="M-3 -3L3 3M3 -3L-3 3"
                    stroke="#8C2323"
                    strokeOpacity="0.8"
                    strokeWidth="1.2"
                    strokeLinecap="square"
                  />
                </g>
                <rect x={wallX - 18} y="125" width="36" height="12" rx="2" fill="#FFFFFF" />
                <text
                  x={wallX}
                  y="133.5"
                  textAnchor="middle"
                  fill="#6B7076"
                  fontSize="7"
                  fontWeight="500"
                  fontFamily="'JetBrains Mono', monospace"
                  letterSpacing="0.1em"
                >
                  DENY
                </text>
              </g>
            ))}

            {/* Three Tenant Lanes */}
            {TENANT_LANES.map((lane) => {
              const centerX = lane.x + laneW / 2;
              return (
                <g key={lane.id}>
                  {/* Lane outer dashed boundary */}
                  <rect
                    x={lane.x}
                    y={laneY}
                    width={laneW}
                    height={laneH}
                    rx="4"
                    fill="#F8F7F4"
                    stroke="#D4D0C7"
                    strokeWidth="1"
                    strokeDasharray="3 3"
                  />

                  {/* Lane header bar */}
                  <rect
                    x={lane.x}
                    y={laneY}
                    width={laneW}
                    height="28"
                    rx="4"
                    fill="#FFFFFF"
                    stroke="#D4D0C7"
                    strokeWidth="1"
                  />
                  <circle cx={lane.x + 14} cy={laneY + 14} r="2.5" fill="#0F4C3A" />
                  <text
                    x={lane.x + 24}
                    y={laneY + 17.5}
                    fill="#111315"
                    fontSize="9.8"
                    fontWeight="600"
                    fontFamily="'JetBrains Mono', monospace"
                    letterSpacing="0.08em"
                  >
                    {lane.id}
                  </text>
                  <text
                    x={lane.x + laneW - 12}
                    y={laneY + 17.5}
                    textAnchor="end"
                    fill="#6B7076"
                    fontSize="8.8"
                    fontFamily="'JetBrains Mono', monospace"
                  >
                    {lane.slug}
                  </text>

                  {/* 2x2 internal entity modules */}
                  <g transform={`translate(${lane.x + 14}, ${laneY + 42})`}>
                    {lane.entities.map((entity, idx) => {
                      const col = idx % 2;
                      const row = Math.floor(idx / 2);
                      const ex = col * 110;
                      const ey = row * 40;
                      return (
                        <g key={entity} transform={`translate(${ex}, ${ey})`}>
                          <rect
                            x="0"
                            y="0"
                            width="102"
                            height="31"
                            rx="3"
                            fill="#FFFFFF"
                            stroke="#E5E2DC"
                            strokeWidth="1"
                          />
                          <text
                            x="10"
                            y="19"
                            fill="#111315"
                            fontSize="8.8"
                            fontWeight="500"
                            fontFamily="'JetBrains Mono', monospace"
                            letterSpacing="0.08em"
                          >
                            {entity}
                          </text>
                          <circle
                            cx="90"
                            cy="15.5"
                            r="2"
                            fill="none"
                            stroke="#0F4C3A"
                            strokeOpacity="0.6"
                            strokeWidth="1"
                          />
                        </g>
                      );
                    })}
                  </g>

                  {/* Single clean composite key lock marker strip */}
                  <g transform={`translate(${lane.x + 14}, ${laneY + 128})`}>
                    <rect
                      x="0"
                      y="0"
                      width={laneW - 28}
                      height="24"
                      rx="3"
                      fill="#E7F1ED"
                      stroke="#0F4C3A"
                      strokeOpacity="0.35"
                      strokeWidth="1"
                    />
                    <g transform="translate(12, 6)" stroke="#0F4C3A" strokeWidth="1.1">
                      <rect x="0.5" y="5" width="7.5" height="6" rx="0.8" />
                      <path d="M2 5V3.5A2.25 2.25 0 0 1 6.5 3.5V5" />
                    </g>
                    <text
                      x="28"
                      y="15.5"
                      fill="#0F4C3A"
                      fontSize="9.2"
                      fontWeight="500"
                      fontFamily="'JetBrains Mono', monospace"
                      letterSpacing="0.05em"
                    >
                      (tenant_id, id)
                    </text>
                  </g>

                  {/* Vertical bus descending to FK Gate */}
                  <line
                    x1={centerX}
                    y1={laneY + laneH}
                    x2={centerX}
                    y2={236}
                    stroke="#111315"
                    strokeOpacity="0.45"
                    strokeWidth="1"
                  />
                  <circle cx={centerX} cy={laneY + laneH} r="2.2" fill="#0F4C3A" />
                  <polygon
                    points={`${centerX - 3.5},231 ${centerX + 3.5},231 ${centerX},237`}
                    fill="#111315"
                  />
                </g>
              );
            })}

            {/* Horizontal converging manifold rule */}
            <line
              x1="144"
              y1="216"
              x2="816"
              y2="216"
              stroke="#111315"
              strokeOpacity="0.16"
              strokeWidth="1"
              strokeDasharray="2 4"
            />
            <rect
              x="402"
              y="207"
              width="156"
              height="18"
              rx="2"
              fill="#FFFFFF"
              stroke="#D4D0C7"
              strokeWidth="1"
            />
            <text
              x="480"
              y="219"
              textAnchor="middle"
              fill="#0F4C3A"
              fontSize="7.8"
              fontWeight="600"
              fontFamily="'JetBrains Mono', monospace"
              letterSpacing="0.12em"
            >
              COMPOSITE FK GATE
            </text>

            {/* Shared PostgreSQL Core Layer (Deep Ink anchor) */}
            <g transform="translate(24, 238)">
              <rect
                x="0"
                y="0"
                width="912"
                height="54"
                rx="4"
                fill="#111315"
                stroke="#111315"
                strokeWidth="1"
              />
              {/* Database cylinder icon */}
              <g transform="translate(22, 13)" stroke="#7EC4AC" strokeWidth="1.15">
                <ellipse cx="10" cy="4.5" rx="9" ry="3.2" />
                <path d="M1 4.5V19.5C1 21.3 5 22.7 10 22.7C15 22.7 19 21.3 19 19.5V4.5" />
                <path d="M1 12C1 13.8 5 15.2 10 15.2C15 15.2 19 13.8 19 12" strokeOpacity="0.65" />
              </g>

              <text
                x="56"
                y="25"
                fill="#FFFFFF"
                fontSize="12.5"
                fontWeight="600"
                fontFamily="'Instrument Sans', 'Inter', sans-serif"
                letterSpacing="-0.01em"
              >
                PostgreSQL Core Layer
              </text>
              <text
                x="56"
                y="39"
                fill="#A8ADB3"
                fontSize="8.6"
                fontFamily="'JetBrains Mono', monospace"
                letterSpacing="0.09em"
              >
                SHARED CLUSTER · STRICT COMPOSITE FOREIGN KEYS · OPTIMISTIC ROW VERSIONING
              </text>

              {/* Right-side spec badges */}
              {[
                { x: 660, label: 'FK: TENANT_ID' },
                { x: 774, label: 'AUDIT: APPEND' },
              ].map((pill) => (
                <g key={pill.label} transform={`translate(${pill.x}, 17)`}>
                  <rect
                    x="0"
                    y="0"
                    width="104"
                    height="20"
                    rx="2"
                    fill="#191C20"
                    stroke="#32363C"
                    strokeWidth="1"
                  />
                  <text
                    x="52"
                    y="13"
                    textAnchor="middle"
                    fill="#7EC4AC"
                    fontSize="8.2"
                    fontWeight="500"
                    fontFamily="'JetBrains Mono', monospace"
                    letterSpacing="0.08em"
                  >
                    {pill.label}
                  </text>
                </g>
              ))}
            </g>
          </svg>
        </div>
      </div>
    </div>
  );
}
