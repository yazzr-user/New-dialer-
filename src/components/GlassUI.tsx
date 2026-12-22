import React from 'react';
import { GlassVariant, LiquidGlassSurface } from './LiquidGlassSurface';

interface GlassButtonProps extends React.ButtonHTMLAttributes<HTMLButtonElement> {
  variant?: GlassVariant | 'ghost';
  size?: 'sm' | 'md' | 'lg';
  lowPerformanceMode?: boolean;
  themeMode?: 'dark' | 'light';
}

export function GlassButton({
  children,
  variant = 'clear',
  size = 'md',
  lowPerformanceMode = false,
  className = '',
  disabled,
  ...props
}: GlassButtonProps) {
  const sizeClass =
    size === 'sm'
      ? 'h-8 px-3 text-xs rounded-xl gap-1.5'
      : size === 'lg'
      ? 'h-11 px-5 text-sm rounded-2xl gap-2'
      : 'h-9 px-4 text-xs rounded-xl gap-1.5';

  if (variant === 'ghost') {
    return (
      <button
        type="button"
        disabled={disabled}
        className={`lg-spring-press inline-flex items-center justify-center font-medium text-zinc-700 dark:text-zinc-200 hover:bg-black/[0.06] dark:hover:bg-white/[0.08] disabled:opacity-40 whitespace-nowrap shrink-0 focus:outline-none focus-visible:ring-2 focus-visible:ring-sky-400 ${sizeClass} ${className}`}
        {...props}
      >
        {children}
      </button>
    );
  }

  const textClass =
    variant === 'tinted' || variant === 'success' || variant === 'danger'
      ? 'text-white'
      : 'text-zinc-900 dark:text-zinc-50';

  return (
    <button
      type="button"
      disabled={disabled}
      className={`lg-rim-edge lg-mat-${variant} lg-spring-press inline-flex items-center justify-center font-semibold disabled:opacity-40 whitespace-nowrap shrink-0 focus:outline-none focus-visible:ring-2 focus-visible:ring-sky-400 ${sizeClass} ${textClass} ${className}`}
      data-low-perf={lowPerformanceMode ? 'true' : undefined}
      {...props}
    >
      {children}
    </button>
  );
}

interface GlassSwitchProps {
  checked: boolean;
  onChange: (next: boolean) => void;
  ariaLabel: string;
}

export function GlassSwitch({ checked, onChange, ariaLabel }: GlassSwitchProps) {
  return (
    <button
      type="button"
      role="switch"
      aria-checked={checked}
      aria-label={ariaLabel}
      onClick={() => onChange(!checked)}
      className={`relative w-12 h-7 rounded-full p-0.5 transition-colors duration-200 shrink-0 focus:outline-none focus-visible:ring-2 focus-visible:ring-sky-400 ${
        checked ? 'lg-mat-tinted border border-sky-300/40' : 'lg-mat-recessed'
      }`}
    >
      <span
        className={`block w-[22px] h-[22px] rounded-full transition-transform duration-200 ease-[cubic-bezier(0.22,1,0.36,1)] ${
          checked ? 'translate-x-5 scale-105' : 'translate-x-0 scale-100'
        }`}
        style={{
          background: 'linear-gradient(145deg, #ffffff 0%, #e5eef9 100%)',
          boxShadow: '0 2px 8px rgba(0,0,0,0.34), inset 0 1px 0 #ffffff',
        }}
      />
    </button>
  );
}

interface SegmentedOption<T extends string> {
  value: T;
  label: string;
}

interface GlassSegmentedControlProps<T extends string> {
  options: Array<SegmentedOption<T>>;
  value: T;
  onChange: (next: T) => void;
  className?: string;
  size?: 'sm' | 'md';
}

