import React, { useState } from 'react';
import { Maximize2, Mic, MicOff, Phone, PhoneOff, Volume2 } from 'lucide-react';
import { Contact, SimSlot } from '../types/dialer';
import { formatCallDuration } from '../engine/dtmf';
import { GlassButton, LiquidGlassSurface } from './GlassUI';

interface DynamicIslandCallProps {
  phase: 'incoming' | 'outgoing' | 'ongoing';
  contact: Contact | null;
  number: string;
  activeSim: SimSlot | null;
  durationSec: number;
  muted: boolean;
  speaker: boolean;
  lowPerformanceMode: boolean;
  onAccept: () => void;
  onDecline: () => void;
  onEnd: () => void;
  onToggleMute: () => void;
  onToggleSpeaker: () => void;
  onExpandFullScreen: () => void;
}

export function DynamicIslandCall({
  phase,
  contact,
  number,
  activeSim,
  durationSec,
  muted,
  speaker,
  lowPerformanceMode,
  onAccept,
  onDecline,
  onEnd,
  onToggleMute,
  onToggleSpeaker,
  onExpandFullScreen,
}: DynamicIslandCallProps) {
  const [expanded, setExpanded] = useState(phase === 'incoming');
  const [dragOffsetY, setDragOffsetY] = useState(0);
  const [dragging, setDragging] = useState(false);

  const displayName = contact?.name || number;

  const handlePointerDown = (e: React.PointerEvent<HTMLDivElement>) => {
    if ((e.target as HTMLElement).closest('button')) return;
    setDragging(true);
    const startY = e.clientY;
    const onMove = (ev: PointerEvent) => {
      const dy = Math.max(-20, Math.min(48, ev.clientY - startY));
      setDragOffsetY(dy);
    };
    const onUp = (ev: PointerEvent) => {
      const dy = ev.clientY - startY;
      setDragging(false);
      setDragOffsetY(0);
      if (dy > 20) setExpanded(true);
      else if (dy < -16) setExpanded(false);
      else setExpanded((prev) => !prev);
      window.removeEventListener('pointermove', onMove);
      window.removeEventListener('pointerup', onUp);
    };
    window.addEventListener('pointermove', onMove);
    window.addEventListener('pointerup', onUp);
  };

  return (
    <div className="fixed top-4 left-1/2 -translate-x-1/2 z-[120] w-full max-w-[408px] px-4 pointer-events-none lg-island-enter">
      <div
        onPointerDown={handlePointerDown}
        className="pointer-events-auto mx-auto transition-[width,transform] duration-300 ease-[cubic-bezier(0.22,1,0.36,1)] cursor-grab active:cursor-grabbing"
        style={{
          width: expanded ? '100%' : 264,
          transform: `translate3d(0, ${dragOffsetY}px, 0) scale(${dragging ? 1.02 : 1})`,
        }}
      >
        <LiquidGlassSurface
          variant="elevated"
          cornerRadius={expanded ? 30 : 999}
          lowPerformanceMode={lowPerformanceMode}
          themeMode="dark"
          enableRefraction={true}
          displacementScale={28}
          aberrationIntensity={1.6}
          interactive={!dragging}
          className="text-white"
        >
          <div className={expanded ? 'p-4' : 'px-3.5 py-2.5'}>
            <div className="flex items-center gap-3">
              {/* Contact photo with optical ring */}
              <div
                className={`${
                  expanded ? 'w-12 h-12' : 'w-8 h-8'
                } rounded-full overflow-hidden shrink-0 border border-white/30 bg-slate-800/80 flex items-center justify-center transition-all duration-300`}
              >
                {contact?.avatarUrl ? (
                  <img
                    src={contact.avatarUrl}
                    alt={displayName}
                    referrerPolicy="no-referrer"
                    className="w-full h-full object-cover object-top"
                  />
                ) : (
                  <span className="text-xs font-semibold">{contact?.initials || 'CL'}</span>
                )}
              </div>

              <div className="min-w-0 flex-1">
                <div className="text-sm font-semibold text-white truncate">{displayName}</div>
                <div className="text-[11px] text-slate-300/90 tabular-nums truncate">
                  {phase === 'incoming'
                    ? `Incoming · ${activeSim ? activeSim.label : 'SIM'}`
                    : phase === 'outgoing'
                    ? `Calling · ${activeSim ? activeSim.label : 'SIM'}`
                    : `${formatCallDuration(durationSec)} · ${activeSim ? activeSim.label : 'Active'}`}
                </div>
              </div>

              {!expanded && (
                <div className="flex items-center gap-1.5 shrink-0">
                  {phase === 'incoming' ? (
                    <button
                      type="button"
                      onClick={(e) => {
                        e.stopPropagation();
                        onAccept();
                      }}
                      aria-label="Accept call"
                      className="lg-rim-edge lg-mat-success lg-spring-press w-8 h-8 rounded-full flex items-center justify-center text-white"
                    >
                      <Phone size={14} />
                    </button>
                  ) : (
                    <button
                      type="button"
                      onClick={(e) => {
                        e.stopPropagation();
                        onEnd();
                      }}
                      aria-label="End call"
                      className="lg-rim-edge lg-mat-danger lg-spring-press w-8 h-8 rounded-full flex items-center justify-center text-white"
                    >
                      <PhoneOff size={14} />
                    </button>
                  )}
                </div>
              )}

              {expanded && (
                <button
                  type="button"
                  onClick={(e) => {
                    e.stopPropagation();
                    onExpandFullScreen();
                  }}
                  aria-label="Open full screen call"
                  title="Expand to full screen"
                  className="lg-rim-edge lg-mat-clear lg-spring-press w-9 h-9 rounded-full flex items-center justify-center text-white shrink-0"
                >
                  <Maximize2 size={14} />
                </button>
              )}
            </div>

            {expanded && (
              <>
                <div className="mt-4 flex items-center gap-2">
                  {phase === 'incoming' ? (
                    <>
                      <GlassButton
                        variant="danger"
                        size="lg"
                        onClick={onDecline}
                        className="flex-1 rounded-full h-10 text-xs"
                      >
                        <PhoneOff size={15} />
                        Decline
                      </GlassButton>
                      <GlassButton
                        variant="success"
                        size="lg"
                        onClick={onAccept}
                        className="flex-1 rounded-full h-10 text-xs"
                      >
                        <Phone size={15} />
                        Accept
                      </GlassButton>
                    </>
                  ) : (
                    <>
                      <GlassButton
                        variant={muted ? 'tinted' : 'clear'}
                        onClick={onToggleMute}
                        className="flex-1 rounded-full h-10 text-white"
                      >
                        {muted ? <MicOff size={14} /> : <Mic size={14} />}
                        Mute
                      </GlassButton>
                      <GlassButton
                        variant={speaker ? 'tinted' : 'clear'}
                        onClick={onToggleSpeaker}
                        className="flex-1 rounded-full h-10 text-white"
                      >
                        <Volume2 size={14} />
                        Speaker
                      </GlassButton>
                      <GlassButton
                        variant="danger"
                        onClick={onEnd}
                        className="flex-1 rounded-full h-10"
                      >
                        <PhoneOff size={14} />
                        End
                      </GlassButton>
                    </>
                  )}
                </div>
                <div className="mt-2.5 flex justify-center">
                  <span className="w-9 h-1 rounded-full bg-white/25" />
                </div>
              </>
            )}
          </div>
        </LiquidGlassSurface>
      </div>
    </div>
  );
}
