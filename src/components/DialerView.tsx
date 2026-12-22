import { useMemo, useState } from 'react';
import { Phone, PhoneIncoming, SlidersHorizontal } from 'lucide-react';
import { CallRecord, CallRouteLog, Contact, DialerConfig, SimPolicy, SimSlot } from '../types/dialer';
import { playDtmfTone } from '../engine/dtmf';
import { LOGICAL_HEIGHT, LOGICAL_WIDTH, SharedScreenRenderer } from './SharedScreenRenderer';
import { GlassButton, LiquidGlassSurface } from './GlassUI';

interface DialerViewProps {
  config: DialerConfig;
  contacts: Contact[];
  records: CallRecord[];
  activeSim: SimSlot | null;
  simPolicy: SimPolicy;
  onPlaceCall: (
    number: string,
    name: string,
    entryPoint: CallRouteLog['entryPoint'],
    contact?: Contact,
    incomingSim?: 'sim1' | 'sim2'
  ) => void;
  onTriggerIncoming: (contact: Contact, incomingSim: 'sim1' | 'sim2') => void;
  onOpenCustomise: () => void;
  onOpenSimSystem: () => void;
}

export function DialerView({
  config,
  contacts,
  records,
  activeSim,
  simPolicy,
  onPlaceCall,
  onTriggerIncoming,
  onOpenCustomise,
  onOpenSimSystem,
}: DialerViewProps) {
  const [dialed, setDialed] = useState('');
  const [phoneScale] = useState(0.82);

  const matchedContact = useMemo(() => {
    const clean = dialed.replace(/\D/g, '');
    if (clean.length < 3) return null;
    return contacts.find((c) => c.number.replace(/\D/g, '').includes(clean)) || null;
  }, [contacts, dialed]);

  const favorites = useMemo(() => contacts.filter((c) => c.favorite).slice(0, 4), [contacts]);
  const recentFour = useMemo(() => records.slice(0, 4), [records]);

  const handleDialKey = (digit: string) => {
    playDtmfTone(digit, config.lowPerformanceMode);
    setDialed((prev) => (prev.length >= 16 ? prev : prev + digit));
  };

  const handleCallAction = (elementId: string) => {
    if (elementId === 'call_btn') {
      const targetNum = dialed.trim() || matchedContact?.number || '';
      if (!targetNum) {
        const lastOut = records[0];
        if (lastOut) setDialed(lastOut.number.replace(/\s+/g, ''));
        return;
      }
      onPlaceCall(targetNum, matchedContact?.name || targetNum, 'Dialpad', matchedContact || undefined);
    }
  };

  return (
    <div className="max-w-6xl mx-auto px-4 sm:px-6 py-6 sm:py-8">
      <div className="grid grid-cols-1 lg:grid-cols-[auto_1fr] gap-8 lg:gap-12 items-start">
        {/* Focal Anchor: Live Phone Frame rendered by SharedScreenRenderer */}
        <div className="flex flex-col items-center">
          <div
            className="lg-rim-edge p-[5px] rounded-[46px] shadow-[0_28px_80px_rgba(0,0,0,0.52)]"
            style={{
              background:
                config.themeMode === 'light'
                  ? 'linear-gradient(155deg, rgba(255,255,255,0.8), rgba(203,213,225,0.55))'
                  : 'linear-gradient(155deg, rgba(255,255,255,0.2), rgba(15,23,42,0.55))',
            }}
          >
            <div
              className="relative rounded-[41px] overflow-hidden shrink-0"
              style={{
                width: LOGICAL_WIDTH * phoneScale,
                height: LOGICAL_HEIGHT * phoneScale,
              }}
            >
              <div
                style={{
                  width: LOGICAL_WIDTH,
                  height: LOGICAL_HEIGHT,
                  transform: `scale(${phoneScale})`,
                  transformOrigin: 'top left',
                }}
              >
                <SharedScreenRenderer
                  screen={config.screens.dialpad}
                  themeMode={config.themeMode}
                  lowPerformanceMode={config.lowPerformanceMode}
                  timeSec={config.screens.dialpad.duration}
                  animateEnabled={!config.lowPerformanceMode}
                  dialedNumber={dialed}
                  matchedContactName={matchedContact?.name || null}
                  activeSim={activeSim}
                  onDialKey={handleDialKey}
                  onDialDelete={() => setDialed((p) => p.slice(0, -1))}
                  onCallAction={handleCallAction}
                />
              </div>
            </div>
          </div>

          <div className="mt-3.5 flex items-center gap-2 text-xs text-zinc-600 dark:text-zinc-300/75">
            <span>{config.presetName}</span>
            <span aria-hidden="true">·</span>
            <span>
              {simPolicy === 'ask' ? 'Ask SIM every call' : `Default ${simPolicy.toUpperCase()}`}
            </span>
          </div>
        </div>

        {/* Companion Glass Surfaces */}
        <div className="space-y-6 min-w-0">
          <div className="space-y-3 pt-1">
            <h1 className="text-3xl sm:text-4xl font-semibold tracking-tight text-zinc-950 dark:text-white text-balance">
              Classic dialing on one refractive canvas.
            </h1>
            <p className="text-sm sm:text-base text-zinc-600 dark:text-zinc-300/80 max-w-xl leading-relaxed">
              Every key, font, caller photo, and keyframe edited in Customise Centre updates this dialpad and every live call screen immediately. Outgoing calls follow one central SIM policy.
            </p>
            <div className="pt-2 flex flex-wrap items-center gap-2.5">
              <GlassButton
                variant="tinted"
                size="lg"
                onClick={onOpenCustomise}
                lowPerformanceMode={config.lowPerformanceMode}
              >
                <SlidersHorizontal size={16} />
                Open Customise Centre
              </GlassButton>
              <GlassButton
                variant="clear"
                size="lg"
                onClick={() => onTriggerIncoming(contacts[0], 'sim1')}
                lowPerformanceMode={config.lowPerformanceMode}
              >
                <PhoneIncoming size={16} />
                Simulate Incoming Call
              </GlassButton>
            </div>
          </div>

          {/* Favorites Glass Panel */}
          <LiquidGlassSurface
            variant="frosted"
            cornerRadius={24}
            lowPerformanceMode={config.lowPerformanceMode}
            themeMode={config.themeMode}
            className="p-4 sm:p-5"
          >
            <div className="flex items-center justify-between mb-3.5">
              <h2 className="text-sm font-semibold text-zinc-950 dark:text-white">Favorites</h2>
              <button
                type="button"
                onClick={onOpenSimSystem}
                className="text-xs text-sky-600 dark:text-sky-300 hover:underline font-medium"
              >
                {config.presentationMode === 'fullscreen' ? 'Full-Screen mode' : 'Dynamic Island mode'}
              </button>
            </div>
            <div className="grid grid-cols-2 sm:grid-cols-4 gap-3">
              {favorites.map((c) => (
                <button
                  key={c.id}
                  type="button"
                  onClick={() => onPlaceCall(c.number, c.name, 'Favorites', c)}
                  className="lg-rim-edge lg-mat-clear lg-spring-press p-3 rounded-2xl flex flex-col items-center text-center gap-2"
                >
                  <div className="w-12 h-12 rounded-full overflow-hidden ring-1 ring-white/30 bg-zinc-800 shrink-0">
                    {c.avatarUrl ? (
                      <img
                        src={c.avatarUrl}
                        alt={c.name}
                        referrerPolicy="no-referrer"
                        className="w-full h-full object-cover object-top"
                      />
                    ) : (
                      <div
                        className="w-full h-full flex items-center justify-center text-sm font-semibold text-white"
                        style={{ backgroundColor: c.accent }}
                      >
                        {c.initials}
                      </div>
                    )}
                  </div>
                  <div className="min-w-0 w-full">
                    <div className="text-xs font-semibold text-zinc-950 dark:text-white truncate">
                      {c.name.split(' ')[0]}
                    </div>
                    <div className="text-[11px] text-zinc-600 dark:text-zinc-300/70 truncate">
                      {c.label}
                    </div>
                  </div>
                </button>
              ))}
            </div>
          </LiquidGlassSurface>

          {/* Quick Redial Glass Panel */}
          <LiquidGlassSurface
            variant="frosted"
            cornerRadius={24}
            lowPerformanceMode={config.lowPerformanceMode}
            themeMode={config.themeMode}
            className="p-4 sm:p-5"
          >
            <h2 className="text-sm font-semibold text-zinc-950 dark:text-white mb-2">Quick Redial</h2>
            <div className="divide-y divide-black/[0.06] dark:divide-white/[0.08]">
              {recentFour.map((rec) => {
                const match = contacts.find((c) => c.id === rec.contactId || c.number === rec.number);
                return (
                  <div key={rec.id} className="py-3 flex items-center justify-between gap-3">
                    <div className="min-w-0">
                      <div
                        className={`text-sm font-medium truncate ${
                          rec.direction === 'missed'
                            ? 'text-red-600 dark:text-red-300'
                            : 'text-zinc-950 dark:text-white'
                        }`}
                      >
                        {rec.name}
                      </div>
                      <div className="text-xs text-zinc-600 dark:text-zinc-300/68 tabular-nums">
                        {rec.direction} · {rec.timestamp} · received on {rec.simUsed.toUpperCase()}
                      </div>
                    </div>
                    <button
                      type="button"
                      onClick={() =>
                        onPlaceCall(
                          rec.number,
                          rec.name,
                          rec.direction === 'missed' ? 'Missed Callback' : 'Recent Calls',
                          match,
                          rec.direction === 'incoming' || rec.direction === 'missed' ? rec.simUsed : undefined
                        )
                      }
                      aria-label={`Call ${rec.name}`}
                      className="lg-rim-edge lg-mat-success lg-spring-press w-9 h-9 rounded-full text-white flex items-center justify-center shrink-0"
                    >
                      <Phone size={15} />
                    </button>
                  </div>
                );
              })}
            </div>
          </LiquidGlassSurface>
        </div>
      </div>
    </div>
  );
}
