import React from 'react';

export interface WarehouseTopologyCanvasProps {
  activeNode?: 'warehouse' | 'reservation' | 'invoice';
  className?: string;
}

export interface IsolationSchemaVisualProps {
  className?: string;
}

export type StoryStage = 'stock' | 'orders' | 'security';

export interface StoryStageVisualProps {
  stage: StoryStage;
  className?: string;
}

const PULSE_ORIGIN: React.CSSProperties = {
  transformBox: 'fill-box',
  transformOrigin: 'center',
};

const PALETTE = {
  paper: '#F8F7F4',
  surface: '#FFFFFF',
  ink: '#111315',
  inkSecondary: '#4B5056',
  inkMuted: '#6B7076',
  hairline: '#E5E2DC',
  hairlineStrong: '#D4D0C7',
  pine: '#0F4C3A',
  pineSoft: '#ECF3F0',
  pineBorder: '#BFD6CC',
  mint: '#7EC4AC',
} as const;

/**
 * Isometric-styled warehouse rack icon drawn with clean architectural strokes.
 */
function RackGlyph({
  x,
  y,
  stroke,
  accent,
}: {
  x: number;
  y: number;
  stroke: string;
  accent: string;
}) {
  return (
    <g transform={`translate(${x}, ${y})`}>
      {/* Isometric top cap */}
      <polygon
        points="14,0 28,6.5 14,13 0,6.5"
        fill="none"
        stroke={stroke}
        strokeWidth="1.2"
        strokeLinejoin="round"
      />
      {/* Left and right walls */}
      <polyline
        points="0,6.5 0,24 14,30.5 28,24 28,6.5"
        fill="none"
        stroke={stroke}
        strokeWidth="1.2"
        strokeLinejoin="round"
      />
      <line x1="14" y1="13" x2="14" y2="30.5" stroke={stroke} strokeWidth="1.2" />
      {/* Internal shelf strata */}
      <polyline
        points="0,15.5 14,22 28,15.5"
        fill="none"
        stroke={accent}
        strokeWidth="1"
        strokeOpacity="0.65"
      />
      {/* Accent pallet indicator */}
      <polygon points="16.5,14 25.5,9.8 25.5,14.8 16.5,19" fill={accent} fillOpacity="0.18" />
    </g>
  );
}

/**
 * Live architectural topology showing WH-MUM and WH-DEL hubs routed through
 * the central Stock Reservation Lock Engine out to Sales & Invoicing and Audit Stream.
 */
