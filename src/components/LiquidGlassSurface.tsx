import React, { useId, useMemo, useRef, useState } from 'react';

export type GlassVariant = 'clear' | 'frosted' | 'elevated' | 'tinted' | 'success' | 'danger';

interface LiquidGlassSurfaceProps {
  children: React.ReactNode;
  className?: string;
  style?: React.CSSProperties;
  variant?: GlassVariant;
  cornerRadius?: number;
  lowPerformanceMode?: boolean;
  themeMode?: 'dark' | 'light';
  /** Enable real SVG feDisplacementMap refraction with R/G/B chromatic edge aberration */
  enableRefraction?: boolean;
  displacementScale?: number;
  aberrationIntensity?: number;
  /** Subtle pointer-reactive specular angle & micro-shift on interactive floating glass */
  interactive?: boolean;
  onClick?: (e: React.MouseEvent<HTMLElement>) => void;
  onPointerDown?: (e: React.PointerEvent<HTMLDivElement>) => void;
}

/**
 * Generates a rounded-rectangle edge-displacement SDF data URL used by our
 * layout-exact SVG refraction pipeline (compatible with standard Chromium flows
 * without the off-center transform bug of wrapped external sibling divs).
 */
function buildEdgeDisplacementDataUrl(width = 240, height = 100, radius = 32): string {
  if (typeof document === 'undefined') return '';
  const canvas = document.createElement('canvas');
  canvas.width = width;
  canvas.height = height;
  const ctx = canvas.getContext('2d');
  if (!ctx) return '';

  const img = ctx.createImageData(width, height);
  const data = img.data;
  const r = Math.min(radius, width / 2, height / 2);
  const edgeWidth = Math.max(8, Math.min(26, Math.min(width, height) * 0.34));

  for (let y = 0; y < height; y++) {
    for (let x = 0; x < width; x++) {
      const px = x - width / 2;
      const py = y - height / 2;
      const qx = Math.abs(px) - (width / 2 - r);
      const qy = Math.abs(py) - (height / 2 - r);
      const outX = Math.max(qx, 0);
      const outY = Math.max(qy, 0);
      const distOutside = Math.hypot(outX, outY) + Math.min(Math.max(qx, qy), 0) - r;
      const depthInside = Math.max(0, -distOutside);

      let dx = 0;
      let dy = 0;
      if (depthInside < edgeWidth) {
        const t = 1 - depthInside / edgeWidth;
        const curve = Math.pow(t, 2.2);
        const nx = px === 0 ? 0 : px / (width / 2);
        const ny = py === 0 ? 0 : py / (height / 2);
        const mag = Math.hypot(nx, ny) || 1;
        dx = (nx / mag) * curve;
        dy = (ny / mag) * curve;
      }

      const idx = (y * width + x) * 4;
      data[idx] = Math.round(128 + dx * 127);
      data[idx + 1] = 128;
      data[idx + 2] = Math.round(128 + dy * 127);
      data[idx + 3] = 255;
    }
  }
  ctx.putImageData(img, 0, 0);
  return canvas.toDataURL('image/png');
}

/**
 * Shared Liquid Glass Optical Surface Engine.
 * - Uses genuine 3-channel SVG chromatic edge refraction where supported.
 * - Preserves exact CSS layout geometry (no fixed/translate(-50%,-50%) shifts).
 * - Gracefully degrades to tuned CSS frost in Firefox / Safari / Low-Perf mode.
 */
