import React from 'react';
import LiquidGlass from 'liquid-glass-react';

interface LiquidGlassSurfaceProps {
  children: React.ReactNode;
  className?: string;
  style?: React.CSSProperties;
  cornerRadius?: number;
  lowPerformanceMode?: boolean;
  themeMode?: 'dark' | 'light';
  enableRefraction?: boolean;
  displacementScale?: number;
  blurAmount?: number;
  saturation?: number;
  aberrationIntensity?: number;
  elasticity?: number;
  padding?: string;
  onClick?: (e: React.MouseEvent<HTMLElement>) => void;
}

/**
 * Integrates rdev/liquid-glass-react SVG displacement refraction with the
 * graceful CSS frosted fallback rules from yazzr-user/UI-command-.
 * Automatically degrades cleanly when Low-Performance Mode is active.
 */
export function LiquidGlassSurface({
  children,
  className = '',
  style,
  cornerRadius = 24,
  lowPerformanceMode = false,
  themeMode = 'dark',
  enableRefraction = true,
  displacementScale = 44,
  blurAmount = 0.08,
  saturation = 145,
  aberrationIntensity = 1.4,
  elasticity = 0.14,
  padding = '0px',
  onClick,
}: LiquidGlassSurfaceProps) {
  const prefersReduced =
    typeof window !== 'undefined' &&
    window.matchMedia &&
    window.matchMedia('(prefers-reduced-motion: reduce)').matches;

  const useFallback = lowPerformanceMode || !enableRefraction || prefersReduced;

  if (useFallback) {
    const fallbackClass = lowPerformanceMode
      ? 'lg-low-perf'
      : themeMode === 'light'
      ? 'lg-fallback-surface-light'
      : 'lg-fallback-surface';
    return (
      <div
        className={`${fallbackClass} ${className}`}
        style={{ borderRadius: cornerRadius, ...style }}
        onClick={onClick}
      >
        {children}
      </div>
    );
  }

  return (
    <div className={`relative ${className}`} style={{ borderRadius: cornerRadius, ...style }} onClick={onClick}>
      <LiquidGlass
        displacementScale={displacementScale}
        blurAmount={blurAmount}
        saturation={saturation}
        aberrationIntensity={aberrationIntensity}
        elasticity={elasticity}
        cornerRadius={cornerRadius}
        padding={padding}
        overLight={themeMode === 'light'}
        mode="standard"
      >
        {children}
      </LiquidGlass>
    </div>
  );
}
