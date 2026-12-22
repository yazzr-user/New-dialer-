import { useEffect, useState } from 'react';
import { Minimize2, X } from 'lucide-react';
import { Contact, DialerConfig, SimSlot } from '../types/dialer';
import { ActiveCallControlsState, LOGICAL_HEIGHT, LOGICAL_WIDTH, SharedScreenRenderer } from './SharedScreenRenderer';

interface LiveCallOverlayProps {
  config: DialerConfig;
  phase: 'incoming' | 'outgoing' | 'ongoing';
  contact: Contact | null;
  number: string;
  activeSim: SimSlot | null;
  durationSec: number;
  callControls: ActiveCallControlsState;
  onAccept: () => void;
  onDecline: () => void;
  onEnd: () => void;
  onToggleControl: (key: keyof ActiveCallControlsState) => void;
  onMinimizeToIsland: () => void;
}

/**
 * Full-Screen Call Overlay.
 * Renders the EXACT same SharedScreenRenderer + saved config + keyframe animation
 * authored inside Customise Centre. Never flashes Dynamic Island first.
 */
export function LiveCallOverlay({
  config,
  phase,
  contact,
  number,
  activeSim,
  durationSec,
  callControls,
  onAccept,
  onDecline,
  onEnd,
  onToggleControl,
  onMinimizeToIsland,
}: LiveCallOverlayProps) {
  const screen = config.screens[phase];
  const [animTime, setAnimTime] = useState(0);
  const [scale, setScale] = useState(1);

  // Compute responsive viewport fit so the actual phone screen fits cleanly at any desktop/mobile size
  useEffect(() => {
    const updateScale = () => {
      const maxH = window.innerHeight - 48;
      const maxW = window.innerWidth - 32;
      const s = Math.min(maxH / LOGICAL_HEIGHT, maxW / LOGICAL_WIDTH, 1.02);
      setScale(Math.max(0.45, s));
    };
    updateScale();
    window.addEventListener('resize', updateScale);
    return () => window.removeEventListener('resize', updateScale);
  }, []);

  // Execute the saved keyframe timeline animation when call screen opens
  useEffect(() => {
    setAnimTime(0);
    if (config.lowPerformanceMode) {
      setAnimTime(screen.duration);
      return;
    }
    let raf = 0;
    const start = performance.now();
    const loop = (now: number) => {
      const elapsed = (now - start) / 1000;
      if (phase === 'incoming' || phase === 'outgoing') {
        setAnimTime(elapsed % Math.max(0.5, screen.duration));
        raf = requestAnimationFrame(loop);
      } else {
        const clamped = Math.min(screen.duration, elapsed);
        setAnimTime(clamped);
        if (clamped < screen.duration) raf = requestAnimationFrame(loop);
      }
    };
    raf = requestAnimationFrame(loop);
    return () => cancelAnimationFrame(raf);
  }, [phase, screen.duration, config.lowPerformanceMode]);

  const statusText =
    phase === 'incoming'
      ? `Incoming · ${activeSim ? activeSim.label : 'Mobile'}`
      : phase === 'outgoing'
      ? `Calling via ${activeSim ? `${activeSim.label} (${activeSim.carrier})` : 'Emergency'}`
      : undefined;

  const handleAction = (elementId: string) => {
    if (elementId === 'accept_btn') onAccept();
    else if (elementId === 'decline_btn' || elementId === 'message_btn') onDecline();
    else if (elementId === 'end_btn') onEnd();
    else if (elementId === 'mute_btn' || elementId === 'out_mute') onToggleControl('muted');
    else if (elementId === 'speaker_btn' || elementId === 'out_speaker') onToggleControl('speaker');
    else if (elementId === 'hold_btn') onToggleControl('hold');
    else if (elementId === 'bt_btn') onToggleControl('bluetooth');
    else if (elementId === 'keypad_btn' || elementId === 'out_keypad') onToggleControl('keypadOpen');
  };

  return (
    <div className="fixed inset-0 z-[110] bg-black/82 backdrop-blur-md flex items-center justify-center p-4">
      <div className="absolute top-4 right-4 flex items-center gap-2 z-[115]">
        <button
          type="button"
          onClick={onMinimizeToIsland}
          className="h-9 px-3 rounded-lg bg-white/10 hover:bg-white/20 text-white text-xs font-medium flex items-center gap-1.5 border border-white/15 whitespace-nowrap shrink-0"
        >
          <Minimize2 size={14} />
          Switch to Island
        </button>
        <button
          type="button"
          onClick={onEnd}
          aria-label="Close call screen"
          className="w-9 h-9 rounded-lg bg-white/10 hover:bg-white/20 text-white flex items-center justify-center border border-white/15"
        >
          <X size={16} />
        </button>
      </div>

      <div
        className="relative rounded-[42px] overflow-hidden shadow-[0_30px_90px_rgba(0,0,0,0.65)] ring-1 ring-white/20 shrink-0"
        style={{
          width: LOGICAL_WIDTH * scale,
          height: LOGICAL_HEIGHT * scale,
        }}
      >
        <div
          style={{
            width: LOGICAL_WIDTH,
            height: LOGICAL_HEIGHT,
            transform: `scale(${scale})`,
            transformOrigin: 'top left',
          }}
        >
          <SharedScreenRenderer
            screen={screen}
            themeMode={config.themeMode}
            lowPerformanceMode={config.lowPerformanceMode}
            timeSec={animTime}
            animateEnabled={!config.lowPerformanceMode}
            contact={contact}
            dialedNumber={number}
            callStatusText={statusText}
            callDurationSec={durationSec}
            activeSim={activeSim}
            callControls={callControls}
            onCallAction={handleAction}
          />
        </div>
      </div>

      <div className="hidden md:flex absolute bottom-5 left-1/2 -translate-x-1/2 items-center gap-3 text-xs text-slate-300">
        <span>Active layout: {config.presetName}</span>
        <span aria-hidden="true">·</span>
        <span className="tabular-nums">Clock: {animTime.toFixed(2)}s / {screen.duration.toFixed(2)}s</span>
        <span aria-hidden="true">·</span>
        <span>Rendered with shared engine</span>
      </div>
    </div>
  );
}
