import { useMemo, useState } from 'react';
import { Phone, PhoneIncoming, SlidersHorizontal } from 'lucide-react';
import { CallRecord, CallRouteLog, Contact, DialerConfig, SimPolicy, SimSlot } from '../types/dialer';
import { playDtmfTone } from '../engine/dtmf';
import { LOGICAL_HEIGHT, LOGICAL_WIDTH, SharedScreenRenderer } from './SharedScreenRenderer';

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
  const [phoneScale] = useState(0.84);

  const matchedContact = useMemo(() => {
    const clean = dialed.replace(/\D/g, '');
    if (clean.length < 3) return null;
    return contacts.find((c) => c.number.replace(/\D/g, '').includes(clean)) || null;
  }, [contacts, dialed]);

  const favorites = useMemo(() => contacts.filter((c) => c.favorite).slice(0, 4), [contacts]);
  const recentThree = useMemo(() => records.slice(0, 4), [records]);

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
        {/* Left Focal Anchor: Live Classic Dialpad rendered by SharedScreenRenderer */}
        <div className="flex flex-col items-center">
          <div
            className="relative rounded-[42px] overflow-hidden shadow-[0_26px_72px_rgba(0,0,0,0.42)] ring-1 ring-black/15 dark:ring-white/15 shrink-0"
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

          <div className="mt-3 flex items-center gap-2 text-xs text-zinc-500 dark:text-zinc-400">
            <span>{config.presetName}</span>
            <span aria-hidden="true">·</span>
            <span>
              {simPolicy === 'ask' ? 'Ask SIM every call' : `Default ${simPolicy.toUpperCase()}`}
            </span>
          </div>
        </div>

        {/* Right Side: Clean Classic Companion Actions (Favorites, Recent, Quick Triggers) */}
        <div className="space-y-8 min-w-0">
          <div className="space-y-3">
            <h1 className="text-3xl sm:text-4xl font-semibold tracking-tight text-zinc-900 dark:text-zinc-50 text-balance">
              Classic Android dialing, built on one live layout engine.
            </h1>
            <p className="text-sm sm:text-base text-zinc-600 dark:text-zinc-400 max-w-xl leading-relaxed">
              Every key, font, photo, and animation edited in Customise Centre updates this dialpad and every live call screen immediately. Outgoing calls follow one central SIM policy.
            </p>
            <div className="pt-2 flex flex-wrap items-center gap-2.5">
              <button
                type="button"
                onClick={onOpenCustomise}
                className="h-10 px-4 rounded-lg bg-sky-600 hover:bg-sky-500 text-white text-sm font-medium flex items-center gap-2 transition-colors whitespace-nowrap shrink-0"
              >
                <SlidersHorizontal size={15} />
                Open Customise Centre
              </button>
              <button
                type="button"
                onClick={() => onTriggerIncoming(contacts[0], 'sim1')}
                className="h-10 px-4 rounded-lg border border-zinc-300 dark:border-zinc-700 hover:bg-zinc-100 dark:hover:bg-zinc-800 text-zinc-800 dark:text-zinc-100 text-sm font-medium flex items-center gap-2 transition-colors whitespace-nowrap shrink-0"
              >
                <PhoneIncoming size={15} />
                Simulate Incoming Call
              </button>
            </div>
          </div>

          {/* Favorites Row */}
          <div className="space-y-3 pt-4 border-t border-zinc-200 dark:border-zinc-800/80">
            <div className="flex items-center justify-between">
              <h2 className="text-sm font-semibold text-zinc-900 dark:text-zinc-100">Favorites</h2>
              <button
                type="button"
                onClick={onOpenSimSystem}
                className="text-xs text-sky-600 dark:text-sky-400 hover:underline"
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
                  className="p-3 rounded-xl bg-white dark:bg-[#101621] border border-zinc-200 dark:border-zinc-800 hover:border-sky-500/60 transition-colors flex flex-col items-center text-center gap-2"
                >
                  <div className="w-12 h-12 rounded-full overflow-hidden bg-zinc-800 shrink-0">
                    {c.avatarUrl ? (
                      <img
                        src={c.avatarUrl}
                        alt={c.name}
                        referrerPolicy="no-referrer"
                        className="w-full h-full object-cover object-top"
                      />
                    ) : (
                      <div className="w-full h-full flex items-center justify-center text-sm font-semibold text-white" style={{ backgroundColor: c.accent }}>
                        {c.initials}
                      </div>
                    )}
                  </div>
                  <div className="min-w-0 w-full">
                    <div className="text-xs font-medium text-zinc-900 dark:text-zinc-100 truncate">
                      {c.name.split(' ')[0]}
                    </div>
                    <div className="text-[11px] text-zinc-500 truncate">{c.label}</div>
                  </div>
                </button>
              ))}
            </div>
          </div>

          {/* Quick Recent Calls */}
          <div className="space-y-2 pt-4 border-t border-zinc-200 dark:border-zinc-800/80">
            <h2 className="text-sm font-semibold text-zinc-900 dark:text-zinc-100">Quick Redial</h2>
            <div className="divide-y divide-zinc-200 dark:divide-zinc-800/80 border-b border-zinc-200 dark:border-zinc-800/80">
              {recentThree.map((rec) => {
                const match = contacts.find((c) => c.id === rec.contactId || c.number === rec.number);
                return (
                  <div key={rec.id} className="py-2.5 flex items-center justify-between gap-3">
                    <div className="min-w-0">
                      <div className={`text-sm font-medium truncate ${rec.direction === 'missed' ? 'text-red-600 dark:text-red-400' : 'text-zinc-900 dark:text-zinc-100'}`}>
                        {rec.name}
                      </div>
                      <div className="text-xs text-zinc-500 dark:text-zinc-400 tabular-nums">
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
                      className="w-9 h-9 rounded-lg hover:bg-emerald-500/15 text-emerald-600 dark:text-emerald-400 flex items-center justify-center shrink-0 transition-colors"
                    >
                      <Phone size={16} />
                    </button>
                  </div>
                );
              })}
            </div>
          </div>
        </div>
      </div>
    </div>
  );
}
