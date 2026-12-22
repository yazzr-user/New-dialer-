import React from 'react';
import { Contact, ScreenConfig, ScreenElement, SimSlot } from '../types/dialer';
import { evaluateElementTransform } from '../engine/animation';
import { formatCallDuration } from '../engine/dtmf';
import { ElementIcon } from './ElementIcon';

export const LOGICAL_WIDTH = 360;
export const LOGICAL_HEIGHT = 800;

export interface ActiveCallControlsState {
  muted: boolean;
  speaker: boolean;
  hold: boolean;
  bluetooth: boolean;
  keypadOpen: boolean;
}

export interface SharedScreenRendererProps {
  screen: ScreenConfig;
  themeMode: 'dark' | 'light';
  lowPerformanceMode: boolean;
  timeSec: number; // Current playhead time or live animation clock time
  animateEnabled?: boolean;
  // Dynamic runtime data bound to elements
  contact?: Contact | null;
  dialedNumber?: string;
  matchedContactName?: string | null;
  callStatusText?: string;
  callDurationSec?: number;
  activeSim?: SimSlot | null;
  callControls?: ActiveCallControlsState;
  // Live call interaction callbacks
  onDialKey?: (digit: string) => void;
  onDialDelete?: () => void;
  onCallAction?: (elementId: string) => void;
  // Editor-only props (optional — when omitted, renders pure live call/dialer UI!)
  editorMode?: boolean;
  selectedElementId?: string | null;
  onSelectElement?: (id: string, e: React.PointerEvent<HTMLDivElement>) => void;
  onResizeStart?: (id: string, corner: 'nw' | 'ne' | 'sw' | 'se', e: React.PointerEvent<HTMLDivElement>) => void;
  onRotateStart?: (id: string, e: React.PointerEvent<HTMLDivElement>) => void;
  snapGuides?: { x?: number | null; y?: number | null };
}

function getEffectiveRadius(el: ScreenElement): number {
  if (el.shape === 'circle') return Math.min(el.width, el.height) / 2;
  if (el.shape === 'pill') return 999;
  if (el.shape === 'square') return 0;
  return el.borderRadius;
}

function buildSurfaceStyle(
  el: ScreenElement,
  lowPerf: boolean,
  themeMode: 'dark' | 'light',
  isControlActive: boolean
): React.CSSProperties {
  const baseBg = isControlActive
    ? themeMode === 'light'
      ? 'rgba(15, 23, 42, 0.88)'
      : 'rgba(255, 255, 255, 0.92)'
    : el.backgroundColor;

  if (el.surfaceMode === 'solid' || el.backgroundColor === 'transparent') {
    return {
      backgroundColor: baseBg,
    };
  }

  if (lowPerf) {
    return {
      backgroundColor:
        baseBg === 'transparent'
          ? 'transparent'
          : isControlActive
          ? baseBg
          : themeMode === 'light'
          ? 'rgba(255, 255, 255, 0.82)'
          : 'rgba(15, 23, 42, 0.72)',
    };
  }

  const isLiquid = el.surfaceMode === 'liquid_glass';
  return {
    background: isControlActive
      ? baseBg
      : isLiquid
      ? themeMode === 'light'
        ? `linear-gradient(148deg, rgba(255,255,255,0.82) 0%, ${el.backgroundColor} 58%, rgba(226,238,252,0.52) 100%)`
        : `linear-gradient(148deg, rgba(255,255,255,0.24) 0%, ${el.backgroundColor} 56%, rgba(120,170,255,0.08) 100%)`
      : baseBg,
    backdropFilter: isLiquid ? 'blur(22px) saturate(175%)' : 'blur(14px) saturate(135%)',
    WebkitBackdropFilter: isLiquid ? 'blur(22px) saturate(175%)' : 'blur(14px) saturate(135%)',
    boxShadow: isLiquid
      ? themeMode === 'light'
        ? 'inset 0 1px 0 rgba(255,255,255,0.96), inset 1px 0 0 rgba(255,255,255,0.6), inset 0 -1px 0 rgba(15,23,42,0.08), 0 10px 26px rgba(15,23,42,0.12)'
        : 'inset 0 1px 0 rgba(255,255,255,0.42), inset 1px 0 0 rgba(255,255,255,0.16), inset -1px 0 0 rgba(130,185,255,0.16), inset 0 -1px 0 rgba(255,255,255,0.06), 0 12px 30px rgba(0,0,0,0.34)'
      : '0 4px 14px rgba(0,0,0,0.18)',
  };
}