export function LiquidGlassSurface({
  children,
  className = '',
  style,
  variant = 'frosted',
  cornerRadius = 22,
  lowPerformanceMode = false,
  themeMode = 'dark',
  enableRefraction = false,
  displacementScale = 28,
  aberrationIntensity = 1.4,
  interactive = false,
  onClick,
  onPointerDown,
}: LiquidGlassSurfaceProps) {
  const rawId = useId();
  const filterId = `lg-opt-${rawId.replace(/[:]/g, '')}`;
  const containerRef = useRef<HTMLDivElement>(null);
  const [pointerShift, setPointerShift] = useState({ x: 0, y: 0, specX: 24, specY: 16, active: false });

  const canRefract = useMemo(() => {
    if (lowPerformanceMode || !enableRefraction || typeof window === 'undefined') return false;
    const ua = navigator.userAgent.toLowerCase();
    const isFirefox = ua.includes('firefox');
    const isSafari = ua.includes('safari') && !ua.includes('chrome') && !ua.includes('chromium');
    const reduced = window.matchMedia?.('(prefers-reduced-motion: reduce)').matches;
    return !isFirefox && !isSafari && !reduced;
  }, [lowPerformanceMode, enableRefraction]);

  const mapUrl = useMemo(() => {
    if (!canRefract) return '';
    return buildEdgeDisplacementDataUrl(220, 120, Math.min(48, cornerRadius));
  }, [canRefract, cornerRadius]);

  const handlePointerMove = (e: React.PointerEvent<HTMLDivElement>) => {
    if (!interactive || lowPerformanceMode || !containerRef.current) return;
    const rect = containerRef.current.getBoundingClientRect();
    const rx = (e.clientX - rect.left) / Math.max(1, rect.width);
    const ry = (e.clientY - rect.top) / Math.max(1, rect.height);
    setPointerShift({
      x: (rx - 0.5) * 4,
      y: (ry - 0.5) * 3,
      specX: Math.round(rx * 100),
      specY: Math.round(ry * 100),
      active: true,
    });
  };

  const handlePointerLeave = () => {
    if (!interactive) return;
    setPointerShift({ x: 0, y: 0, specX: 24, specY: 16, active: false });
  };

  const matClass = `lg-mat-${variant}`;
  const lightSpecular = themeMode === 'light' ? 'rgba(255,255,255,0.48)' : 'rgba(255,255,255,0.16)';

  return (
    <div
      ref={containerRef}
      onClick={onClick}
      onPointerDown={onPointerDown}
      onPointerMove={handlePointerMove}
      onPointerLeave={handlePointerLeave}
      className={`lg-rim-edge ${matClass} ${interactive ? 'lg-spring-press' : ''} overflow-hidden [&>*:not([data-lg-layer])]:relative [&>*:not([data-lg-layer])]:z-[3] ${className}`}
      style={{
        borderRadius: cornerRadius,
        transform:
          interactive && pointerShift.active
            ? `translate3d(${pointerShift.x}px, ${pointerShift.y}px, 0)`
            : undefined,
        ...style,
      }}
    >
      {/* Real SVG 3-Channel Chromatic Displacement Refraction Filter */}
      {canRefract && mapUrl && (
        <svg data-lg-layer="svg" className="absolute w-0 h-0 pointer-events-none" aria-hidden="true">
          <defs>
            <filter
              id={filterId}
              x="-20%"
              y="-20%"
              width="140%"
              height="140%"
              colorInterpolationFilters="sRGB"
            >
              <feImage
                href={mapUrl}
                x="0"
                y="0"
                width="100%"
                height="100%"
                preserveAspectRatio="none"
                result="DISP"
              />
              {/* Red channel */}
              <feDisplacementMap
                in="SourceGraphic"
                in2="DISP"
                scale={displacementScale}
                xChannelSelector="R"
                yChannelSelector="B"
                result="R_DISP"
              />
              <feColorMatrix
                in="R_DISP"
                type="matrix"
                values="1 0 0 0 0  0 0 0 0 0  0 0 0 0 0  0 0 0 1 0"
                result="R_CH"
              />
              {/* Green channel */}
              <feDisplacementMap
                in="SourceGraphic"
                in2="DISP"
                scale={displacementScale * (1 - aberrationIntensity * 0.08)}
                xChannelSelector="R"
                yChannelSelector="B"
                result="G_DISP"
              />
              <feColorMatrix
                in="G_DISP"
                type="matrix"
                values="0 0 0 0 0  0 1 0 0 0  0 0 0 0 0  0 0 0 1 0"
                result="G_CH"
              />
              {/* Blue channel */}
              <feDisplacementMap
                in="SourceGraphic"
                in2="DISP"
                scale={displacementScale * (1 - aberrationIntensity * 0.16)}
                xChannelSelector="R"
                yChannelSelector="B"
                result="B_DISP"
              />
              <feColorMatrix
                in="B_DISP"
                type="matrix"
                values="0 0 0 0 0  0 0 0 0 0  0 0 1 0 0  0 0 0 1 0"
                result="B_CH"
              />
              <feBlend in="R_CH" in2="G_CH" mode="screen" result="RG" />
              <feBlend in="RG" in2="B_CH" mode="screen" result="RGB" />
            </filter>
          </defs>
        </svg>
      )}

      {/* Optical refraction layer behind children (never blurs children!) */}
      {canRefract && mapUrl && (
        <span
          data-lg-layer="refract"
          aria-hidden="true"
          className="absolute inset-0 pointer-events-none"
          style={{
            borderRadius: 'inherit',
            backdropFilter: `url(#${filterId}) blur(10px) saturate(165%)`,
            WebkitBackdropFilter: `blur(14px) saturate(165%)`,
            zIndex: 0,
          }}
        />
      )}

      {/* Moving specular reflection sheen */}
      {!lowPerformanceMode && (
        <span
          data-lg-layer="specular"
          aria-hidden="true"
          className="absolute inset-0 pointer-events-none transition-opacity duration-200"
          style={{
            borderRadius: 'inherit',
            background: `radial-gradient(240px circle at ${pointerShift.specX}% ${pointerShift.specY}%, ${lightSpecular}, transparent 65%)`,
            opacity: interactive ? (pointerShift.active ? 0.9 : 0.45) : 0.42,
            zIndex: 1,
          }}
        />
      )}

      {children}
    </div>
  );
}