export function GlassSegmentedControl<T extends string>({
  options,
  value,
  onChange,
  className = '',
  size = 'sm',
}: GlassSegmentedControlProps<T>) {
  const activeIdx = Math.max(
    0,
    options.findIndex((o) => o.value === value)
  );
  const widthPct = 100 / Math.max(1, options.length);

  return (
    <div
      className={`lg-mat-recessed relative inline-grid items-center p-1 rounded-2xl ${className}`}
      style={{ gridTemplateColumns: `repeat(${options.length}, minmax(0, 1fr))` }}
    >
      {/* Travelling refractive selected lens */}
      <span
        aria-hidden="true"
        className="lg-rim-edge lg-mat-clear absolute top-1 bottom-1 rounded-xl pointer-events-none transition-transform duration-250 ease-[cubic-bezier(0.22,1,0.36,1)]"
        style={{
          left: 4,
          width: `calc(${widthPct}% - ${8 / options.length}px)`,
          transform: `translate3d(${activeIdx * 100}%, 0, 0)`,
        }}
      />
      {options.map((opt) => {
        const active = opt.value === value;
        return (
          <button
            key={opt.value}
            type="button"
            onClick={() => onChange(opt.value)}
            aria-pressed={active}
            className={`relative z-10 px-3 font-medium transition-colors whitespace-nowrap shrink-0 rounded-xl ${
              size === 'sm' ? 'h-7 text-xs' : 'h-9 text-xs sm:text-sm'
            } ${
              active
                ? 'text-zinc-950 dark:text-white'
                : 'text-zinc-600 dark:text-zinc-400 hover:text-zinc-900 dark:hover:text-zinc-200'
            }`}
          >
            {opt.label}
          </button>
        );
      })}
    </div>
  );
}

interface GlassSliderProps {
  label: string;
  value: number;
  valueText?: string;
  min: number;
  max: number;
  step?: number;
  onChange: (next: number) => void;
}

export function GlassSlider({ label, value, valueText, min, max, step = 1, onChange }: GlassSliderProps) {
  return (
    <label className="block space-y-1.5">
      <div className="flex items-center justify-between text-xs">
        <span className="text-zinc-600 dark:text-zinc-400">{label}</span>
        <span className="font-mono tabular-nums text-zinc-900 dark:text-zinc-100">
          {valueText ?? value}
        </span>
      </div>
      <input
        type="range"
        min={min}
        max={max}
        step={step}
        value={value}
        onChange={(e) => onChange(Number(e.target.value))}
        className="w-full lg-range"
      />
    </label>
  );
}

interface GlassAmbientBackdropProps {
  themeMode: 'dark' | 'light';
  lowPerformanceMode: boolean;
}

/**
 * Provides genuine optical content behind every glass surface across the app
 * using our generated high-resolution glass caustic wallpapers (AMOLED-friendly
 * deep obsidian in dark mode, pearl mist daylight in light mode).
 */
export function GlassAmbientBackdrop({ themeMode, lowPerformanceMode }: GlassAmbientBackdropProps) {
  const url =
    themeMode === 'light'
      ? '/src/assets/images/wallpaper_mist_glass_1797938519047.jpg'
      : '/src/assets/images/wallpaper_alpine_dusk_1797938517880.jpg';

  return (
    <div className="fixed inset-0 -z-10 overflow-hidden pointer-events-none" aria-hidden="true">
      {!lowPerformanceMode ? (
        <img
          src={url}
          alt=""
          referrerPolicy="no-referrer"
          className="w-full h-full object-cover lg-ambient-drift"
          style={{
            opacity: themeMode === 'light' ? 0.55 : 0.42,
            filter: themeMode === 'light' ? 'saturate(110%)' : 'saturate(125%) contrast(1.08)',
          }}
        />
      ) : (
        <div
          className="w-full h-full"
          style={{
            background:
              themeMode === 'light'
                ? 'linear-gradient(160deg, #eef3f9 0%, #e4ebf4 100%)'
                : 'linear-gradient(160deg, #060911 0%, #03050a 100%)',
          }}
        />
      )}
      <div
        className="absolute inset-0"
        style={{
          background:
            themeMode === 'light'
              ? 'radial-gradient(ellipse at 20% 0%, rgba(255,255,255,0.52), rgba(235,241,249,0.68) 72%)'
              : 'radial-gradient(ellipse at 22% 0%, rgba(16,28,50,0.28), rgba(3,5,10,0.78) 70%)',
        }}
      />
    </div>
  );
}

export { LiquidGlassSurface };