/**
 * SINGLE SHARED RENDERER
 * Used identically by:
 *   1. Customise Centre interactive editing canvas
 *   2. Live Dialpad screen
 *   3. Live Incoming Call screen
 *   4. Live Outgoing Call screen
 *   5. Live Ongoing Call screen
 */
export function SharedScreenRenderer({
  screen,
  themeMode,
  lowPerformanceMode,
  timeSec,
  animateEnabled = true,
  contact,
  dialedNumber = '',
  matchedContactName,
  callStatusText,
  callDurationSec = 0,
  activeSim,
  callControls,
  onDialKey,
  onDialDelete,
  onCallAction,
  editorMode = false,
  selectedElementId = null,
  onSelectElement,
  onResizeStart,
  onRotateStart,
  snapGuides,
}: SharedScreenRendererProps) {
  const sortedElements = [...screen.elements].sort((a, b) => a.zIndex - b.zIndex);

  const bg = screen.background;
  const isLight = themeMode === 'light';

  return (
    <div
      className="relative overflow-hidden select-none"
      style={{
        width: LOGICAL_WIDTH,
        height: LOGICAL_HEIGHT,
        backgroundColor: bg.color,
      }}
    >
      {/* Background Layer */}
      {bg.type === 'wallpaper' && bg.wallpaperUrl ? (
        <img
          src={bg.wallpaperUrl}
          alt="Call wallpaper"
          referrerPolicy="no-referrer"
          className="absolute inset-0 w-full h-full object-cover pointer-events-none"
          style={{
            filter: !lowPerformanceMode && bg.blur > 0 ? `blur(${bg.blur}px)` : undefined,
            transform: bg.blur > 0 ? 'scale(1.06)' : undefined,
          }}
        />
      ) : bg.type === 'gradient' ? (
        <div
          className="absolute inset-0 pointer-events-none"
          style={{
            background: `linear-gradient(160deg, ${bg.gradientFrom}, ${bg.gradientTo})`,
          }}
        />
      ) : null}

      {/* Measured contrast scrim */}
      <div
        className="absolute inset-0 pointer-events-none"
        style={{
          backgroundColor: isLight ? `rgba(248,250,252,${bg.scrimOpacity})` : `rgba(4,7,13,${bg.scrimOpacity})`,
        }}
      />

      {/* Simulated Android Status Bar */}
      <div
        className="absolute top-0 left-0 right-0 flex items-center justify-between px-6 pt-3 pb-1 text-[11px] font-medium pointer-events-none z-50"
        style={{ color: isLight ? 'rgba(15,23,42,0.78)' : 'rgba(241,245,249,0.82)' }}
      >
        <span className="tabular-nums font-mono">09:42</span>
        <div className="flex items-center gap-2 tabular-nums">
          <span>{activeSim ? activeSim.network : '5G'}</span>
          <span aria-hidden="true">·</span>
          <span>92%</span>
        </div>
      </div>

      {/* Snap Alignment Guides (Editor only) */}
      {editorMode && snapGuides?.x !== null && snapGuides?.x !== undefined && (
        <div
          className="absolute top-0 bottom-0 w-px bg-sky-400 pointer-events-none z-[90]"
          style={{ left: snapGuides.x }}
        />
      )}
      {editorMode && snapGuides?.y !== null && snapGuides?.y !== undefined && (
        <div
          className="absolute left-0 right-0 h-px bg-sky-400 pointer-events-none z-[90]"
          style={{ top: snapGuides.y }}
        />
      )}

      {/* Elements */}
      {sortedElements.map((el) => {
        if (!el.visible) return null;

        const anim = evaluateElementTransform(el, timeSec, animateEnabled);
        const radius = getEffectiveRadius(el);
        const isSelected = editorMode && selectedElementId === el.id;

        const isMuteActive = el.id === 'mute_btn' || el.id === 'out_mute' ? !!callControls?.muted : false;
        const isSpeakerActive = el.id === 'speaker_btn' || el.id === 'out_speaker' ? !!callControls?.speaker : false;
        const isHoldActive = el.id === 'hold_btn' ? !!callControls?.hold : false;
        const isBtActive = el.id === 'bt_btn' ? !!callControls?.bluetooth : false;
        const isKeypadActive = el.id === 'keypad_btn' || el.id === 'out_keypad' ? !!callControls?.keypadOpen : false;
        const isControlActive = isMuteActive || isSpeakerActive || isHoldActive || isBtActive || isKeypadActive;

        const effectiveTextColor = isControlActive
          ? isLight
            ? '#f8fafc'
            : '#0f172a'
          : anim.color || el.textColor;

        const surfaceStyle = buildSurfaceStyle(el, lowPerformanceMode, themeMode, isControlActive);

        const displayName = contact ? contact.name : el.text || 'Aarav Patel';
        const displayNumber = contact ? contact.number : el.text || '+91 98204 51230';
        const dynamicStatus =
          callStatusText || (activeSim ? `Via ${activeSim.label} · ${activeSim.carrier}` : el.text || 'Incoming call');

        const computedOpacity = Math.max(0, Math.min(1, el.opacity * anim.opacity));

        const wrapperStyle: React.CSSProperties = {
          position: 'absolute',
          left: el.x,
          top: el.y,
          width: el.width,
          height: el.height,
          zIndex: el.zIndex,
          opacity: editorMode ? Math.max(0.18, computedOpacity) : computedOpacity,
          transform: `translate3d(${anim.x}dp, ${anim.y}dp, 0)`.replace(/dp/g, 'px') + ` scale(${anim.scale}) rotate(${el.rotation + anim.rotation}deg)`,
          transformOrigin: 'center center',
        };

        const innerStyle: React.CSSProperties = {
          width: '100%',
          height: '100%',
          borderRadius: radius,
          padding: el.padding,
          borderWidth: el.borderWidth,
          borderStyle: 'solid',
          borderColor: el.borderWidth > 0 ? el.borderColor : 'transparent',
          fontFamily: `"${el.fontFamily}", sans-serif`,
          fontSize: el.fontSize,
          fontWeight: el.fontWeight,
          color: effectiveTextColor,
          textAlign: el.textAlign,
          ...surfaceStyle,
        };

        const handleClick = () => {
          if (editorMode) return;
          if (el.kind === 'dial_key' && el.dialValue && onDialKey) {
            onDialKey(el.dialValue);
          } else if (el.id === 'delete_btn' && onDialDelete) {
            onDialDelete();
          } else if (onCallAction) {
            onCallAction(el.id);
          }
        };

        let content: React.ReactNode = null;

        if (el.kind === 'photo') {
          content = (
            <div className="w-full h-full overflow-hidden flex items-center justify-center relative" style={{ borderRadius: Math.max(0, radius - el.padding) }}>
              {contact?.avatarUrl ? (
                <img
                  src={contact.avatarUrl}
                  alt={contact.name}
                  referrerPolicy="no-referrer"
                  className="w-full h-full object-cover object-top pointer-events-none"
                />
              ) : (
                <div
                  className="w-full h-full flex items-center justify-center font-semibold tracking-tight"
                  style={{
                    backgroundColor: contact?.accent || '#334155',
                    color: '#f8fafc',
                    fontSize: el.fontSize,
                  }}
                >
                  {contact?.initials || 'AP'}
                </div>
              )}
            </div>
          );
        } else if (el.kind === 'name') {
          // Adaptive font sizing for long caller names so nothing clips or overlaps
          const len = displayName.length;
          const adaptiveFontSize = len > 24 ? Math.max(18, el.fontSize - 8) : len > 18 ? Math.max(20, el.fontSize - 5) : el.fontSize;
          content = (
            <div
              className="w-full h-full flex items-center justify-center leading-tight px-1 overflow-hidden"
              style={{
                fontSize: adaptiveFontSize,
                justifyContent:
                  el.textAlign === 'left' ? 'flex-start' : el.textAlign === 'right' ? 'flex-end' : 'center',
              }}
            >
              <span className="line-clamp-2 break-words">{displayName}</span>
            </div>
          );
        } else if (el.kind === 'number') {
          content = (
            <div
              className="w-full h-full flex items-center tabular-nums truncate px-1"
              style={{
                justifyContent:
                  el.textAlign === 'left' ? 'flex-start' : el.textAlign === 'right' ? 'flex-end' : 'center',
              }}
            >
              {displayNumber}
            </div>
          );
        } else if (el.kind === 'status') {
          content = (
            <div
              className="w-full h-full flex items-center truncate px-2"
              style={{
                justifyContent:
                  el.textAlign === 'left' ? 'flex-start' : el.textAlign === 'right' ? 'flex-end' : 'center',
              }}
            >
              {dynamicStatus}
            </div>
          );
        } else if (el.kind === 'duration') {
          content = (
            <div className="w-full h-full flex items-center justify-center tabular-nums">
              {formatCallDuration(callDurationSec)}
            </div>
          );
        } else if (el.kind === 'display') {
          const shown = dialedNumber || (editorMode ? '98204 51230' : '');
          const dynamicSize = shown.length > 13 ? Math.max(20, el.fontSize - 10) : shown.length > 9 ? Math.max(24, el.fontSize - 6) : el.fontSize;
          content = (
            <div className="w-full h-full flex flex-col items-center justify-center gap-1 overflow-hidden">
              <div
                className="w-full truncate tabular-nums tracking-wide"
                style={{ fontSize: dynamicSize, textAlign: el.textAlign }}
              >
                {shown || (
                  <span style={{ color: el.subTextColor, fontSize: 15, fontFamily: '"DM Sans", sans-serif' }}>
                    Enter number
                  </span>
                )}
              </div>
              <div
                className="truncate"
                style={{
                  color: el.subTextColor,
                  fontSize: el.subFontSize,
                  fontFamily: '"DM Sans", sans-serif',
                }}
              >
                {matchedContactName || (activeSim ? `${activeSim.label} · ${activeSim.carrier}` : el.subText)}
              </div>
            </div>
          );
        } else if (el.kind === 'dial_key') {
          content = (
            <div className="w-full h-full flex flex-col items-center justify-center leading-none gap-0.5 pointer-events-none">
              <span>{el.text}</span>
              {el.subText && (
                <span
                  style={{
                    color: el.subTextColor,
                    fontSize: el.subFontSize,
                    fontFamily: '"DM Sans", sans-serif',
                    letterSpacing: '0.1em',
                    fontWeight: 500,
                  }}
                >
                  {el.subText}
                </span>
              )}
            </div>
          );
        } else if (el.kind === 'button') {
          const iconToRender = el.id === 'mute_btn' || el.id === 'out_mute'
            ? callControls?.muted
              ? 'mic-off'
              : 'mic'
            : el.icon;
          const showLabelBelow =
            Boolean(el.text) &&
            el.id !== 'call_btn' &&
            el.id !== 'delete_btn' &&
            screen.id !== 'dialpad';
          content = (
            <div className="w-full h-full flex flex-col items-center justify-center relative pointer-events-none">
              {iconToRender !== 'none' && (
                <ElementIcon
                  icon={iconToRender}
                  size={Math.max(18, Math.round(Math.min(el.width, el.height) * 0.34))}
                  color={effectiveTextColor}
                />
              )}
              {showLabelBelow && (
                <span
                  className="absolute -bottom-6 left-1/2 -translate-x-1/2 whitespace-nowrap text-[11px] font-medium"
                  style={{
                    color: isLight ? '#1e293b' : 'rgba(241,245,249,0.88)',
                    fontFamily: '"DM Sans", sans-serif',
                  }}
                >
                  {el.text}
                </span>
              )}
            </div>
          );
        } else {
          content = (
            <div className="w-full h-full flex items-center justify-center">{el.text}</div>
          );
        }

        return (
          <div
            key={el.id}
            style={wrapperStyle}
            onPointerDown={(e) => {
              if (editorMode && onSelectElement) {
                e.stopPropagation();
                onSelectElement(el.id, e);
              }
            }}
            className={
              editorMode
                ? `group ${el.locked ? 'cursor-not-allowed' : 'cursor-move'}`
                : 'active:scale-[0.95] transition-transform duration-150'
            }
          >
            {editorMode ? (
              <div style={innerStyle} className="overflow-visible">
                {content}
              </div>
            ) : (
              <button
                type="button"
                onClick={handleClick}
                aria-label={el.label}
                style={innerStyle}
                className="flex items-center justify-center focus:outline-none focus-visible:ring-2 focus-visible:ring-sky-400 cursor-pointer"
              >
                {content}
              </button>
            )}

            {/* Editor Selection Box + Resize & Rotation Handles */}
            {isSelected && (
              <div className="absolute inset-[-2px] border border-sky-400 pointer-events-none rounded-sm">
                {/* Corner Resize Handles */}
                {(['nw', 'ne', 'sw', 'se'] as const).map((corner) => {
                  const pos =
                    corner === 'nw'
                      ? '-top-1.5 -left-1.5 cursor-nwse-resize'
                      : corner === 'ne'
                      ? '-top-1.5 -right-1.5 cursor-nesw-resize'
                      : corner === 'sw'
                      ? '-bottom-1.5 -left-1.5 cursor-nesw-resize'
                      : '-bottom-1.5 -right-1.5 cursor-nwse-resize';
                  return (
                    <div
                      key={corner}
                      onPointerDown={(e) => {
                        e.stopPropagation();
                        onResizeStart?.(el.id, corner, e);
                      }}
                      className={`absolute w-3 h-3 bg-white border border-sky-500 rounded-xs pointer-events-auto ${pos}`}
                    />
                  );
                })}

                {/* Rotation Handle */}
                <div className="absolute -top-7 left-1/2 -translate-x-1/2 flex flex-col items-center pointer-events-none">
                  <div
                    onPointerDown={(e) => {
                      e.stopPropagation();
                      onRotateStart?.(el.id, e);
                    }}
                    className="w-3.5 h-3.5 rounded-full bg-sky-400 border-2 border-white pointer-events-auto cursor-grab active:cursor-grabbing"
                    title="Rotate element"
                  />
                  <div className="w-px h-3.5 bg-sky-400" />
                </div>

                {/* Coordinate badge */}
                <div className="absolute -bottom-6 left-1/2 -translate-x-1/2 px-1.5 py-0.5 bg-sky-500 text-white text-[10px] font-mono tabular-nums rounded whitespace-nowrap">
                  {Math.round(el.x)}, {Math.round(el.y)} · {Math.round(el.width)}×{Math.round(el.height)}
                </div>
              </div>
            )}
          </div>
        );
      })}
    </div>
  );
}