export const WarehouseTopologyCanvas: React.FC<WarehouseTopologyCanvasProps> = ({
  activeNode,
  className = '',
}) => {
  const whActive = activeNode === 'warehouse';
  const resActive = activeNode === 'reservation' || !activeNode;
  const invActive = activeNode === 'invoice';

  const whStroke = whActive ? PALETTE.pine : PALETTE.hairlineStrong;
  const whFill = whActive ? PALETTE.pineSoft : PALETTE.surface;
  const whAccent = whActive ? PALETTE.pine : PALETTE.ink;

  const resStroke = resActive ? PALETTE.pine : PALETTE.hairlineStrong;
  const resFill = resActive ? PALETTE.pineSoft : PALETTE.surface;
  const resAccent = resActive ? PALETTE.pine : PALETTE.ink;

  const invStroke = invActive ? PALETTE.pine : PALETTE.hairlineStrong;
  const invFill = invActive ? PALETTE.pineSoft : PALETTE.surface;
  const invAccent = invActive ? PALETTE.pine : PALETTE.ink;

  const inRouteColor = whActive || resActive ? PALETTE.pine : '#9A9E9B';
  const outInvColor = invActive || resActive ? PALETTE.pine : '#9A9E9B';

  return (
    <div
      className={`overflow-hidden rounded-xl border border-hairline bg-surface shadow-[0_1px_2px_rgba(17,19,21,0.04)] ${className}`}
    >
      <svg
        viewBox="0 0 640 380"
        className="block h-auto w-full"
        role="img"
        aria-label="NexERP warehouse topology showing WH-MUM and WH-DEL hubs routing through the Stock Reservation Lock Engine to Sales & Invoicing and Audit Stream"
      >
        <defs>
          <pattern
            id="nex-topo-grid"
            width="20"
            height="20"
            patternUnits="userSpaceOnUse"
          >
            <path
              d="M 20 0 L 0 0 0 20"
              fill="none"
              stroke={PALETTE.ink}
              strokeOpacity="0.035"
              strokeWidth="0.75"
            />
          </pattern>
        </defs>

        {/* Paper backdrop + precision grid */}
        <rect width="640" height="380" fill={PALETTE.paper} />
        <rect x="0" y="38" width="640" height="304" fill="url(#nex-topo-grid)" />

        {/* Top technical header bar */}
        <rect width="640" height="38" fill={PALETTE.surface} />
        <line x1="0" y1="38" x2="640" y2="38" stroke={PALETTE.hairline} strokeWidth="1" />
        <circle
          cx="22"
          cy="19"
          r="3.2"
          fill={PALETTE.pine}
          className="nex-pulse-dot"
          style={PULSE_ORIGIN}
        />
        <text
          x="34"
          y="22.5"
          fill={PALETTE.ink}
          fontFamily="var(--font-mono)"
          fontSize="10"
          fontWeight="600"
          letterSpacing="0.08em"
        >
          TOPOLOGY / STOCK-FLOW
        </text>
        <text
          x="620"
          y="22.5"
          textAnchor="end"
          fill={PALETTE.inkMuted}
          fontFamily="var(--font-mono)"
          fontSize="9.5"
          letterSpacing="0.06em"
        >
          {activeNode ? `FOCUS: ${activeNode.toUpperCase()}` : 'LIVE · DOUBLE-ENTRY LOCK'}
        </text>

        {/* Subtle lane column guide rules */}
        <line
          x1="104"
          y1="56"
          x2="104"
          y2="326"
          stroke={PALETTE.hairline}
          strokeWidth="0.75"
          strokeDasharray="2 4"
        />
        <line
          x1="320"
          y1="56"
          x2="320"
          y2="326"
          stroke={PALETTE.hairline}
          strokeWidth="0.75"
          strokeDasharray="2 4"
        />
        <line
          x1="536"
          y1="56"
          x2="536"
          y2="326"
          stroke={PALETTE.hairline}
          strokeWidth="0.75"
          strokeDasharray="2 4"
        />

        {/* Lane headers */}
        <text
          x="104"
          y="64"
          textAnchor="middle"
          fill={PALETTE.inkMuted}
          fontFamily="var(--font-mono)"
          fontSize="8.5"
          letterSpacing="0.1em"
        >
          01 / ORIGIN HUBS
        </text>
        <text
          x="320"
          y="64"
          textAnchor="middle"
          fill={PALETTE.inkMuted}
          fontFamily="var(--font-mono)"
          fontSize="8.5"
          letterSpacing="0.1em"
        >
          02 / LOCK ENGINE
        </text>
        <text
          x="536"
          y="64"
          textAnchor="middle"
          fill={PALETTE.inkMuted}
          fontFamily="var(--font-mono)"
          fontSize="8.5"
          letterSpacing="0.1em"
        >
          03 / LEDGER SINKS
        </text>

        {/* Static structural connector rails */}
        <path
          d="M 184 128 H 214 Q 222 128 222 136 V 168 Q 222 176 230 176 H 242"
          fill="none"
          stroke={PALETTE.hairlineStrong}
          strokeWidth="1.25"
        />
        <path
          d="M 184 252 H 214 Q 222 252 222 244 V 212 Q 222 204 230 204 H 242"
          fill="none"
          stroke={PALETTE.hairlineStrong}
          strokeWidth="1.25"
        />
        <path
          d="M 398 176 H 410 Q 418 176 418 168 V 136 Q 418 128 426 128 H 456"
          fill="none"
          stroke={PALETTE.hairlineStrong}
          strokeWidth="1.25"
        />
        <path
          d="M 398 204 H 410 Q 418 204 418 212 V 244 Q 418 252 426 252 H 456"
          fill="none"
          stroke={PALETTE.hairlineStrong}
          strokeWidth="1.25"
        />

        {/* Animated live data-packet flow lines */}
        <path
          d="M 184 128 H 214 Q 222 128 222 136 V 168 Q 222 176 230 176 H 242"
          fill="none"
          stroke={inRouteColor}
          strokeWidth="1.5"
          className="nex-flow-line"
        />
        <path
          d="M 184 252 H 214 Q 222 252 222 244 V 212 Q 222 204 230 204 H 242"
          fill="none"
          stroke={inRouteColor}
          strokeWidth="1.5"
          className="nex-flow-line"
        />
        <path
          d="M 398 176 H 410 Q 418 176 418 168 V 136 Q 418 128 426 128 H 456"
          fill="none"
          stroke={outInvColor}
          strokeWidth="1.5"
          className="nex-flow-line"
        />
        <path
          d="M 398 204 H 410 Q 418 204 418 212 V 244 Q 418 252 426 252 H 456"
          fill="none"
          stroke={resActive ? PALETTE.pine : '#9A9E9B'}
          strokeWidth="1.35"
          className="nex-flow-line"
        />

        {/* Port junction pins */}
        {[
          { x: 184, y: 128, c: whAccent },
          { x: 184, y: 252, c: whAccent },
          { x: 242, y: 176, c: resAccent },
          { x: 242, y: 204, c: resAccent },
          { x: 398, y: 176, c: resAccent },
          { x: 398, y: 204, c: resAccent },
          { x: 456, y: 128, c: invAccent },
          { x: 456, y: 252, c: PALETTE.inkSecondary },
        ].map((p, i) => (
          <circle
            key={i}
            cx={p.x}
            cy={p.y}
            r="3"
            fill={PALETTE.surface}
            stroke={p.c}
            strokeWidth="1.4"
          />
        ))}

        {/* WH-MUM Hub */}
        <g style={{ transition: 'all 220ms ease' }}>
          <rect
            x="24"
            y="84"
            width="160"
            height="88"
            rx="8"
            fill={whFill}
            stroke={whStroke}
            strokeWidth={whActive ? '1.5' : '1.1'}
          />
          <rect x="24" y="84" width="160" height="3" rx="1.5" fill={whActive ? PALETTE.pine : 'transparent'} />
          <RackGlyph x={38} y={102} stroke={whActive ? PALETTE.pine : PALETTE.ink} accent={whAccent} />
          <text
            x="78"
            y="112"
            fill={PALETTE.ink}
            fontFamily="var(--font-mono)"
            fontSize="12"
            fontWeight="600"
          >
            WH-MUM
          </text>
          <text
            x="78"
            y="126"
            fill={PALETTE.inkMuted}
            fontFamily="var(--font-sans)"
            fontSize="10"
          >
            Mumbai · Zone A
          </text>
          <line x1="38" y1="143" x2="170" y2="143" stroke={whActive ? PALETTE.pineBorder : PALETTE.hairline} strokeWidth="0.8" />
          <text
            x="38"
            y="159"
            fill={PALETTE.inkSecondary}
            fontFamily="var(--font-mono)"
            fontSize="9.5"
          >
            1,420 SKU
          </text>
          <text
            x="170"
            y="159"
            textAnchor="end"
            fill={whActive ? PALETTE.pine : PALETTE.inkMuted}
            fontFamily="var(--font-mono)"
            fontSize="9"
            fontWeight="600"
          >
            +SYNC
          </text>
        </g>

        {/* WH-DEL Hub */}
        <g style={{ transition: 'all 220ms ease' }}>
          <rect
            x="24"
            y="208"
            width="160"
            height="88"
            rx="8"
            fill={whFill}
            stroke={whStroke}
            strokeWidth={whActive ? '1.5' : '1.1'}
          />
          <rect x="24" y="208" width="160" height="3" rx="1.5" fill={whActive ? PALETTE.pine : 'transparent'} />
          <RackGlyph x={38} y={226} stroke={whActive ? PALETTE.pine : PALETTE.ink} accent={whAccent} />
          <text
            x="78"
            y="236"
            fill={PALETTE.ink}
            fontFamily="var(--font-mono)"
            fontSize="12"
            fontWeight="600"
          >
            WH-DEL
          </text>
          <text
            x="78"
            y="250"
            fill={PALETTE.inkMuted}
            fontFamily="var(--font-sans)"
            fontSize="10"
          >
            Delhi · Zone B
          </text>
          <line x1="38" y1="267" x2="170" y2="267" stroke={whActive ? PALETTE.pineBorder : PALETTE.hairline} strokeWidth="0.8" />
          <text
            x="38"
            y="283"
            fill={PALETTE.inkSecondary}
            fontFamily="var(--font-mono)"
            fontSize="9.5"
          >
            980 SKU
          </text>
          <text
            x="170"
            y="283"
            textAnchor="end"
            fill={whActive ? PALETTE.pine : PALETTE.inkMuted}
            fontFamily="var(--font-mono)"
            fontSize="9"
            fontWeight="600"
          >
            +SYNC
          </text>
        </g>

        {/* Central Stock Reservation Lock Engine */}
        <g style={{ transition: 'all 220ms ease' }}>
          {/* Precision vertical anchor ticks */}
          <line x1="320" y1="92" x2="320" y2="108" stroke={resStroke} strokeWidth="1" />
          <line x1="320" y1="272" x2="320" y2="288" stroke={resStroke} strokeWidth="1" />

          <rect
            x="242"
            y="108"
            width="156"
            height="164"
            rx="10"
            fill={resFill}
            stroke={resStroke}
            strokeWidth={resActive ? '1.6' : '1.1'}
          />
          <rect
            x="242"
            y="108"
            width="156"
            height="32"
            rx="10"
            fill={resActive ? PALETTE.pine : PALETTE.ink}
          />
          <rect
            x="242"
            y="128"
            width="156"
            height="12"
            fill={resActive ? PALETTE.pine : PALETTE.ink}
          />
          {/* Minimal padlock mark inside header */}
          <g transform="translate(256, 116)">
            <path
              d="M 3.5 6 V 4 A 3.5 3.5 0 0 1 10.5 4 V 6"
              fill="none"
              stroke={PALETTE.mint}
              strokeWidth="1.3"
              strokeLinecap="round"
            />
            <rect x="1.5" y="6" width="11" height="8" rx="1.5" fill="none" stroke="#FFFFFF" strokeWidth="1.2" />
            <circle cx="7" cy="10" r="1.2" fill={PALETTE.mint} />
          </g>
          <text
            x="276"
            y="128"
            fill="#FFFFFF"
            fontFamily="var(--font-mono)"
            fontSize="9.5"
            fontWeight="600"
            letterSpacing="0.06em"
          >
            LOCK ENGINE
          </text>

          <text
            x="320"
            y="162"
            textAnchor="middle"
            fill={PALETTE.ink}
            fontFamily="var(--font-display)"
            fontSize="12.5"
            fontWeight="600"
          >
            Stock Reservation
          </text>
          <text
            x="320"
            y="177"
            textAnchor="middle"
            fill={PALETTE.inkMuted}
            fontFamily="var(--font-mono)"
            fontSize="9"
          >
            @Version · CAS GUARD
          </text>

          {/* Allocation bar */}
          <rect x="258" y="196" width="124" height="7" rx="3.5" fill={resActive ? '#DCE9E3' : PALETTE.paper} />
          <rect x="258" y="196" width="102" height="7" rx="3.5" fill={resActive ? PALETTE.pine : PALETTE.ink} />
          <text
            x="258"
            y="218"
            fill={PALETTE.inkSecondary}
            fontFamily="var(--font-mono)"
            fontSize="8.8"
          >
            COMMITTED
          </text>
          <text
            x="382"
            y="218"
            textAnchor="end"
            fill={resAccent}
            fontFamily="var(--font-mono)"
            fontSize="8.8"
            fontWeight="600"
          >
            84.2%
          </text>

          <line
            x1="258"
            y1="230"
            x2="382"
            y2="230"
            stroke={resActive ? PALETTE.pineBorder : PALETTE.hairline}
            strokeWidth="0.8"
          />

          {/* Atomic lock readout */}
          <text
            x="258"
            y="247"
            fill={PALETTE.inkMuted}
            fontFamily="var(--font-mono)"
            fontSize="8.5"
          >
            OVERSELL
          </text>
          <text
            x="382"
            y="247"
            textAnchor="end"
            fill={PALETTE.pine}
            fontFamily="var(--font-mono)"
            fontSize="8.8"
            fontWeight="600"
          >
            BLOCKED
          </text>
          <text
            x="258"
            y="261"
            fill={PALETTE.inkMuted}
            fontFamily="var(--font-mono)"
            fontSize="8.5"
          >
            LATENCY
          </text>
          <text
            x="382"
            y="261"
            textAnchor="end"
            fill={PALETTE.ink}
            fontFamily="var(--font-mono)"
            fontSize="8.8"
          >
            11ms p95
          </text>
        </g>

        {/* Sales & Invoicing Sink */}
        <g style={{ transition: 'all 220ms ease' }}>
          <rect
            x="456"
            y="84"
            width="160"
            height="88"
            rx="8"
            fill={invFill}
            stroke={invStroke}
            strokeWidth={invActive ? '1.5' : '1.1'}
          />
          <rect x="456" y="84" width="160" height="3" rx="1.5" fill={invActive ? PALETTE.pine : 'transparent'} />
          <text
            x="470"
            y="108"
            fill={PALETTE.ink}
            fontFamily="var(--font-display)"
            fontSize="11.5"
            fontWeight="600"
          >
            Sales &amp; Invoicing
          </text>
          <text
            x="470"
            y="122"
            fill={PALETTE.inkMuted}
            fontFamily="var(--font-mono)"
            fontSize="9"
          >
            INV-2026-084
          </text>
          {/* Miniature double-entry ledger lines */}
          <line x1="470" y1="136" x2="602" y2="136" stroke={invActive ? PALETTE.pineBorder : PALETTE.hairline} strokeWidth="0.8" />
          <text x="470" y="150" fill={PALETTE.inkMuted} fontFamily="var(--font-mono)" fontSize="8.5">
            DR RECEIVABLE
          </text>
          <text x="602" y="150" textAnchor="end" fill={invAccent} fontFamily="var(--font-mono)" fontSize="8.5" fontWeight="600">
            ₹84,200
          </text>
          <text x="470" y="162" fill={PALETTE.inkMuted} fontFamily="var(--font-mono)" fontSize="8.5">
            CR REVENUE
          </text>
          <text x="602" y="162" textAnchor="end" fill={PALETTE.inkSecondary} fontFamily="var(--font-mono)" fontSize="8.5">
            ₹84,200
          </text>
        </g>

        {/* Audit Stream Sink */}
        <g>
          <rect
            x="456"
            y="208"
            width="160"
            height="88"
            rx="8"
            fill={PALETTE.surface}
            stroke={PALETTE.hairlineStrong}
            strokeWidth="1.1"
          />
          <text
            x="470"
            y="232"
            fill={PALETTE.ink}
            fontFamily="var(--font-display)"
            fontSize="11.5"
            fontWeight="600"
          >
            Audit Stream
          </text>
          <text
            x="470"
            y="246"
            fill={PALETTE.inkMuted}
            fontFamily="var(--font-mono)"
            fontSize="9"
          >
            APPEND-ONLY LOG
          </text>
          {/* Hash chain bars */}
          <g transform="translate(470, 258)">
            <rect x="0" y="0" width="132" height="10" rx="2" fill={PALETTE.paper} />
            <rect x="0" y="0" width="38" height="10" rx="2" fill={PALETTE.pine} fillOpacity="0.85" />
            <text x="44" y="8" fill={PALETTE.inkSecondary} fontFamily="var(--font-mono)" fontSize="7.5">
              a9f3…4c1e  VERIFIED
            </text>
          </g>
          <g transform="translate(470, 273)">
            <rect x="0" y="0" width="132" height="10" rx="2" fill={PALETTE.paper} />
            <rect x="0" y="0" width="24" height="10" rx="2" fill={PALETTE.ink} fillOpacity="0.25" />
            <text x="30" y="8" fill={PALETTE.inkMuted} fontFamily="var(--font-mono)" fontSize="7.5">
              7d02…9b8a  HASHED
            </text>
          </g>
        </g>

        {/* Bottom specification bar */}
        <rect y="342" width="640" height="38" fill={PALETTE.surface} />
        <line x1="0" y1="342" x2="640" y2="342" stroke={PALETTE.hairline} strokeWidth="1" />
        <text
          x="24"
          y="364"
          fill={PALETTE.inkMuted}
          fontFamily="var(--font-mono)"
          fontSize="9"
          letterSpacing="0.06em"
        >
          MODEL: MULTI-WAREHOUSE ATOMIC
        </text>
        <text
          x="616"
          y="364"
          textAnchor="end"
          fill={PALETTE.pine}
          fontFamily="var(--font-mono)"
          fontSize="9"
          fontWeight="600"
          letterSpacing="0.06em"
        >
          BALANCE Δ = 0.00
        </text>
      </svg>
    </div>
  );
};

