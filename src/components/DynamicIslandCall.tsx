import React, { useState } from 'react';
import { Maximize2, Mic, MicOff, Phone, PhoneOff, Volume2 } from 'lucide-react';
import { Contact, SimSlot } from '../types/dialer';
import { formatCallDuration } from '../engine/dtmf';
import { LiquidGlassSurface } from './LiquidGlassSurface';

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
      const dy = Math.max(-24, Math.min(48, ev.clientY - startY));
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
    <div className="fixed top-4 left-1/2 -translate-x-1/2 z-[120] w-full max-w-[400px] px-4 pointer-events-none">
      <div
        onPointerDown={handlePointerDown}
        className="pointer-events-auto mx-auto transition-all duration-300 ease-[cubic-bezier(0.22,1,0.36,1)] cursor-grab active:cursor-grabbing"
        style={{
          width: expanded ? '100%' : 244,
          transform: `translate3d(0, ${dragOffsetY}px, 0) scale(${dragging ? 1.02 : 1})`,
        }}
      >
        <LiquidGlassSurface
          cornerRadius={expanded ? 30 : 999}
          lowPerformanceMode={lowPerformanceMode}
          themeMode="dark"
          displacementScale={40}
          aberrationIntensity={1.6}
          elasticity={0.22}
          className="bg-[#090d16]/88 text-white shadow-2xl border border-white/18 overflow-hidden"
        >
          <div className={expanded ? 'p-4' : 'px-3.5 py-2'}>
            <div className="flex items-center gap-3">
              {/* Contact photo */}
              <div className={`${expanded ? 'w-12 h-12' : 'w-7 h-7'} rounded-full overflow-hidden shrink-0 border border-white/25 bg-slate-800 flex items-center justify-center transition-all duration-300`}>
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
                <div className="text-[11px] text-slate-300 tabular-nums truncate">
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
                      className="w-8 h-8 rounded-full bg-emerald-600 hover:bg-emerald-500 flex items-center justify-center text-white"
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
                      className="w-8 h-8 rounded-full bg-red-600 hover:bg-red-500 flex items-center justify-center text-white"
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
                  className="w-8 h-8 rounded-full bg-white/10 hover:bg-white/20 flex items-center justify-center text-slate-200 shrink-0"
                >
                  <Maximize2 size={14} />
                </button>
              )}
            </div>

            {expanded && (
              <div className="mt-4 flex items-center justify-between gap-2">
                {phase === 'incoming' ? (
                  <>
                    <button
                      type="button"
                      onClick={onDecline}
                      className="flex-1 h-10 rounded-full bg-red-600 hover:bg-red-500 text-white text-xs font-semibold flex items-center justify-center gap-2 transition-colors"
                    >
                      <PhoneOff size={15} />
                      Decline
                    </button>
                    <button
                      type="button"
                      onClick={onAccept}
                      className="flex-1 h-10 rounded-full bg-emerald-600 hover:bg-emerald-500 text-white text-xs font-semibold flex items-center justify-center gap-2 transition-colors"
                    >
                      <Phone size={15} />
                      Accept
                    </button>
                  </>
                ) : (
                  <>
                    <button
                      type="button"
                      onClick={onToggleMute}
                      className={`flex-1 h-10 rounded-full text-xs font-medium flex items-center justify-center gap-1.5 transition-colors ${
                        muted ? 'bg-white text-slate-900' : 'bg-white/12 text-white hover:bg-white/20'
                      }`}
                    >
                      {muted ? <MicOff size={14} /> : <Mic size={14} />}
                      Mute
                    </button>
                    <button
                      type="button"
                      onClick={onToggleSpeaker}
                      className={`flex-1 h-10 rounded-full text-xs font-medium flex items-center justify-center gap-1.5 transition-colors ${
                        speaker ? 'bg-white text-slate-900' : 'bg-white/12 text-white hover:bg-white/20'
                      }`}
                    >
                      <Volume2 size={14} />
                      Speaker
                    </button>
                    <button
                      type="button"
                      onClick={onEnd}
                      className="flex-1 h-10 rounded-full bg-red-600 hover:bg-red-500 text-white text-xs font-semibold flex items-center justify-center gap-1.5 transition-colors"
                    >
                      <PhoneOff size={14} />
                      End
                    </button>
                  </>
                )}
              </div>
            )}
          </div>
        </LiquidGlassSurface>
      </div>
    </div>
  );
}