/**
 * Dark architectural cutaway showing 3 physically partitioned tenant vaults
 * (org_01, org_02, org_03) with animated vertical checksum pulses, composite
 * key lock bars (tenant_id, id), and zero cross-lane paths.
 */
export const IsolationSchemaVisual: React.FC<IsolationSchemaVisualProps> = ({
  className = '',
}) => {
  const vaults = [
    { id: 'org_01', x: 28, label: 'TENANT A', rows: ['orders', 'inventory', 'invoices'], hash: '0x7a4f' },
    { id: 'org_02', x: 236, label: 'TENANT B', rows: ['orders', 'inventory', 'invoices'], hash: '0xc91b' },
    { id: 'org_03', x: 444, label: 'TENANT C', rows: ['orders', 'inventory', 'invoices'], hash: '0x3e8d' },
  ];

  const vaultWidth = 168;

  return (
    <div
      className={`overflow-hidden rounded-xl border border-[#23272B] bg-[#111315] shadow-[0_1px_3px_rgba(0,0,0,0.28)] ${className}`}
    >
      <svg
        viewBox="0 0 640 360"
        className="block h-auto w-full"
        role="img"
        aria-label="Dark architectural cutaway showing three isolated tenant vertical vaults org_01, org_02, and org_03 with composite keys and zero cross-lane paths"
      >
        <defs>
          <pattern
            id="nex-iso-hatch"
            width="8"
            height="8"
            patternUnits="userSpaceOnUse"
            patternTransform="rotate(45)"
          >
            <line
              x1="0"
              y1="0"
              x2="0"
              y2="8"
              stroke="#FFFFFF"
              strokeOpacity="0.06"
              strokeWidth="1.2"
            />
          </pattern>
        </defs>

        {/* Deep ink background */}
        <rect width="640" height="360" fill="#111315" />

        {/* Header bar */}
        <rect width="640" height="38" fill="#15181B" />
        <line x1="0" y1="38" x2="640" y2="38" stroke="#262B30" strokeWidth="1" />
        <circle
          cx="22"
          cy="19"
          r="3"
          fill={PALETTE.mint}
          className="nex-pulse-dot"
          style={PULSE_ORIGIN}
        />
        <text
          x="34"
          y="22.5"
          fill="#E9ECEF"
          fontFamily="var(--font-mono)"
          fontSize="10"
          fontWeight="600"
          letterSpacing="0.08em"
        >
          SCHEMA PARTITION / HARD ISOLATION
        </text>
        <text
          x="616"
          y="22.5"
          textAnchor="end"
          fill={PALETTE.mint}
          fontFamily="var(--font-mono)"
          fontSize="9.5"
          letterSpacing="0.06em"
        >
          CROSS-LANE PATHS: 0
        </text>

        {/* Hatched isolation bulkheads between vaults */}
        {[204, 412].map((gapX) => (
          <g key={gapX}>
            <rect x={gapX} y="56" width="24" height="252" fill="url(#nex-iso-hatch)" />
            <line x1={gapX} y1="56" x2={gapX} y2="308" stroke="#262B30" strokeWidth="1" />
            <line x1={gapX + 24} y1="56" x2={gapX + 24} y2="308" stroke="#262B30" strokeWidth="1" />
            {/* Zero-bridge firewall marker */}
            <rect
              x={gapX + 5}
              y="175"
              width="14"
              height="14"
              rx="3"
              fill="#111315"
              stroke="#3A4148"
              strokeWidth="0.9"
            />
            <line x1={gapX + 9} y1="179" x2={gapX + 15} y2="185" stroke="#7EC4AC" strokeWidth="1.2" />
            <line x1={gapX + 15} y1="179" x2={gapX + 9} y2="185" stroke="#7EC4AC" strokeWidth="1.2" />
          </g>
        ))}

        {/* 3 Partitioned Tenant Vaults */}
        {vaults.map((v, idx) => {
          const centerX = v.x + vaultWidth / 2;
          return (
            <g key={v.id}>
              {/* Outer vault shell */}
              <rect
                x={v.x}
                y="56"
                width={vaultWidth}
                height="252"
                rx="8"
                fill="#161A1D"
                stroke="#2C3238"
                strokeWidth="1.1"
              />
              {/* Mint top cap */}
              <rect
                x={v.x + 1}
                y="56"
                width={vaultWidth - 2}
                height="2.5"
                rx="1.25"
                fill={PALETTE.mint}
                fillOpacity={0.8 - idx * 0.12}
              />

              {/* Vault header */}
              <text
                x={v.x + 14}
                y="78"
                fill="#FFFFFF"
                fontFamily="var(--font-mono)"
                fontSize="12"
                fontWeight="600"
              >
                {v.id}
              </text>
              <circle
                cx={v.x + vaultWidth - 16}
                cy="74"
                r="2.8"
                fill={PALETTE.mint}
                className="nex-pulse-dot"
                style={{ ...PULSE_ORIGIN, animationDelay: `${idx * 0.45}s` }}
              />
              <text
                x={v.x + 14}
                y="92"
                fill="#7C858D"
                fontFamily="var(--font-mono)"
                fontSize="8.5"
                letterSpacing="0.08em"
              >
                {v.label} · VAULT 0{idx + 1}
              </text>

              {/* Composite key lock bar */}
              <rect
                x={v.x + 12}
                y="104"
                width={vaultWidth - 24}
                height="28"
                rx="4"
                fill="#111315"
                stroke={PALETTE.mint}
                strokeOpacity="0.45"
                strokeWidth="1"
              />
              <text
                x={centerX}
                y="121.5"
                textAnchor="middle"
                fill={PALETTE.mint}
                fontFamily="var(--font-mono)"
                fontSize="9"
                fontWeight="500"
              >
                PK (tenant_id, id)
              </text>

              {/* Animated vertical checksum conduit strictly inside vault */}
              <line
                x1={centerX}
                y1="132"
                x2={centerX}
                y2="274"
                stroke="#262D33"
                strokeWidth="1.2"
              />
              <line
                x1={centerX}
                y1="132"
                x2={centerX}
                y2="274"
                stroke={PALETTE.mint}
                strokeOpacity="0.85"
                strokeWidth="1.4"
                className="nex-flow-line"
              />

              {/* Stacked tenant table slabs */}
              {v.rows.map((tbl, rIdx) => {
                const ry = 148 + rIdx * 40;
                return (
                  <g key={tbl}>
                    <rect
                      x={v.x + 16}
                      y={ry}
                      width={vaultWidth - 32}
                      height="28"
                      rx="4"
                      fill="#1D2226"
                      stroke="#30383F"
                      strokeWidth="0.9"
                    />
                    <circle cx={v.x + 27} cy={ry + 14} r="2.2" fill={PALETTE.mint} />
                    <text
                      x={v.x + 36}
                      y={ry + 17.5}
                      fill="#E5E8EB"
                      fontFamily="var(--font-mono)"
                      fontSize="9.5"
                    >
                      {tbl}
                    </text>
                    <text
                      x={v.x + vaultWidth - 24}
                      y={ry + 17.5}
                      textAnchor="end"
                      fill="#6D767E"
                      fontFamily="var(--font-mono)"
                      fontSize="8"
                    >
                      RLS
                    </text>
                  </g>
                );
              })}

              {/* Vault footer seal */}
              <line x1={v.x + 12} y1="274" x2={v.x + vaultWidth - 12} y2="274" stroke="#262B30" strokeWidth="0.9" />
              <text
                x={v.x + 14}
                y="293"
                fill="#7C858D"
                fontFamily="var(--font-mono)"
                fontSize="8.5"
              >
                CHECKSUM
              </text>
              <text
                x={v.x + vaultWidth - 14}
                y="293"
                textAnchor="end"
                fill={PALETTE.mint}
                fontFamily="var(--font-mono)"
                fontSize="8.5"
                fontWeight="600"
              >
                {v.hash}
              </text>

              {/* Isolated bottom grounding stub (no cross-tenant bus) */}
              <line x1={centerX} y1="308" x2={centerX} y2="320" stroke="#364048" strokeWidth="1.2" />
              <rect x={centerX - 18} y="320" width="36" height="3" rx="1.5" fill={PALETTE.mint} fillOpacity="0.45" />
            </g>
          );
        })}

        {/* Bottom specification bar */}
        <rect y="330" width="640" height="30" fill="#15181B" />
        <line x1="0" y1="330" x2="640" y2="330" stroke="#262B30" strokeWidth="1" />
        <text
          x="28"
          y="348.5"
          fill="#8A9299"
          fontFamily="var(--font-mono)"
          fontSize="8.8"
          letterSpacing="0.06em"
        >
          POLICY: FAIL-CLOSED TENANT CONTEXT
        </text>
        <text
          x="612"
          y="348.5"
          textAnchor="end"
          fill="#E5E8EB"
          fontFamily="var(--font-mono)"
          fontSize="8.8"
          letterSpacing="0.06em"
        >
          ISO: STRICT
        </text>
      </svg>
    </div>
  );
};

/**
 * Atomic order state-transition rail: SO -> RESERVE -> INV -> PAID
 * with optimistic @Version caliper guard and balanced double-entry footer.
 */
function OrderStateRailVisual({ className = '' }: { className?: string }) {
  const steps = [
    { idx: '01', code: 'SO', title: 'Sales Order', meta: 'DRAFTED', x: 34, active: false },
    { idx: '02', code: 'RESERVE', title: 'Qty Locked', meta: 'HOLD: 40', x: 184, active: true },
    { idx: '03', code: 'INV', title: 'Invoiced', meta: 'POSTED', x: 334, active: true },
    { idx: '04', code: 'PAID', title: 'Settled', meta: 'CLEARED', x: 484, active: false },
  ];

  const cardW = 122;

  return (
    <div
      className={`overflow-hidden rounded-xl border border-hairline bg-surface shadow-[0_1px_2px_rgba(17,19,21,0.04)] ${className}`}
    >
      <svg
        viewBox="0 0 640 380"
        className="block h-auto w-full"
        role="img"
        aria-label="Atomic order lifecycle rail showing SO to RESERVE to INV to PAID protected by an optimistic @Version guard"
      >
        <defs>
          <pattern
            id="nex-rail-grid"
            width="20"
            height="20"
            patternUnits="userSpaceOnUse"
          >
            <path
              d="M 20 0 L 0 0 0 20"
              fill="none"
              stroke={PALETTE.ink}
              strokeOpacity="0.03"
              strokeWidth="0.75"
            />
          </pattern>
        </defs>

        <rect width="640" height="380" fill={PALETTE.paper} />
        <rect x="0" y="38" width="640" height="304" fill="url(#nex-rail-grid)" />

        {/* Header bar */}
        <rect width="640" height="38" fill={PALETTE.surface} />
        <line x1="0" y1="38" x2="640" y2="38" stroke={PALETTE.hairline} strokeWidth="1" />
        <circle
          cx="22"
          cy="19"
          r="3.2"
          fill={PALETTE.pine}
          className="nex-pulse-dot"
          style={PULSE_ORIGIN}
        />
        <text
          x="34"
          y="22.5"
          fill={PALETTE.ink}
          fontFamily="var(--font-mono)"
          fontSize="10"
          fontWeight="600"
          letterSpacing="0.08em"
        >
          STATE MACHINE / ATOMIC COMMIT
        </text>
        <text
          x="616"
          y="22.5"
          textAnchor="end"
          fill={PALETTE.pine}
          fontFamily="var(--font-mono)"
          fontSize="9.5"
          fontWeight="600"
          letterSpacing="0.06em"
        >
          @VERSION: v3 → v4
        </text>

        {/* Optimistic @Version guard caliper bracket */}
        <path
          d="M 95 112 V 92 H 395 V 112"
          fill="none"
          stroke={PALETTE.pine}
          strokeWidth="1.2"
          strokeDasharray="3 3"
        />
        <rect
          x="166"
          y="78"
          width="158"
          height="26"
          rx="13"
          fill={PALETTE.pineSoft}
          stroke={PALETTE.pineBorder}
          strokeWidth="1"
        />
        <text
          x="245"
          y="94.5"
          textAnchor="middle"
          fill={PALETTE.pine}
          fontFamily="var(--font-mono)"
          fontSize="9"
          fontWeight="600"
          letterSpacing="0.04em"
        >
          OPTIMISTIC @Version GUARD
        </text>

        {/* Horizontal connecting rail */}
        <line
          x1="95"
          y1="176"
          x2="545"
          y2="176"
          stroke={PALETTE.hairlineStrong}
          strokeWidth="1.5"
        />
        <line
          x1="95"
          y1="176"
          x2="545"
          y2="176"
          stroke={PALETTE.pine}
          strokeWidth="1.6"
          className="nex-flow-line"
        />

        {/* Direction arrowheads between nodes */}
        {[168, 318, 468].map((ax) => (
          <polyline
            key={ax}
            points={`${ax - 5},171 ${ax},176 ${ax - 5},181`}
            fill="none"
            stroke={PALETTE.pine}
            strokeWidth="1.4"
            strokeLinecap="round"
            strokeLinejoin="round"
          />
        ))}

        {/* 4 State Nodes */}
        {steps.map((s) => (
          <g key={s.code}>
            <rect
              x={s.x}
              y="124"
              width={cardW}
              height="104"
              rx="8"
              fill={s.active ? PALETTE.pineSoft : PALETTE.surface}
              stroke={s.active ? PALETTE.pine : PALETTE.hairlineStrong}
              strokeWidth={s.active ? '1.5' : '1.1'}
            />
            {s.active && (
              <rect
                x={s.x}
                y="124"
                width={cardW}
                height="3.5"
                rx="1.75"
                fill={PALETTE.pine}
              />
            )}
            <text
              x={s.x + 12}
              y="146"
              fill={PALETTE.inkMuted}
              fontFamily="var(--font-mono)"
              fontSize="8.5"
            >
              {s.idx}
            </text>
            {s.active && (
              <circle
                cx={s.x + cardW - 14}
                cy="143"
                r="2.8"
                fill={PALETTE.pine}
                className="nex-pulse-dot"
                style={PULSE_ORIGIN}
              />
            )}
            <text
              x={s.x + 12}
              y="174"
              fill={s.active ? PALETTE.pine : PALETTE.ink}
              fontFamily="var(--font-mono)"
              fontSize="15"
              fontWeight="700"
              letterSpacing="0.02em"
            >
              {s.code}
            </text>
            <text
              x={s.x + 12}
              y="191"
              fill={PALETTE.inkSecondary}
              fontFamily="var(--font-sans)"
              fontSize="10"
            >
              {s.title}
            </text>
            <line
              x1={s.x + 12}
              y1="204"
              x2={s.x + cardW - 12}
              y2="204"
              stroke={s.active ? PALETTE.pineBorder : PALETTE.hairline}
              strokeWidth="0.8"
            />
            <text
              x={s.x + 12}
              y="219"
              fill={s.active ? PALETTE.pine : PALETTE.inkMuted}
              fontFamily="var(--font-mono)"
              fontSize="8.5"
              fontWeight="600"
            >
              {s.meta}
            </text>
          </g>
        ))}

        {/* Atomic double-entry verification strip */}
        <rect
          x="34"
          y="258"
          width="572"
          height="58"
          rx="8"
          fill={PALETTE.surface}
          stroke={PALETTE.hairline}
          strokeWidth="1"
        />
        <line x1="224" y1="270" x2="224" y2="304" stroke={PALETTE.hairline} strokeWidth="1" />
        <line x1="414" y1="270" x2="414" y2="304" stroke={PALETTE.hairline} strokeWidth="1" />

        <text x="50" y="279" fill={PALETTE.inkMuted} fontFamily="var(--font-mono)" fontSize="8.5">
          DR · STOCK RESERVED
        </text>
        <text x="50" y="299" fill={PALETTE.ink} fontFamily="var(--font-mono)" fontSize="13" fontWeight="600">
          +40 UNITS
        </text>

        <text x="240" y="279" fill={PALETTE.inkMuted} fontFamily="var(--font-mono)" fontSize="8.5">
          CR · AVAILABLE POOL
        </text>
        <text x="240" y="299" fill={PALETTE.ink} fontFamily="var(--font-mono)" fontSize="13" fontWeight="600">
          −40 UNITS
        </text>

        <text x="430" y="279" fill={PALETTE.inkMuted} fontFamily="var(--font-mono)" fontSize="8.5">
          STALE WRITE CONFLICT
        </text>
        <text x="430" y="299" fill={PALETTE.pine} fontFamily="var(--font-mono)" fontSize="13" fontWeight="600">
          409 REJECTED
        </text>

        {/* Bottom specification bar */}
        <rect y="342" width="640" height="38" fill={PALETTE.surface} />
        <line x1="0" y1="342" x2="640" y2="342" stroke={PALETTE.hairline} strokeWidth="1" />
        <text
          x="24"
          y="364"
          fill={PALETTE.inkMuted}
          fontFamily="var(--font-mono)"
          fontSize="9"
          letterSpacing="0.06em"
        >
          TX: ATOMIC · ISOLATION: READ COMMITTED
        </text>
        <text
          x="616"
          y="364"
          textAnchor="end"
          fill={PALETTE.pine}
          fontFamily="var(--font-mono)"
          fontSize="9"
          fontWeight="600"
          letterSpacing="0.06em"
        >
          LEDGER Δ = 0
        </text>
      </svg>
    </div>
  );
}

/**
 * Renders the crisp architectural visual matching the active sticky storytelling stage.
 */
export const StoryStageVisual: React.FC<StoryStageVisualProps> = ({
  stage,
  className = '',
}) => {
  return (
    <div key={stage} className={`nex-panel-enter ${className}`}>
      {stage === 'stock' && <WarehouseTopologyCanvas activeNode="warehouse" />}
      {stage === 'orders' && <OrderStateRailVisual />}
      {stage === 'security' && <IsolationSchemaVisual />}
    </div>
  );
};
